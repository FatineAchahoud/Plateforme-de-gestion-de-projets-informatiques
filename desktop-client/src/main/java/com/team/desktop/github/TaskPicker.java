package com.team.desktop.github;

import static com.team.desktop.github.GithubAccountCard.show;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.team.desktop.github.GithubModels.Task;

import javafx.scene.control.ComboBox;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.util.StringConverter;

/*
 * Choisir une tâche du projet : une liste avec les titres quand task-service répond,
 * sinon un simple champ "n° de tâche", pour que la page reste utilisable sans lui.
 */
public class TaskPicker extends StackPane {

    private final boolean optional;
    private final ComboBox<Task> box = new ComboBox<>();
    private final TextField field = new TextField();

    /* optional : ajoute le choix "Aucune tâche" */
    public TaskPicker(boolean optional) {
        this.optional = optional;
        box.setPrefWidth(270);
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(Task task) {
                return task == null ? "" : task.id() == null ? task.title() : task.title() + "  ·  n° " + task.id();
            }

            @Override
            public Task fromString(String text) {
                return null;
            }
        });
        box.setButtonCell(ProjectRepositoryCard.promptCell(box));
        field.setPromptText(optional ? "n° (facultatif)" : "n° de tâche");
        field.setPrefColumnCount(9);
        getChildren().addAll(box, field);
        setChoices(null);
    }

    /* Les tâches proposées ; null : task-service ne répond pas, on passe au champ libre */
    public void setChoices(List<Task> tasks) {
        show(box, tasks != null);
        show(field, tasks == null);
        if (tasks == null) {
            return;
        }
        Long selected = box.getValue() == null ? null : box.getValue().id();
        List<Task> items = new ArrayList<>(tasks);
        if (optional && !tasks.isEmpty()) {
            items.add(0, new Task(null, "Aucune tâche", null));
        }
        box.getItems().setAll(items);
        box.setValue(items.stream().filter(task -> selected != null && selected.equals(task.id())).findFirst().orElse(null));
        box.setPromptText(tasks.isEmpty() ? "Aucune tâche à lier" : "Choisis une tâche");
        box.setDisable(tasks.isEmpty());
    }

    /* La tâche choisie, ou null si rien n'est choisi (ou si le texte n'est pas un nombre) */
    public Long taskId() {
        if (box.isVisible()) {
            return box.getValue() == null ? null : box.getValue().id();
        }
        try {
            return Long.parseLong(field.getText().trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    /* Quelque chose a été tapé, mais ce n'est pas un numéro */
    public boolean isInvalid() {
        return !box.isVisible() && !field.getText().isBlank() && taskId() == null;
    }

    public String emptyMessage() {
        return box.isVisible() ? "Choisis une tâche dans la liste."
                : "Le numéro de tâche doit être un nombre, par exemple 101.";
    }

    public void clear() {
        box.setValue(null);
        field.clear();
    }

    /* Prévient quand une vraie tâche est choisie dans la liste */
    public void setOnTaskChosen(Consumer<Task> onChosen) {
        box.valueProperty().addListener((obs, old, task) -> {
            if (task != null && task.id() != null) {
                onChosen.accept(task);
            }
        });
    }

    /* La touche Entrée dans le champ libre */
    public void setOnEnter(Runnable action) {
        field.setOnAction(event -> action.run());
    }

    public void focusInput() {
        (box.isVisible() ? box : field).requestFocus();
    }
}
