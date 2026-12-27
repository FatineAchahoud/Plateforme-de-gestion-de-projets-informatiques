package com.team.desktop.issue;

import java.util.Map;
import java.util.Optional;

import com.team.desktop.issue.IssueModels.Issue;
import com.team.desktop.issue.IssueModels.UpdateRequest;

import javafx.geometry.Insets;
import javafx.scene.Node;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;
import javafx.util.StringConverter;

/*
 * Fenêtre "Déclarer un problème" / "Modifier le problème".
 * Renvoie titre, description, catégorie et priorité saisis (vide si l'utilisateur annule).
 */
public final class IssueForm {

    private IssueForm() {
    }

    /* existing == null : déclaration ; sinon modification. canChangePriority : liste Priorité active ou non. */
    public static Optional<UpdateRequest> show(Issue existing, boolean canChangePriority) {
        Dialog<UpdateRequest> dialog = new Dialog<>();
        dialog.setTitle(existing == null ? "Déclarer un problème" : "Modifier le problème");
        dialog.setHeaderText(existing == null
                ? "Décris le problème rencontré dans ce projet."
                : "Modifie les informations du problème #" + existing.id() + ".");

        ButtonType save = new ButtonType(existing == null ? "Déclarer" : "Enregistrer", ButtonBar.ButtonData.OK_DONE);
        dialog.getDialogPane().getButtonTypes().addAll(save, ButtonType.CANCEL);

        TextField title = new TextField(existing == null ? "" : existing.title());
        title.setPromptText("Ex. : l'application plante à la connexion");
        title.setPrefColumnCount(32);
        TextArea description = new TextArea(existing == null || existing.description() == null ? "" : existing.description());
        description.setPromptText("Ce qui se passe, comment le reproduire...");
        description.setPrefRowCount(5);
        description.setWrapText(true);

        ComboBox<String> category = enumBox(IssueLabels.CATEGORIES, existing == null ? "BUG" : existing.category());
        ComboBox<String> priority = enumBox(IssueLabels.PRIORITIES, existing == null ? "MEDIUM" : existing.priority());
        priority.setDisable(!canChangePriority);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(10, 10, 0, 10));
        grid.addRow(0, new Label("Titre"), title);
        grid.addRow(1, new Label("Description"), description);
        grid.addRow(2, new Label("Catégorie"), category);
        grid.addRow(3, new Label("Priorité"), priority);
        if (!canChangePriority && existing != null) {
            Label hint = new Label("Seul un administrateur du projet peut changer la priorité.");
            hint.setStyle("-fx-text-fill: #5b4f42;");
            grid.add(hint, 1, 4);
        }
        dialog.getDialogPane().setContent(grid);

        /* Pas de titre : bouton désactivé (le serveur vérifie aussi) */
        Node saveButton = dialog.getDialogPane().lookupButton(save);
        saveButton.disableProperty().bind(title.textProperty().isEmpty()
                .or(title.textProperty().length().greaterThan(150)));

        dialog.setResultConverter(button -> button == save
                ? new UpdateRequest(title.getText().trim(), description.getText().trim(),
                        category.getValue(), priority.getValue())
                : null);
        title.requestFocus();
        return dialog.showAndWait();
    }

    /* Liste déroulante d'une énumération, affichée en français */
    static ComboBox<String> enumBox(Map<String, String> labels, String selected) {
        ComboBox<String> box = new ComboBox<>();
        box.getItems().setAll(labels.keySet());
        box.setConverter(new StringConverter<>() {
            @Override
            public String toString(String value) {
                return value == null ? "" : labels.getOrDefault(value, value);
            }

            @Override
            public String fromString(String text) {
                return null;
            }
        });
        box.setValue(selected);
        return box;
    }
}
