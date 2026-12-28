package com.team.desktop.task;

import java.time.LocalDate;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.fasterxml.jackson.annotation.JsonAlias;

/* Modèles du module "Tâches" (partie de Nada). Les dates restent en texte ISO :
   le mapper de GatewayApi n'a pas le module java.time. */
public final class TaskModels {

    private TaskModels() {
    }

    public enum TaskStatus {
        TO_DO("À faire"), IN_PROGRESS("En cours"), IN_REVIEW("En relecture"), DONE("Terminée");

        private final String label;

        TaskStatus(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum TaskPriority {
        LOW("Basse"), MEDIUM("Moyenne"), HIGH("Haute"), CRITICAL("Critique");

        private final String label;

        TaskPriority(String label) {
            this.label = label;
        }

        public String cssClass() {
            return "task-prio-" + name().toLowerCase(Locale.ROOT);
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public enum TaskType {
        FEATURE("Fonctionnalité"), BUG("Bug"), IMPROVEMENT("Amélioration"), DOCUMENTATION("Documentation");

        private final String label;

        TaskType(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }

    public record TaskItem(Long id, String title, String description, TaskStatus status,
                           TaskPriority priority, TaskType type, Long projectId, Long assigneeId,
                           Long createdBy, String dueDate, String createdAt, String updatedAt) {
    }

    /* Les colonnes arrivent sous la forme {"TO_DO": [...], "IN_PROGRESS": [...], ...} */
    public record Board(Long projectId, Map<String, List<TaskItem>> columns) {
        public List<TaskItem> column(TaskStatus status) {
            if (columns == null) {
                return List.of();
            }
            List<TaskItem> list = columns.get(status.name());
            return list == null ? List.of() : list;
        }
    }

    public record HistoryItem(Long id, Long taskId, String fieldName, String oldValue,
                              String newValue, Long changedBy, String changedAt) {
    }

    public record ProjectRef(Long id, String name) {
    }

    /* Réponse paginée de project-service : on ne garde que la liste */
    public record ProjectPageDto(@JsonAlias("content") List<ProjectRef> items) {
    }

    public static LocalDate parseDate(String text) {
        try {
            return text == null || text.isBlank() ? null : LocalDate.parse(text);
        } catch (DateTimeParseException e) {
            return null;
        }
    }
}
