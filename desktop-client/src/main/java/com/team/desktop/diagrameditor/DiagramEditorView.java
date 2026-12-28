package com.team.desktop.diagrameditor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.team.desktop.diagrameditor.api.DiagramApi;
import com.team.desktop.diagrameditor.api.DiagramModels;
import com.team.desktop.diagrameditor.api.DiagramModels.DiagramDetails;
import com.team.desktop.diagrameditor.api.DiagramModels.DiagramSummary;
import com.team.desktop.diagrameditor.api.DiagramModels.Project;
import com.team.desktop.diagrameditor.model.Diagram;
import com.team.desktop.diagrameditor.model.DiagramKind;
import com.team.desktop.diagrameditor.view.DrawingArea;
import com.team.desktop.diagrameditor.view.DrawingViewport;
import com.team.desktop.diagrameditor.view.ShapePalette;
import com.team.desktop.github.ApiException;
import com.team.desktop.github.FxAsync;

import javafx.application.Platform;
import javafx.beans.binding.Bindings;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonBar;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.control.ListView;
import javafx.scene.control.TextField;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextInputControl;
import javafx.scene.control.Tooltip;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

public class DiagramEditorView extends BorderPane {

    private record MyDiagrams(List<DiagramSummary> diagrams, List<Project> projects) {
    }

    private record ReviewItem(Project project, DiagramSummary diagram) {
    }

    private record ReviewQueue(List<ReviewItem> items, List<Project> projects) {
    }

    private final DiagramApi api;

    private final ShapePalette palette = new ShapePalette();
    private final DrawingArea drawingArea = new DrawingArea();
    private final DrawingViewport viewport = new DrawingViewport(drawingArea);

    private final ComboBox<DiagramKind> kindBox = new ComboBox<>();
    private final TextField nameField = new TextField();
    private final Label statusBadge = new Label();
    private final Label messageLabel = new Label();
    private final Label zoomLabel = new Label();
    private final Label banner = new Label();
    private final Button undoButton = toolButton("↶", "Annuler (Ctrl+Z)");
    private final Button redoButton = toolButton("↷", "Rétablir (Ctrl+Y)");
    private final Button newButton = new Button("Nouveau diagramme");
    private final Button mineButton = new Button("Mes diagrammes");
    private final Button reviewButton = new Button("À valider");
    private final Button approveButton = new Button("Approuver");
    private final Button rejectButton = new Button("Refuser");
    private final Button saveButton = new Button();

    private final Map<Long, String> projectNames = new HashMap<>();

    private DiagramDetails details;
    private boolean dirty;
    private boolean busy;
    private boolean loading;
    private boolean spaceDown;

    public DiagramEditorView(DiagramApi api) {
        this.api = api;

        getStyleClass().add("diagram-editor");
        getStylesheets().add(getClass().getResource("/com/team/desktop/diagrameditor/diagram-editor.css").toExternalForm());

        palette.setOnLinkToolChanged(drawingArea::setActiveLinkType);
        palette.setOnShapeToolChanged(drawingArea::setActiveShapeType);
        drawingArea.setOnChanged(this::markDirty);
        nameField.textProperty().addListener((observable, oldName, newName) -> {
            if (!loading) {
                markDirty();
            }
        });

        setTop(buildHeader());
        setLeft(palette);
        setCenter(viewport);

        startNew(DiagramKind.CLASS);
    }

    public void handleKeyPressed(KeyEvent event) {
        if (getScene() == null || getScene().getFocusOwner() instanceof TextInputControl) {
            return;
        }
        boolean shortcut = event.isShortcutDown();
        KeyCode code = event.getCode();

        if (code == KeyCode.SPACE) {
            spaceDown = true;
            viewport.setPanMode(true);
        } else if (code == KeyCode.ESCAPE) {
            palette.clearLinkTool();
            palette.clearShapeTool();
            drawingArea.cancelInteraction();
        } else if (code == KeyCode.DELETE || code == KeyCode.BACK_SPACE) {
            drawingArea.deleteSelection();
        } else if (shortcut && code == KeyCode.Z) {
            if (event.isShiftDown()) {
                drawingArea.redo();
            } else {
                drawingArea.undo();
            }
        } else if (shortcut && code == KeyCode.Y) {
            drawingArea.redo();
        } else if (shortcut && code == KeyCode.A) {
            drawingArea.selectAll();
        } else if (shortcut && code == KeyCode.S) {
            save(null);
        } else if (shortcut && (code == KeyCode.EQUALS || code == KeyCode.ADD || code == KeyCode.PLUS)) {
            viewport.zoomIn();
        } else if (shortcut && (code == KeyCode.MINUS || code == KeyCode.SUBTRACT)) {
            viewport.zoomOut();
        } else if (shortcut && (code == KeyCode.DIGIT0 || code == KeyCode.NUMPAD0)) {
            viewport.resetZoom();
        } else {
            return;
        }
        event.consume();
    }

