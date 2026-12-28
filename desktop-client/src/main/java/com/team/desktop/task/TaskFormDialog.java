package com.team.desktop.task;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

import com.team.desktop.task.TaskModels.TaskItem;
import com.team.desktop.task.TaskModels.TaskPriority;
import com.team.desktop.task.TaskModels.TaskType;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.collections.FXCollections;
import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.DialogPane;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.Priority;
import javafx.stage.Window;

/* Formulaire de création (existing == null) ou de modification d'une tâche */
public final class TaskFormDialog {

    public record Form(String title, String description, TaskPriority priority,
                       TaskType type, LocalDate dueDate) {
    }

    private TaskFormDialog() {
    }

    public static Optional<Form> show(Window owner, List<String> stylesheets, TaskItem existing) {
        Dialog<Form> dialog = new Dialog<>();
        if (owner != null) {
            dialog.initOwner(owner);
        }
        dialog.setTitle(existing == null ? "Nouvelle tâche" : "Modifier la tâche");
        dialog.setHeaderText(null);

        DialogPane pane = dialog.getDialogPane();
        pane.getStylesheets().addAll(stylesheets);
        pane.getStyleClass().add("task-dialog");
        ButtonType okType = new ButtonType(existing == null ? "Créer" : "Enregistrer",
                ButtonBar.ButtonData.OK_DONE);
        pane.getButtonTypes().addAll(okType, ButtonType.CANCEL);

        TextField title = new TextField();
        title.setPromptText("Titre (obligatoire, 150 caractères maximum)");
        TextArea description = new TextArea();
        description.setPrefRowCount(4);
        description.setWrapText(true);
        ComboBox<TaskPriority> priority = new ComboBox<>(FXCollections.observableArrayList(TaskPriority.values()));
        ComboBox<TaskType> type = new ComboBox<>(FXCollections.observableArrayList(TaskType.values()));
        DatePicker due = new DatePicker();

        priority.setValue(TaskPriority.MEDIUM);
        type.setValue(TaskType.FEATURE);
        if (existing != null) {
            title.setText(existing.title());
            description.setText(existing.description());
            priority.setValue(existing.priority());
            type.setValue(existing.type());
            due.setValue(TaskModels.parseDate(existing.dueDate()));
        }

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(8));
        grid.setPrefWidth(480);
        grid.addRow(0, label("Titre"), title);
        grid.addRow(1, label("Description"), description);
        grid.addRow(2, label("Priorité"), priority);
        grid.addRow(3, label("Type"), type);
        grid.addRow(4, label("Échéance"), due);
        GridPane.setHgrow(title, Priority.ALWAYS);
        GridPane.setHgrow(description, Priority.ALWAYS);
        pane.setContent(grid);

        Node ok = pane.lookupButton(okType);
        ok.disableProperty().bind(Bindings.createBooleanBinding(
                () -> title.getText().isBlank() || title.getText().length() > 150,
                title.textProperty()));
        Platform.runLater(title::requestFocus);

        dialog.setResultConverter(button -> button == okType
                ? new Form(title.getText().trim(), description.getText(),
                priority.getValue(), type.getValue(), due.getValue())
                : null);
        return dialog.showAndWait();
    }

    private static Label label(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("task-field-label");
        return label;
    }
}
