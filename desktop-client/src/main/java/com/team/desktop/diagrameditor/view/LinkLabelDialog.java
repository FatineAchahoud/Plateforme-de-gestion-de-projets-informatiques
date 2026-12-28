package com.team.desktop.diagrameditor.view;

import com.team.desktop.diagrameditor.model.DiagramLink;
import com.team.desktop.diagrameditor.model.LinkType;
import javafx.application.Platform;
import javafx.geometry.Insets;
import javafx.scene.Scene;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.GridPane;

public final class LinkLabelDialog {

    private LinkLabelDialog() {
    }

    public static boolean edit(DiagramLink link, Scene owner) {
        LinkType type = link.getType();

        Dialog<ButtonType> dialog = new Dialog<>();
        dialog.setTitle("Texte du lien");
        dialog.setHeaderText(type.getLabel());
        if (owner != null) {
            dialog.initOwner(owner.getWindow());
            dialog.getDialogPane().getStylesheets().addAll(owner.getStylesheets());
        }
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.OK, ButtonType.CANCEL);

        TextField nameField = new TextField(link.getName());
        nameField.setPrefColumnCount(24);
        TextField sourceField = new TextField(link.getSourceLabel());
        TextField targetField = new TextField(link.getTargetLabel());

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(10);
        grid.setPadding(new Insets(16, 20, 8, 20));
        grid.addRow(0, new Label(nameLabel(type)), nameField);
        if (type.hasEndLabels()) {
            sourceField.setPromptText("ex. 1, 0..*, +client");
            targetField.setPromptText("ex. 1..*, +commandes");
            grid.addRow(1, new Label("Extrémité source"), sourceField);
            grid.addRow(2, new Label("Extrémité cible"), targetField);
        }
        dialog.getDialogPane().setContent(grid);
        Platform.runLater(nameField::requestFocus);

        boolean confirmed = dialog.showAndWait().filter(button -> button == ButtonType.OK).isPresent();
        if (!confirmed) {
            return false;
        }
        link.setName(nameField.getText().strip());
        if (type.hasEndLabels()) {
            link.setSourceLabel(sourceField.getText().strip());
            link.setTargetLabel(targetField.getText().strip());
        }
        return true;
    }

    private static String nameLabel(LinkType type) {
        if (type.isMessage()) {
            return "Message";
        }
        if (type == LinkType.FLOW) {
            return "Condition";
        }
        return "Nom";
    }
}
