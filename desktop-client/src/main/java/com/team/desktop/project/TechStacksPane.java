package com.team.desktop.project;

import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import com.team.desktop.github.ApiException;
import com.team.desktop.github.FxAsync;
import com.team.desktop.project.ProjectModels.*;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/* Onglet "Stacks technologiques" : pastilles du projet, ajout depuis le catalogue et création personnalisée. */
public class TechStacksPane extends VBox {

    private final ProjectApiClient api;
    private final Runnable onStacksChanged;

    private final Label statusLabel = new Label();
    private final FlowPane attachedChips = new FlowPane(8, 8);
    private final VBox adminControls = new VBox(12);

    private final ComboBox<String> catalogCategoryFilter = new ComboBox<>();
    private final ComboBox<TechStackItem> availableStackBox = new ComboBox<>();
    private final Button attachBtn = new Button("Ajouter au projet");

    private final TextField customNameField = new TextField();
    private final ComboBox<String> customCategoryBox = new ComboBox<>();
    private final Button createCustomBtn = new Button("Créer et associer");

    private ProjectItem currentProject;
    private List<TechStackItem> catalog = List.of();
    private List<TechStackItem> attached = List.of();

    public TechStacksPane(ProjectApiClient api, Runnable onStacksChanged) {
        this.api = api;
        this.onStacksChanged = onStacksChanged;

        setSpacing(14);
        setPadding(new Insets(12, 0, 4, 0));

        statusLabel.getStyleClass().add("status");
        statusLabel.setWrapText(true);
        hide(statusLabel);

        Label attachedHeading = new Label("Technologies utilisées dans ce projet");
        attachedHeading.getStyleClass().add("field-label");

        buildAdminControls();

        getChildren().addAll(statusLabel, attachedHeading, attachedChips, adminControls);
    }

