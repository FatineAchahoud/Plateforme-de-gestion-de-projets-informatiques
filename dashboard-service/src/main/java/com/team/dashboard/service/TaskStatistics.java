package com.team.dashboard.service;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.TreeSet;

import com.team.dashboard.dto.MemberInfo;
import com.team.dashboard.dto.MemberTaskStats;
import com.team.dashboard.dto.TaskCounts;
import com.team.dashboard.dto.TaskInfo;

/*
 * Toutes les règles de calcul du tableau de bord, sans Spring ni réseau : faciles à expliquer et à tester.
 *
 *   Statut task-service   Catégorie
 *   TO_DO                 non commencée
 *   IN_PROGRESS           en cours
 *   IN_REVIEW             en cours
 *   DONE                  terminée
 *   autre / absent        inconnue (comptée dans le total)
 *
 *   Progression (%) = DONE / total * 100, arrondie ; 0 % s'il n'y a aucune tâche (jamais de division par zéro).
 *   En retard = dueDate < aujourd'hui ET statut != DONE.
 */
public final class TaskStatistics {

    public static final String NOT_STARTED = "NOT_STARTED";
    public static final String IN_PROGRESS = "IN_PROGRESS";
    public static final String DONE = "DONE";
    public static final String UNKNOWN = "UNKNOWN";

    private TaskStatistics() {
    }

    /* La catégorie du tableau de bord pour un statut de task-service */
    public static String categoryOf(String status) {
        if (status == null) {
            return UNKNOWN;
        }
        return switch (normalize(status)) {
            case "TO_DO" -> NOT_STARTED;
            case "IN_PROGRESS", "IN_REVIEW" -> IN_PROGRESS;
            case "DONE" -> DONE;
            default -> UNKNOWN;
        };
    }

    /* En retard : échéance avant aujourd'hui (pas aujourd'hui même) et tâche pas terminée */
    public static boolean isOverdue(TaskInfo task, LocalDate today) {
        LocalDate due = parseDate(task.dueDate());
        return due != null && due.isBefore(today) && !DONE.equals(categoryOf(task.status()));
    }

    public static int progressPercent(long done, long total) {
        if (total <= 0) {
            return 0;
        }
        return (int) Math.round(done * 100.0 / total);
    }

    /* Les chiffres d'une liste de tâches */
    public static TaskCounts count(List<TaskInfo> tasks, LocalDate today) {
        long done = 0;
        long inProgress = 0;
        long notStarted = 0;
        long unknown = 0;
        long overdue = 0;
        Map<String, Long> byStatus = new LinkedHashMap<>();
        for (String known : List.of("TO_DO", "IN_PROGRESS", "IN_REVIEW", "DONE")) {
            byStatus.put(known, 0L);
        }
        TreeSet<String> unknownStatuses = new TreeSet<>();

        for (TaskInfo task : tasks) {
            String category = categoryOf(task.status());
            switch (category) {
                case DONE -> done++;
                case IN_PROGRESS -> inProgress++;
                case NOT_STARTED -> notStarted++;
                default -> {
                    unknown++;
                    unknownStatuses.add(task.status() == null ? "(aucun)" : task.status());
                }
            }
            if (isOverdue(task, today)) {
                overdue++;
            }
            String key = task.status() == null ? "(aucun)" : normalizeOrRaw(task.status());
            byStatus.merge(key, 1L, Long::sum);
        }
        long total = tasks.size();
        return new TaskCounts(total, done, inProgress, notStarted, overdue, unknown,
                progressPercent(done, total), byStatus, new ArrayList<>(unknownStatuses));
    }

    /*
     * Les tâches de chaque membre, dans l'ordre de la liste des membres.
     * Ajoute une ligne pour un assigné qui n'est plus membre, puis "Non assignées" s'il y en a.
     */
    public static List<MemberTaskStats> perMember(List<TaskInfo> tasks, List<MemberInfo> members, LocalDate today) {
        Map<Long, String> labels = new LinkedHashMap<>();
        for (MemberInfo member : members) {
            labels.put(member.userId(), member.userEmail() == null || member.userEmail().isBlank()
                    ? "Utilisateur #" + member.userId() : member.userEmail());
        }
        for (TaskInfo task : tasks) {
            if (task.assigneeId() != null && !labels.containsKey(task.assigneeId())) {
                labels.put(task.assigneeId(), "Utilisateur #" + task.assigneeId() + " (ancien membre)");
            }
        }

        List<MemberTaskStats> result = new ArrayList<>();
        labels.forEach((userId, label) -> result.add(statsFor(userId, label,
                tasks.stream().filter(task -> userId.equals(task.assigneeId())).toList(), today)));

        List<TaskInfo> unassigned = tasks.stream().filter(task -> task.assigneeId() == null).toList();
        if (!unassigned.isEmpty()) {
            result.add(statsFor(null, "Non assignées", unassigned, today));
        }
        return result;
    }

    /* Les tâches assignées à un utilisateur */
    public static List<TaskInfo> assignedTo(List<TaskInfo> tasks, Long userId) {
        return tasks.stream().filter(task -> Objects.equals(task.assigneeId(), userId)).toList();
    }

    private static MemberTaskStats statsFor(Long userId, String label, List<TaskInfo> tasks, LocalDate today) {
        TaskCounts counts = count(tasks, today);
        return new MemberTaskStats(userId, label, counts.total(), counts.done(), counts.inProgress(),
                counts.notStarted(), counts.overdue(), counts.progressPercent());
    }

    /* "2026-12-11" ou "2026-12-11T10:00:00" -> la date ; null si absente ou illisible */
    static LocalDate parseDate(String value) {
        if (value == null || value.length() < 10) {
            return null;
        }
        try {
            return LocalDate.parse(value.substring(0, 10));
        } catch (DateTimeParseException e) {
            return null;
        }
    }

    private static String normalize(String status) {
        return status.trim().toUpperCase(Locale.ROOT).replace(' ', '_').replace('-', '_');
    }

    /* Les statuts connus sont regroupés sous leur nom officiel ; les inconnus gardent leur texte */
    private static String normalizeOrRaw(String status) {
        String normalized = normalize(status);
        return UNKNOWN.equals(categoryOf(status)) ? status : normalized;
    }
}
