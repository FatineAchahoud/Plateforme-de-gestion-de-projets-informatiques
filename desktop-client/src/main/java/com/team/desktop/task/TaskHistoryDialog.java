package com.team.desktop.task;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

import com.team.desktop.task.TaskModels.HistoryItem;
import com.team.desktop.task.TaskModels.TaskItem;
import com.team.desktop.task.TaskModels.TaskPriority;
import com.team.desktop.task.TaskModels.TaskStatus;
import com.team.desktop.task.TaskModels.TaskType;

import javafx.geometry.Insets;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.VBox;
import javafx.stage.Window;

/* Historique des modifications d'une tâche (le plus récent en premier) */
public final class TaskHistoryDialog {

    private static final DateTimeFormatter WHEN = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private TaskHistoryDialog() {
    }

    public static void show(Window owner, List<String> stylesheets, TaskItem task,
                            List<HistoryItem> items, Long currentUserId) {
        Dialog<Void> dialog = new Dialog<>();
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.setTitle("Historique : " + task.title());
        dialog.setHeaderText(null);

        DialogPane pane = dialog.getDialogPane();
        pane.getStylesheets().addAll(stylesheets);
        pane.getStyleClass().add("task-dialog");
        pane.getButtonTypes().add(ButtonType.CLOSE);

        VBox rows = new VBox(8);
        rows.setPadding(new Insets(4));
        if (items.isEmpty()) {
            rows.getChildren().add(new Label("Aucune modification enregistrée."));
        }
        for (HistoryItem item : items) {
            Label what = new Label(describe(item));
            what.setWrapText(true);
            what.getStyleClass().add("task-hist-what");
            Label meta = new Label(author(item, currentUserId) + "  ·  " + when(item.changedAt()));
            meta.getStyleClass().add("task-hist-meta");
            VBox row = new VBox(3, what, meta);
            row.getStyleClass().add("task-hist-row");
            rows.getChildren().add(row);
        }

        ScrollPane scroll = new ScrollPane(rows);
        scroll.setFitToWidth(true);
        scroll.setPrefSize(520, 380);
        scroll.getStyleClass().add("task-hist-scroll");
        pane.setContent(scroll);
        dialog.showAndWait();
    }

    private static String describe(HistoryItem item) {
        if ("creation".equals(item.fieldName())) {
            return "Tâche créée : « " + shorten(item.newValue()) + " »";
        }
        String field = switch (item.fieldName()) {
            case "title" -> "Titre";
            case "description" -> "Description";
            case "priority" -> "Priorité";
            case "type" -> "Type";
            case "dueDate" -> "Échéance";
            case "status" -> "Statut";
            case "assigneeId" -> "Affectation";
            default -> item.fieldName();
        };
        return field + " : " + pretty(item.fieldName(), item.oldValue())
                + "  →  " + pretty(item.fieldName(), item.newValue());
    }

    /* Remplace les noms techniques (TO_DO) par les libellés français */
    private static String pretty(String field, String value) {
        if (value == null) {
            return "—";
        }
        try {
            return switch (field) {
                case "status" -> TaskStatus.valueOf(value).toString();
                case "priority" -> TaskPriority.valueOf(value).toString();
                case "type" -> TaskType.valueOf(value).toString();
                case "assigneeId" -> "utilisateur n° " + value;
                default -> shorten(value);
            };
        } catch (IllegalArgumentException e) {
            return shorten(value);
        }
    }

    private static String shorten(String value) {
        if (value == null) {
            return "—";
        }
        return value.length() <= 70 ? value : value.substring(0, 67) + "...";
    }

    private static String author(HistoryItem item, Long currentUserId) {
        if (item.changedBy() != null && item.changedBy().equals(currentUserId)) {
            return "Moi";
        }
        return "Utilisateur n° " + item.changedBy();
    }

    private static String when(String text) {
        try {
            return WHEN.format(LocalDateTime.parse(text));
        } catch (DateTimeParseException | NullPointerException e) {
            return String.valueOf(text);
        }
    }
}
