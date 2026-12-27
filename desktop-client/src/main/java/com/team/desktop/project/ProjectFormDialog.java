package com.team.desktop.project;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

import com.team.desktop.project.ProjectModels.*;

import javafx.event.ActionEvent;
import javafx.geometry.Insets;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.DatePicker;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/* Formulaire modal de création ou d'édition d'un projet avec validation locale des champs et des dates. */
public class ProjectFormDialog extends Dialog<ProjectFormDialog.FormResult> {

    public record FormResult(
            String name,
            String description,
            String status,
            String startDate,
            String deadline,
            Set<Long> techStackIds) {
    }

    private final TextField nameField = new TextField();
    private final TextArea descriptionArea = new TextArea();
    private final ComboBox<String> statusBox = new ComboBox<>();
    private final DatePicker startDatePicker = new DatePicker();
    private final DatePicker deadlinePicker = new DatePicker();
    private final Label errorLabel = new Label();
    private final Map<Long, CheckBox> stackCheckBoxes = new LinkedHashMap<>();

    public ProjectFormDialog(ProjectItem existing, List<TechStackItem> catalog) {
        boolean isEdit = existing != null;
        setTitle(isEdit ? "Modifier le projet" : "Nouveau projet");
        setHeaderText(null);

        ButtonType saveType = new ButtonType(isEdit ? "Enregistrer" : "Créer le projet", ButtonBar.ButtonData.OK_DONE);
        getDialogPane().getButtonTypes().addAll(saveType, ButtonType.CANCEL);
        getDialogPane().setPrefWidth(560);

        nameField.setPromptText("Nom du projet (ex. Plateforme DevOps)");
        descriptionArea.setPromptText("Objectifs, périmètre et contexte du projet...");
        descriptionArea.setPrefRowCount(4);
        descriptionArea.setWrapText(true);

        statusBox.getItems().setAll(ProjectLabels.PROJECT_STATUSES);
        statusBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(String s) {
                return ProjectLabels.statusLabel(s);
            }

            @Override
            public String fromString(String s) {
                return s;
            }
        });
        statusBox.setValue(isEdit && existing.status() != null ? existing.status() : "PLANNING");

        startDatePicker.setPromptText("JJ/MM/AAAA");
        deadlinePicker.setPromptText("JJ/MM/AAAA");

        if (isEdit) {
            nameField.setText(existing.name());
            if (existing.description() != null) {
                descriptionArea.setText(existing.description());
            }
            startDatePicker.setValue(ProjectLabels.parseIsoDate(existing.startDate()));
            deadlinePicker.setValue(ProjectLabels.parseIsoDate(existing.deadline()));
        }

        errorLabel.getStyleClass().addAll("status", "error");
        errorLabel.setWrapText(true);
        errorLabel.setVisible(false);
        errorLabel.setManaged(false);

        GridPane grid = new GridPane();
        grid.setHgap(14);
        grid.setVgap(12);

        Label nameLbl = fieldLabel("Nom *");
        Label descLbl = fieldLabel("Description");
        Label statusLbl = fieldLabel("Statut");
        Label datesLbl = fieldLabel("Dates");

        HBox datesRow = new HBox(10, startDatePicker, new Label("→"), deadlinePicker);
        datesRow.setAlignment(javafx.geometry.Pos.CENTER_LEFT);

        grid.add(nameLbl, 0, 0);
        grid.add(nameField, 1, 0);
        grid.add(descLbl, 0, 1);
        grid.add(descriptionArea, 1, 1);
        grid.add(statusLbl, 0, 2);
        grid.add(statusBox, 1, 2);
        grid.add(datesLbl, 0, 3);
        grid.add(datesRow, 1, 3);
        GridPane.setHgrow(nameField, Priority.ALWAYS);
        GridPane.setHgrow(descriptionArea, Priority.ALWAYS);

        VBox root = new VBox(14, errorLabel, grid);
        root.setPadding(new Insets(18));

        if (!isEdit && catalog != null && !catalog.isEmpty()) {
            Label stacksLbl = fieldLabel("Stacks technologiques initiales (optionnel)");
            FlowPane checks = new FlowPane(12, 8);
            for (TechStackItem stack : catalog) {
                CheckBox cb = new CheckBox(stack.name());
                stackCheckBoxes.put(stack.id(), cb);
                checks.getChildren().add(cb);
            }
            ScrollPane stackScroll = new ScrollPane(checks);
            stackScroll.setFitToWidth(true);
            stackScroll.setPrefHeight(110);
            stackScroll.getStyleClass().add("list-scroll");
            root.getChildren().addAll(stacksLbl, stackScroll);
        }

        getDialogPane().setContent(root);
        getDialogPane().getStylesheets().add(getClass().getResource("/com/team/desktop/tesserae.css").toExternalForm());
        getDialogPane().getStylesheets().add(getClass().getResource("/com/team/desktop/project/projects.css").toExternalForm());
        getDialogPane().getStyleClass().add("proj-dialog");

        Button saveButton = (Button) getDialogPane().lookupButton(saveType);
        saveButton.getStyleClass().add("primary");
        saveButton.addEventFilter(ActionEvent.ACTION, event -> {
            String validationError = validate();
            if (validationError != null) {
                errorLabel.setText(validationError);
                errorLabel.setVisible(true);
                errorLabel.setManaged(true);
                event.consume();
            }
        });

        setResultConverter(button -> {
            if (button != saveType) {
                return null;
            }
            Set<Long> selectedStacks = new LinkedHashSet<>();
            stackCheckBoxes.forEach((id, cb) -> {
                if (cb.isSelected()) {
                    selectedStacks.add(id);
                }
            });
            LocalDate start = startDatePicker.getValue();
            LocalDate end = deadlinePicker.getValue();
            return new FormResult(
                    nameField.getText().trim(),
                    descriptionArea.getText().trim(),
                    statusBox.getValue(),
                    start == null ? null : start.toString(),
                    end == null ? null : end.toString(),
                    selectedStacks
            );
        });
    }

    private String validate() {
        String name = nameField.getText().trim();
        if (name.length() < 2 || name.length() > 150) {
            return "Le nom du projet doit contenir entre 2 et 150 caractères.";
        }
        LocalDate start = startDatePicker.getValue();
        LocalDate end = deadlinePicker.getValue();
        if (start != null && end != null && end.isBefore(start)) {
            return "La date limite (deadline) ne peut pas être antérieure à la date de début.";
        }
        return null;
    }

    private static Label fieldLabel(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("field-label");
        return l;
    }
}
