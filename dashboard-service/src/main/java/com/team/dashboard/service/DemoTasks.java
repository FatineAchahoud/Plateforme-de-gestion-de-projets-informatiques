package com.team.dashboard.service;

import java.time.LocalDate;
import java.util.ArrayList;
import java.util.List;

import com.team.dashboard.dto.TaskInfo;

/*
 * Données de DÉMONSTRATION, utilisées seulement si dashboard.demo-tasks=true ET task-service ne répond pas.
 * La réponse porte alors demo: true et l'écran affiche "Données de démonstration" : jamais présentées comme réelles.
 * Toujours les mêmes tâches pour un même projet (pas de hasard), pour une démo reproductible.
 */
public final class DemoTasks {

    private static final String[] STATUSES = {"DONE", "DONE", "IN_PROGRESS", "IN_REVIEW", "TO_DO", "TO_DO", "DONE", "TO_DO"};

    private DemoTasks() {
    }

    public static List<TaskInfo> forProject(Long projectId, List<Long> assignees, LocalDate today) {
        List<TaskInfo> tasks = new ArrayList<>();
        int count = 6 + (int) (Math.abs(projectId == null ? 0 : projectId) % 5);
        for (int i = 0; i < count; i++) {
            String status = STATUSES[i % STATUSES.length];
            Long assignee = assignees.isEmpty() || i % 5 == 4 ? null : assignees.get(i % assignees.size());
            LocalDate due = today.plusDays(i % 3 == 0 ? -3 - i : 4 + i);   /* quelques échéances passées */
            tasks.add(new TaskInfo(-1L - i, "Tâche de démonstration " + (i + 1), status, assignee, due.toString(), projectId));
        }
        return tasks;
    }
}