    public void handleKeyReleased(KeyEvent event) {
        if (event.getCode() == KeyCode.SPACE && spaceDown) {
            spaceDown = false;
            viewport.setPanMode(!isEditable());
            event.consume();
        }
    }

    private Node buildHeader() {
        kindBox.getItems().setAll(DiagramKind.values());
        kindBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(DiagramKind kind) {
                return kind == null ? "" : kind.getLabel();
            }

            @Override
            public DiagramKind fromString(String text) {
                return null;
            }
        });
        kindBox.setTooltip(new Tooltip("Type de diagramme"));
        kindBox.valueProperty().addListener((observable, oldKind, newKind) -> {
            if (!loading && newKind != null && oldKind != null && newKind != oldKind) {
                changeKind(oldKind, newKind);
            }
        });

        nameField.getStyleClass().add("diagram-name-field");
        nameField.setPromptText("Nom du diagramme");
        nameField.setPrefColumnCount(20);
        nameField.setOnAction(event -> drawingArea.requestFocus());

        statusBadge.getStyleClass().add("diagram-status");

        undoButton.setOnAction(event -> drawingArea.undo());
        redoButton.setOnAction(event -> drawingArea.redo());
        undoButton.disableProperty().bind(drawingArea.canUndoProperty().not());
        redoButton.disableProperty().bind(drawingArea.canRedoProperty().not());

        Button zoomOutButton = toolButton("−", "Dézoomer (Ctrl+-)");
        Button zoomInButton = toolButton("+", "Zoomer (Ctrl++)");
        zoomOutButton.setOnAction(event -> viewport.zoomOut());
        zoomInButton.setOnAction(event -> viewport.zoomIn());
        zoomLabel.getStyleClass().add("diagram-zoom");
        zoomLabel.textProperty().bind(viewport.zoomProperty().multiply(100).asString("%.0f %%"));
        zoomLabel.setOnMouseClicked(event -> viewport.resetZoom());
        zoomLabel.setTooltip(new Tooltip("Revenir à 100 % (Ctrl+0)"));

        newButton.getStyleClass().add("secondary");
        newButton.setOnAction(event -> confirmDiscard(() -> startNew(kindBox.getValue())));
        mineButton.getStyleClass().add("secondary");
        mineButton.setOnAction(event -> showMyDiagrams());
        reviewButton.getStyleClass().add("secondary");
        reviewButton.setOnAction(event -> showReviewQueue());
        approveButton.getStyleClass().add("primary");
        approveButton.setOnAction(event -> approve());
        rejectButton.getStyleClass().add("secondary");
        rejectButton.setOnAction(event -> reject());
        saveButton.getStyleClass().add("primary");
        saveButton.setOnAction(event -> save(null));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox history = new HBox(4, undoButton, redoButton);
        HBox zoom = new HBox(4, zoomOutButton, zoomLabel, zoomInButton);
        zoom.setAlignment(Pos.CENTER);

        HBox toolbar = new HBox(10, kindBox, nameField, statusBadge, spacer,
                history, zoom, newButton, mineButton, saveButton);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        toolbar.getStyleClass().add("diagram-toolbar");

        messageLabel.getStyleClass().add("diagram-message");
        messageLabel.setWrapText(true);
        banner.getStyleClass().add("diagram-banner");
        banner.setWrapText(true);
        banner.setMaxWidth(Double.MAX_VALUE);

        Region infoSpacer = new Region();
        HBox.setHgrow(infoSpacer, Priority.ALWAYS);
        HBox infoRow = new HBox(12, banner, messageLabel, infoSpacer,
                reviewButton, rejectButton, approveButton);
        infoRow.getStyleClass().add("diagram-info-row");
        infoRow.setAlignment(Pos.CENTER_LEFT);
        infoRow.setPadding(new Insets(6, 16, 6, 16));
        HBox.setHgrow(banner, Priority.ALWAYS);

        return new VBox(toolbar, infoRow);
    }

    private static Button toolButton(String text, String tooltip) {
        Button button = new Button(text);
        button.getStyleClass().addAll("secondary", "diagram-tool-button");
        button.setTooltip(new Tooltip(tooltip));
        button.setFocusTraversable(false);
        return button;
    }

    private void startNew(DiagramKind kind) {
        DiagramKind chosen = kind == null ? DiagramKind.CLASS : kind;
        loading = true;
        details = null;
        kindBox.setValue(chosen);
        nameField.setText("");
        palette.show(chosen);
        drawingArea.load(new Diagram(chosen));
        dirty = false;
        loading = false;
        viewport.scrollToTopLeft();
        setMessage("");
        refreshState();
    }

    private void changeKind(DiagramKind oldKind, DiagramKind newKind) {
        drawingArea.commitPendingEdit();
        Diagram current = drawingArea.getDiagram();
        boolean empty = current.getElements().isEmpty() && current.getLinks().isEmpty();
        if (!empty) {
            Alert alert = new Alert(Alert.AlertType.CONFIRMATION,
                    "Passer à « " + newKind.getLabel() + " » efface le dessin actuel.",
                    ButtonType.OK, ButtonType.CANCEL);
            alert.setHeaderText("Changer de type de diagramme ?");
            prepare(alert);
            Optional<ButtonType> choice = alert.showAndWait();
            if (choice.isEmpty() || choice.get() != ButtonType.OK) {
                Platform.runLater(() -> {
                    loading = true;
                    kindBox.setValue(oldKind);
                    loading = false;
                });
                return;
            }
        }
        palette.show(newKind);
        drawingArea.load(new Diagram(newKind));
        viewport.scrollToTopLeft();
        refreshState();
    }

    private void open(DiagramDetails opened) {
        loading = true;
        details = opened;
        Diagram diagram;
        try {
            diagram = Diagram.fromJson(opened.content(), opened.diagramKind());
        } catch (IllegalArgumentException e) {
            diagram = new Diagram(opened.diagramKind());
        }
        diagram.setKind(opened.diagramKind());
        kindBox.setValue(diagram.getKind());
        palette.show(diagram.getKind());
        drawingArea.load(diagram);
        nameField.setText(opened.name());
        dirty = false;
        spaceDown = false;
        loading = false;
        viewport.scrollToTopLeft();
        setMessage("");
        refreshState();
    }

    private boolean isEditable() {
        return details == null || details.canEdit();
    }

    private void markDirty() {
        if (!isEditable()) {
            return;
        }
        dirty = true;
        if (details != null) {
            setMessage("Modifications non enregistrées");
        }
        refreshButtons();
    }

    private void refreshState() {
        boolean editable = isEditable();
        drawingArea.setEditable(editable);
        palette.setVisible(editable);
        palette.setManaged(editable);
        viewport.setPanMode(!editable || spaceDown);
        nameField.setEditable(editable);
        kindBox.setDisable(details != null);

        String status = details == null ? null : details.status();
        statusBadge.setText(details == null ? "Non enregistré" : DiagramModels.statusLabel(status));
        statusBadge.getStyleClass().removeAll("draft", "pending", "approved", "rejected");
        statusBadge.getStyleClass().add(DiagramModels.statusStyle(status));

        String bannerText = bannerText();
        banner.setText(bannerText);
        banner.setVisible(!bannerText.isEmpty());
        banner.setManaged(!bannerText.isEmpty());
        banner.getStyleClass().removeAll("draft", "pending", "approved", "rejected");
        banner.getStyleClass().add(DiagramModels.statusStyle(status));

        refreshButtons();
    }

    private void refreshButtons() {
        boolean editable = isEditable();
        undoButton.getParent().setVisible(editable);
        undoButton.getParent().setManaged(editable);
        saveButton.setVisible(editable);
        saveButton.setManaged(editable);
        saveButton.setText(details == null ? "Enregistrer dans un projet…" : "Enregistrer");
        saveButton.setDisable(busy || (details != null && !dirty));
        boolean canReview = details != null && details.canReview();
        approveButton.setVisible(canReview);
        approveButton.setManaged(canReview);
        rejectButton.setVisible(canReview);
        rejectButton.setManaged(canReview);
        approveButton.setDisable(busy || dirty);
        rejectButton.setDisable(busy || dirty);
        newButton.setDisable(busy);
        mineButton.setDisable(busy);
        reviewButton.setDisable(busy);
    }

    private String bannerText() {
        if (details == null) {
            return "";
        }
        String project = projectNames.get(details.projectId());
        String where = project == null ? "" : " dans le projet « " + project + " »";
        return switch (details.status()) {
            case "PENDING" -> "Envoyé" + where + " : en attente de validation par un admin du projet. "
                    + "Tu peux encore le modifier, « Enregistrer » envoie la nouvelle version.";
            case "REJECTED" -> "Refusé : " + (details.rejectionReason() == null ? "" : details.rejectionReason())
                    + "  —  Corrige-le puis clique sur « Enregistrer » pour le renvoyer.";
            case "APPROVED" -> "Approuvé" + where + " : ce diagramme est en lecture seule.";
            default -> "";
        };
    }

    private void save(Runnable after) {
        if (!isEditable() || busy) {
            return;
        }
        drawingArea.commitPendingEdit();
        if (details == null) {
            chooseProjectAndSend(after);
            return;
        }
        if (!dirty) {
            if (after != null) {
                after.run();
            }
            return;
        }
        String name = nameField.getText().isBlank() ? details.name() : nameField.getText().strip();
        String nameAtSend = nameField.getText();
        String content = drawingArea.getDiagram().toJson();
        setBusy(true, "Envoi…");
        FxAsync.run(() -> api.update(details.id(), name, content, details.version()),
                updated -> {
                    details = updated;
                    boolean nameChangedDuringSend = !nameAtSend.equals(nameField.getText());
                    dirty = nameChangedDuringSend || !content.equals(drawingArea.getDiagram().toJson());
                    if (!nameChangedDuringSend) {
                        loading = true;
                        nameField.setText(updated.name());
                        loading = false;
                    }
                    setBusy(false, dirty ? "Modifications non enregistrées"
                            : "Nouvelle version envoyée pour validation.");
                    refreshState();
                    if (after != null && !dirty) {
                        after.run();
                    }
                },
                error -> {
                    setBusy(false, "");
                    showError(error.getMessage());
                });
    }

    private void chooseProjectAndSend(Runnable after) {
        setBusy(true, "Chargement de tes projets…");
        FxAsync.run(api::projects,
                projects -> {
                    setBusy(false, "");
                    rememberProjects(projects);
                    if (projects.isEmpty()) {
                        showError("Tu n'es membre d'aucun projet pour l'instant : il faut d'abord créer un projet ou y être invité.");
                        return;
                    }
                    askProject(projects, after);
                },
                error -> {
                    setBusy(false, "");
                    showError(error.getMessage());
                });
    }

    private void askProject(List<Project> projects, Runnable after) {
        ComboBox<Project> projectBox = new ComboBox<>();
        projectBox.getItems().setAll(projects);
        projectBox.setValue(projects.get(0));
        projectBox.setMaxWidth(Double.MAX_VALUE);
        projectBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(Project project) {
                return project == null ? "" : project.name();
            }

            @Override
            public Project fromString(String text) {
                return null;
            }
        });
        TextField nameInput = new TextField(nameField.getText());
        nameInput.setPromptText("ex. Modèle du domaine");
        nameInput.setPrefColumnCount(26);

        GridPane grid = new GridPane();
        grid.setHgap(12);
        grid.setVgap(12);
        grid.setPadding(new Insets(16, 20, 8, 20));
        grid.addRow(0, new Label("Projet"), projectBox);
        grid.addRow(1, new Label("Nom"), nameInput);

        ButtonType sendType = new ButtonType("Enregistrer", ButtonBar.ButtonData.OK_DONE);
        Alert dialog = new Alert(Alert.AlertType.NONE, null, sendType, ButtonType.CANCEL);
        dialog.setTitle("Enregistrer le diagramme");
        dialog.setHeaderText("Dans quel projet enregistrer ce diagramme ?\nIl sera ensuite en attente de validation par un admin du projet.");
        dialog.getDialogPane().setContent(grid);
        prepare(dialog);
        dialog.getDialogPane().lookupButton(sendType).disableProperty().bind(
                nameInput.textProperty().isEmpty().or(projectBox.valueProperty().isNull()));
        Platform.runLater(nameInput::requestFocus);

        Optional<ButtonType> choice = dialog.showAndWait();
        if (choice.isEmpty() || choice.get() != sendType || nameInput.getText().isBlank()) {
            return;
        }
        Project project = projectBox.getValue();
        String name = nameInput.getText().strip();
        String nameAtSend = nameField.getText();
        DiagramKind kind = kindBox.getValue();
        String content = drawingArea.getDiagram().toJson();
        setBusy(true, "Envoi…");
        FxAsync.run(() -> api.create(project.id(), name, kind, content),
                created -> {
                    details = created;
                    boolean nameChangedDuringSend = !nameAtSend.equals(nameField.getText());
                    dirty = nameChangedDuringSend || !content.equals(drawingArea.getDiagram().toJson());
                    if (!nameChangedDuringSend) {
                        loading = true;
                        nameField.setText(created.name());
                        loading = false;
                    }
                    setBusy(false, dirty ? "Modifications non enregistrées"
                            : "Diagramme enregistré dans « " + project.name() + " ».");
                    refreshState();
                    if (after != null && !dirty) {
                        after.run();
                    }
                },
                error -> {
                    setBusy(false, "");
                    showError(error.getMessage());
                });
    }

    private void confirmDiscard(Runnable next) {
        drawingArea.commitPendingEdit();
        if (!dirty || !isEditable()) {
            next.run();
            return;
        }
        ButtonType saveType = new ButtonType("Enregistrer", ButtonBar.ButtonData.YES);
        ButtonType discardType = new ButtonType("Ne pas enregistrer", ButtonBar.ButtonData.NO);
        Alert alert = new Alert(Alert.AlertType.CONFIRMATION,
                "Le diagramme actuel a des modifications non enregistrées.",
                saveType, discardType, ButtonType.CANCEL);
        alert.setHeaderText("Enregistrer avant de continuer ?");
        prepare(alert);
        Optional<ButtonType> choice = alert.showAndWait();
        if (choice.isEmpty() || choice.get() == ButtonType.CANCEL) {
            return;
        }
        if (choice.get() == saveType) {
            save(next);
        } else {
            dirty = false;
            next.run();
        }
    }

    private void showMyDiagrams() {
        setBusy(true, "Chargement de tes diagrammes…");
        FxAsync.run(() -> new MyDiagrams(api.mine(), projectsOrEmpty()),
                result -> {
                    setBusy(false, "");
                    rememberProjects(result.projects());
                    pickDiagram(result.diagrams());
                },
                error -> {
                    setBusy(false, "");
                    showError(error.getMessage());
                });
    }

    private void showReviewQueue() {
        setBusy(true, "Chargement des diagrammes à valider…");
        FxAsync.run(this::reviewQueue,
                queue -> {
                    setBusy(false, "");
                    rememberProjects(queue.projects());
                    if (queue.projects().isEmpty()) {
                        setMessage("La validation est réservée aux admins de projet.");
                        return;
                    }
                    pickReviewDiagram(queue.items());
                },
                error -> {
                    setBusy(false, "");
                    showError(error.getMessage());
                });
    }

    private ReviewQueue reviewQueue() throws ApiException {
        List<Project> adminProjects = api.adminProjects().stream().filter(Project::isAdmin).toList();
        List<ReviewItem> items = new ArrayList<>();
        for (Project project : adminProjects) {
            for (DiagramSummary diagram : api.inProject(project.id())) {
                if ("PENDING".equals(diagram.status())) {
                    items.add(new ReviewItem(project, diagram));
                }
            }
        }
        return new ReviewQueue(items, adminProjects);
    }

    private void pickReviewDiagram(List<ReviewItem> items) {
        ListView<ReviewItem> list = new ListView<>();
        list.getItems().setAll(items);
        list.setPrefSize(600, 360);
        list.setPlaceholder(new Label("Aucun diagramme en attente de validation."));
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(ReviewItem item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                Label name = new Label(item.diagram().name());
                name.getStyleClass().add("diagram-row-name");
                Label meta = new Label(item.project().name() + "  ·  "
                        + item.diagram().diagramKind().getLabel() + "  ·  Auteur #"
                        + item.diagram().authorId() + "  ·  "
                        + DiagramModels.formatDate(item.diagram().updatedAt()));
                meta.getStyleClass().add("diagram-row-meta");
                setText(null);
                setGraphic(new VBox(2, name, meta));
            }
        });

        ButtonType openType = new ButtonType("Examiner", ButtonBar.ButtonData.OK_DONE);
        Alert dialog = new Alert(Alert.AlertType.NONE, null, openType, ButtonType.CLOSE);
        dialog.setTitle("Validation des diagrammes");
        dialog.setHeaderText("Diagrammes en attente dans vos projets administrés");
        dialog.getDialogPane().setContent(list);
        prepare(dialog);
        dialog.getDialogPane().lookupButton(openType).disableProperty().bind(
                list.getSelectionModel().selectedItemProperty().isNull());
        list.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2 && list.getSelectionModel().getSelectedItem() != null) {
                dialog.setResult(openType);
                dialog.close();
            }
        });
        Optional<ButtonType> choice = dialog.showAndWait();
        ReviewItem selected = list.getSelectionModel().getSelectedItem();
        if (choice.isPresent() && choice.get() == openType && selected != null) {
            confirmDiscard(() -> load(selected.diagram().id()));
        }
    }

    private void approve() {
        if (details == null || !details.canReview() || dirty || busy) {
            return;
        }
        Alert confirmation = new Alert(Alert.AlertType.CONFIRMATION,
                "Approuver « " + details.name() + " » ? Le diagramme deviendra en lecture seule.",
                ButtonType.OK, ButtonType.CANCEL);
        confirmation.setHeaderText("Valider le diagramme");
        prepare(confirmation);
        if (confirmation.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) {
            return;
        }
        Long id = details.id();
        Long version = details.version();
        setBusy(true, "Validation…");
        FxAsync.run(() -> api.approve(id, version),
                approved -> {
                    details = approved;
                    setBusy(false, "Diagramme approuvé.");
                    refreshState();
                },
                error -> {
                    setBusy(false, "");
                    showError(error.getMessage());
                });
    }

    private void reject() {
        if (details == null || !details.canReview() || dirty || busy) {
            return;
        }
        TextArea reason = new TextArea();
        reason.setPromptText("Explique les corrections attendues à l'auteur");
        reason.setWrapText(true);
        reason.setPrefRowCount(4);
        ButtonType rejectType = new ButtonType("Refuser", ButtonBar.ButtonData.OK_DONE);
        Alert dialog = new Alert(Alert.AlertType.NONE, null, rejectType, ButtonType.CANCEL);
        dialog.setTitle("Refuser le diagramme");
        dialog.setHeaderText("Motif du refus de « " + details.name() + " »");
        dialog.getDialogPane().setContent(reason);
        prepare(dialog);
        dialog.getDialogPane().lookupButton(rejectType).disableProperty().bind(
                Bindings.createBooleanBinding(() -> reason.getText().isBlank()
                        || reason.getText().strip().length() > 1000, reason.textProperty()));
        Platform.runLater(reason::requestFocus);
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != rejectType) {
            return;
        }
        Long id = details.id();
        Long version = details.version();
        String explanation = reason.getText().strip();
        setBusy(true, "Envoi du refus…");
        FxAsync.run(() -> api.reject(id, version, explanation),
                rejected -> {
                    details = rejected;
                    setBusy(false, "Diagramme refusé. Le motif est visible par l'auteur.");
                    refreshState();
                },
                error -> {
                    setBusy(false, "");
                    showError(error.getMessage());
                });
    }

    private List<Project> projectsOrEmpty() {
        try {
            return api.projects();
        } catch (ApiException e) {
            return List.of();
        }
    }

    private void pickDiagram(List<DiagramSummary> diagrams) {
        ListView<DiagramSummary> list = new ListView<>();
        list.getItems().setAll(diagrams);
        list.setPrefSize(560, 360);
        list.setPlaceholder(new Label("Tu n'as encore enregistré aucun diagramme."));
        list.setCellFactory(view -> new ListCell<>() {
            @Override
            protected void updateItem(DiagramSummary diagram, boolean empty) {
                super.updateItem(diagram, empty);
                if (empty || diagram == null) {
                    setText(null);
                    setGraphic(null);
                    return;
                }
                Label name = new Label(diagram.name());
                name.getStyleClass().add("diagram-row-name");
                String project = projectNames.get(diagram.projectId());
                Label meta = new Label(diagram.diagramKind().getLabel()
                        + (project == null ? "" : "  ·  " + project)
                        + "  ·  " + DiagramModels.formatDate(diagram.updatedAt()));
                meta.getStyleClass().add("diagram-row-meta");
                Label status = new Label(DiagramModels.statusLabel(diagram.status()));
                status.getStyleClass().addAll("diagram-status", DiagramModels.statusStyle(diagram.status()));
                Region spacer = new Region();
                HBox.setHgrow(spacer, Priority.ALWAYS);
                HBox row = new HBox(12, new VBox(2, name, meta), spacer, status);
                row.setAlignment(Pos.CENTER_LEFT);
                setText(null);
                setGraphic(row);
            }
        });

        ButtonType openType = new ButtonType("Ouvrir", ButtonBar.ButtonData.OK_DONE);
        Alert dialog = new Alert(Alert.AlertType.NONE, null, openType, ButtonType.CLOSE);
        dialog.setTitle("Mes diagrammes");
        dialog.setHeaderText("Les diagrammes que tu as enregistrés");
        dialog.getDialogPane().setContent(list);
        prepare(dialog);
        dialog.getDialogPane().lookupButton(openType).disableProperty().bind(
                list.getSelectionModel().selectedItemProperty().isNull());
        list.setOnMouseClicked(event -> {
            if (event.getClickCount() == 2 && list.getSelectionModel().getSelectedItem() != null) {
                dialog.setResult(openType);
                dialog.close();
            }
        });

        Optional<ButtonType> choice = dialog.showAndWait();
        DiagramSummary selected = list.getSelectionModel().getSelectedItem();
        if (choice.isPresent() && choice.get() == openType && selected != null) {
            confirmDiscard(() -> load(selected.id()));
        }
    }

    private void load(Long id) {
        setBusy(true, "Ouverture…");
        FxAsync.run(() -> api.get(id),
                opened -> {
                    setBusy(false, "");
                    open(opened);
                },
                error -> {
                    setBusy(false, "");
                    showError(error.getMessage());
                });
    }

    private void rememberProjects(List<Project> projects) {
        for (Project project : projects) {
            projectNames.put(project.id(), project.name());
        }
    }

    private void setBusy(boolean busy, String message) {
        this.busy = busy;
        setMessage(message);
        refreshButtons();
    }

    private void setMessage(String message) {
        messageLabel.getStyleClass().remove("error");
        messageLabel.setText(message);
    }

    private void showError(String message) {
        messageLabel.getStyleClass().remove("error");
        messageLabel.getStyleClass().add("error");
        messageLabel.setText(message);
    }

    private void prepare(Alert alert) {
        if (getScene() != null) {
            alert.initOwner(getScene().getWindow());
            alert.getDialogPane().getStylesheets().addAll(getScene().getStylesheets());
        }
        alert.getDialogPane().getStylesheets().add(
                getClass().getResource("/com/team/desktop/diagrameditor/diagram-editor.css").toExternalForm());
        alert.getDialogPane().getStyleClass().add("diagram-dialog");
        alert.getDialogPane().setMinWidth(440);
        alert.setGraphic(null);
    }
}