    private void buildAdminControls() {
        Label pickHeading = new Label("Associer une technologie du catalogue");
        pickHeading.getStyleClass().add("field-label");

        List<String> filterCats = new ArrayList<>();
        filterCats.add(null);
        filterCats.addAll(ProjectLabels.TECH_CATEGORIES);
        catalogCategoryFilter.getItems().setAll(filterCats);
        catalogCategoryFilter.setValue(null);
        catalogCategoryFilter.setConverter(categoryConverter());
        catalogCategoryFilter.valueProperty().addListener((obs, oldVal, newVal) -> refreshAvailableDropdown());

        availableStackBox.setPrefWidth(220);
        availableStackBox.setPromptText("Choisir une technologie");
        availableStackBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(TechStackItem item) {
                return item == null ? "" : item.name() + " (" + ProjectLabels.categoryLabel(item.category()) + ")";
            }

            @Override
            public TechStackItem fromString(String s) {
                return null;
            }
        });

        attachBtn.getStyleClass().add("primary");
        attachBtn.setOnAction(e -> handleAttach());

        HBox pickRow = new HBox(10, catalogCategoryFilter, availableStackBox, attachBtn);
        pickRow.setAlignment(Pos.CENTER_LEFT);
        VBox pickCard = new VBox(8, pickHeading, pickRow);
        pickCard.getStyleClass().add("issue-form");

        Label customHeading = new Label("Ajouter une nouvelle technologie au catalogue");
        customHeading.getStyleClass().add("field-label");

        customNameField.setPromptText("Ex. GraphQL, Kafka, Tailwind...");
        customNameField.setPrefWidth(220);

        customCategoryBox.getItems().setAll(ProjectLabels.TECH_CATEGORIES);
        customCategoryBox.setValue("FRAMEWORK");
        customCategoryBox.setConverter(categoryConverter());

        createCustomBtn.getStyleClass().add("secondary");
        createCustomBtn.setOnAction(e -> handleCreateCustom());

        HBox customRow = new HBox(10, customNameField, customCategoryBox, createCustomBtn);
        customRow.setAlignment(Pos.CENTER_LEFT);
        VBox customCard = new VBox(8, customHeading, customRow);
        customCard.getStyleClass().add("issue-form");

        adminControls.getChildren().addAll(pickCard, customCard);
    }

    public void setCatalog(List<TechStackItem> catalog) {
        this.catalog = catalog == null ? List.of() : catalog;
        refreshAvailableDropdown();
    }

    public void loadProject(ProjectItem project) {
        this.currentProject = project;
        clearStatus();
        if (project == null) {
            attached = List.of();
            attachedChips.getChildren().clear();
            hide(adminControls);
            return;
        }

        if (project.isAdmin()) {
            show(adminControls);
        } else {
            hide(adminControls);
        }

        attached = project.techStacks() == null ? List.of() : project.techStacks();
        renderChips();
        refreshAvailableDropdown();
    }

    private void renderChips() {
        attachedChips.getChildren().clear();
        if (attached.isEmpty()) {
            Label empty = new Label("Aucune technologie associée pour l'instant.");
            empty.getStyleClass().add("empty-label");
            attachedChips.getChildren().add(empty);
            return;
        }

        boolean isAdmin = currentProject != null && currentProject.isAdmin();

        for (TechStackItem stack : attached) {
            Label name = new Label(stack.name());
            name.getStyleClass().add("proj-stack-name");

            Label cat = new Label(ProjectLabels.categoryLabel(stack.category()));
            cat.getStyleClass().add("proj-stack-cat");

            HBox chip = new HBox(6, name, cat);
            chip.setAlignment(Pos.CENTER_LEFT);
            chip.getStyleClass().add("proj-stack-chip");

            if (isAdmin) {
                Button removeBtn = new Button("×");
                removeBtn.getStyleClass().add("proj-chip-remove");
                removeBtn.setOnAction(e -> handleDetach(stack));
                chip.getChildren().add(removeBtn);
            }

            attachedChips.getChildren().add(chip);
        }
    }

    private void refreshAvailableDropdown() {
        Set<Long> attachedIds = attached.stream().map(TechStackItem::id).collect(Collectors.toSet());
        String selectedCat = catalogCategoryFilter.getValue();

        List<TechStackItem> candidates = catalog.stream()
                .filter(item -> !attachedIds.contains(item.id()))
                .filter(item -> selectedCat == null || selectedCat.equals(item.category()))
                .toList();

        availableStackBox.getItems().setAll(candidates);
        availableStackBox.setValue(candidates.isEmpty() ? null : candidates.get(0));
        attachBtn.setDisable(candidates.isEmpty());
    }

    private void handleAttach() {
        TechStackItem chosen = availableStackBox.getValue();
        if (currentProject == null || chosen == null) {
            return;
        }
        clearStatus();
        attachBtn.setDisable(true);
        Long projectId = currentProject.id();

        FxAsync.run(() -> api.attachTechStack(projectId, chosen.id()),
                updatedStacks -> {
                    attached = updatedStacks;
                    renderChips();
                    refreshAvailableDropdown();
                    showSuccess("« " + chosen.name() + " » ajouté au projet.");
                    onStacksChanged.run();
                },
                error -> {
                    attachBtn.setDisable(false);
                    showError(error);
                });
    }

    private void handleDetach(TechStackItem stack) {
        if (currentProject == null) {
            return;
        }
        clearStatus();
        Long projectId = currentProject.id();

        FxAsync.run(() -> api.detachTechStack(projectId, stack.id()),
                updatedStacks -> {
                    attached = updatedStacks;
                    renderChips();
                    refreshAvailableDropdown();
                    showSuccess("« " + stack.name() + " » retiré du projet.");
                    onStacksChanged.run();
                },
                this::showError);
    }

    private void handleCreateCustom() {
        if (currentProject == null) {
            return;
        }
        String name = customNameField.getText().trim();
        if (name.isEmpty()) {
            showErrorText("Saisis le nom de la technologie.");
            return;
        }
        String category = customCategoryBox.getValue();
        createCustomBtn.setDisable(true);
        clearStatus();
        Long projectId = currentProject.id();

        FxAsync.run(() -> {
                    TechStackItem created = api.createTechStack(new CreateTechStackPayload(name, category));
                    List<TechStackItem> updatedStacks = api.attachTechStack(projectId, created.id());
                    List<TechStackItem> updatedCatalog = api.listTechStackCatalog(null, null);
                    return new CustomStackResult(created, updatedStacks, updatedCatalog);
                },
                res -> {
                    createCustomBtn.setDisable(false);
                    customNameField.clear();
                    catalog = res.catalog();
                    attached = res.attached();
                    renderChips();
                    refreshAvailableDropdown();
                    showSuccess("« " + res.created().name() + " » créé et associé au projet.");
                    onStacksChanged.run();
                },
                error -> {
                    createCustomBtn.setDisable(false);
                    showError(error);
                });
    }

    private void clearStatus() {
        statusLabel.setText("");
        statusLabel.getStyleClass().remove("error");
        hide(statusLabel);
    }

    private void showSuccess(String msg) {
        statusLabel.getStyleClass().remove("error");
        statusLabel.setText(msg);
        show(statusLabel);
    }

    private void showError(ApiException err) {
        showErrorText(err.getMessage());
    }

    private void showErrorText(String msg) {
        if (!statusLabel.getStyleClass().contains("error")) {
            statusLabel.getStyleClass().add("error");
        }
        statusLabel.setText("Erreur : " + msg);
        show(statusLabel);
    }

    private static void show(javafx.scene.Node n) {
        n.setVisible(true);
        n.setManaged(true);
    }

    private static void hide(javafx.scene.Node n) {
        n.setVisible(false);
        n.setManaged(false);
    }

    private static StringConverter<String> categoryConverter() {
        return new StringConverter<>() {
            @Override
            public String toString(String cat) {
                return ProjectLabels.categoryLabel(cat);
            }

            @Override
            public String fromString(String s) {
                return s;
            }
        };
    }

    private record CustomStackResult(TechStackItem created, List<TechStackItem> attached, List<TechStackItem> catalog) {
    }
}
