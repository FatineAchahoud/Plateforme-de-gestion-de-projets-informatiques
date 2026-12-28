package com.team.desktop.task;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import com.team.desktop.github.FxAsync;
import com.team.desktop.github.IntegrationApi;
import com.team.desktop.task.TaskModels.Board;
import com.team.desktop.task.TaskModels.ProjectRef;
import com.team.desktop.task.TaskModels.TaskItem;
import com.team.desktop.task.TaskModels.TaskPriority;
import com.team.desktop.task.TaskModels.TaskStatus;

import javafx.css.PseudoClass;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.CheckBox;
import javafx.scene.control.ComboBox;
import javafx.scene.control.ContextMenu;
import javafx.scene.control.Label;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.TextField;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;
import javafx.scene.input.Dragboard;
import javafx.scene.input.MouseButton;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.stage.Window;
import javafx.util.StringConverter;

/*
 * Module "Tâches" (partie de Nada) :
 *  - choix du projet, tableau Kanban à 4 colonnes (À faire, En cours, En relecture, Terminée)
 *  - glisser-déposer pour changer le statut, création et modification, auto-affectation
 *  - historique d'une tâche, recherche, filtre par priorité, « Mes tâches »
 */
public class TasksPage extends VBox {

    private static final String CSS = "/com/team/desktop/task/tasks.css";
    private static final DataFormat TASK_FORMAT = new DataFormat("application/x-tesserae-task");
    private static final PseudoClass DROP = PseudoClass.getPseudoClass("drop");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");
    private static final Comparator<TaskItem> BY_PRIORITY = Comparator.comparing(TaskItem::priority,
            Comparator.nullsLast(Comparator.reverseOrder()));

    private final TaskApiClient api;
    private final Long currentUserId;

    private final Label loadingLabel = new Label();
    private final Label statusLabel = new Label();
    private final ComboBox<ProjectRef> projectBox = new ComboBox<>();
    private final TextField searchField = new TextField();
    private final ComboBox<TaskPriority> priorityBox = new ComboBox<>();
    private final CheckBox mineOnly = new CheckBox("Mes tâches");
    private final Button addButton = new Button("+ Nouvelle tâche");

    private final Map<TaskStatus, VBox> cardBoxes = new EnumMap<>(TaskStatus.class);
    private final Map<TaskStatus, Label> counters = new EnumMap<>(TaskStatus.class);
    private final Map<Long, TaskItem> byId = new HashMap<>();
    private Board board;
    private boolean updatingProjects = false;

    public TasksPage(IntegrationApi api, Long currentUserId) {
        this.api = new TaskApiClient(api);
        this.currentUserId = currentUserId;

        setSpacing(16);
        getStyleClass().add("content");
        getStylesheets().add(getClass().getResource(CSS).toExternalForm());
        getChildren().addAll(buildHeader(), buildFrieze(), buildStatus(), buildToolbar(), buildBoard());

        parentProperty().addListener((obs, oldParent, newParent) -> {
            if (newParent != null) {
                refresh();
            }
        });
    }

    // ===================== Construction de l'écran =====================

    private HBox buildHeader() {
        Label title = new Label("Tâches");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("Le travail de chaque projet, pièce par pièce");
        subtitle.getStyleClass().add("page-subtitle");

        loadingLabel.getStyleClass().add("muted");

        Button refreshBtn = new Button("Actualiser");
        refreshBtn.getStyleClass().add("secondary");
        refreshBtn.setOnAction(e -> refresh());

        addButton.getStyleClass().add("primary");
        addButton.setDisable(true);
        addButton.setOnAction(e -> createTask());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox row = new HBox(10, new VBox(4, title, subtitle), spacer, loadingLabel, refreshBtn, addButton);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private Region buildFrieze() {
        Region frieze = new Region();
        frieze.getStyleClass().add("frieze");
        VBox.setMargin(frieze, new Insets(-4, -44, 0, -44));
        return frieze;
    }

    private Label buildStatus() {
        statusLabel.getStyleClass().add("status");
        statusLabel.setWrapText(true);
        hide(statusLabel);
        return statusLabel;
    }

    private VBox buildToolbar() {
        projectBox.setPromptText("Choisir un projet");
        projectBox.setPrefWidth(250);
        projectBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(ProjectRef project) {
                return project == null ? "" : project.name();
            }

            @Override
            public ProjectRef fromString(String text) {
                return null;
            }
        });
        projectBox.valueProperty().addListener((obs, oldValue, newValue) -> {
            if (!updatingProjects) {
                addButton.setDisable(newValue == null);
                loadBoard();
            }
        });

        searchField.setPromptText("Rechercher une tâche...");
        searchField.setPrefWidth(220);
        searchField.textProperty().addListener((obs, oldValue, newValue) -> render());

        List<TaskPriority> options = new ArrayList<>();
        options.add(null);
        options.addAll(List.of(TaskPriority.values()));
        priorityBox.getItems().setAll(options);
        priorityBox.setValue(null);
        priorityBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(TaskPriority priority) {
                return priority == null ? "Toutes priorités" : priority.toString();
            }

            @Override
            public TaskPriority fromString(String text) {
                return null;
            }
        });
        priorityBox.valueProperty().addListener((obs, oldValue, newValue) -> render());
        mineOnly.selectedProperty().addListener((obs, oldValue, newValue) -> render());

        Button reset = new Button("Réinitialiser");
        reset.getStyleClass().add("secondary");
        reset.setOnAction(e -> {
            searchField.clear();
            priorityBox.setValue(null);
            mineOnly.setSelected(false);
        });

        HBox bar = new HBox(10, projectBox, searchField, priorityBox, mineOnly, reset);
        bar.setAlignment(Pos.CENTER_LEFT);

        Label hint = new Label("Glisse une carte vers une autre colonne pour changer son statut. "
                + "Double-clic : modifier. Clic droit : plus d'actions.");
        hint.getStyleClass().add("task-hint");
        hint.setWrapText(true);

        VBox toolbar = new VBox(6, bar, hint);
        toolbar.getStyleClass().add("task-toolbar");
        return toolbar;
    }

    private HBox buildBoard() {
        HBox row = new HBox(16);
        for (TaskStatus status : TaskStatus.values()) {
            row.getChildren().add(buildColumn(status));
        }
        VBox.setVgrow(row, Priority.ALWAYS);
        return row;
    }

    private VBox buildColumn(TaskStatus target) {
        Label name = new Label(target.toString());
        name.getStyleClass().add("task-column-title");
        Label count = new Label("0");
        count.getStyleClass().addAll("badge", "off");
        counters.put(target, count);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox head = new HBox(8, name, spacer, count);
        head.setAlignment(Pos.CENTER_LEFT);

        VBox cards = new VBox(10);
        cardBoxes.put(target, cards);
        ScrollPane scroll = new ScrollPane(cards);
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("list-scroll");
        VBox.setVgrow(scroll, Priority.ALWAYS);

        VBox column = new VBox(12, head, scroll);
        column.getStyleClass().add("task-column");
        column.setPrefWidth(10);                      // les 4 colonnes partagent la largeur à parts égales
        column.setMaxWidth(Double.MAX_VALUE);
        HBox.setHgrow(column, Priority.ALWAYS);

        // Glisser-déposer : déposer une carte dans cette colonne change son statut
        column.setOnDragOver(e -> {
            if (e.getDragboard().hasContent(TASK_FORMAT)) {
                e.acceptTransferModes(TransferMode.MOVE);
            }
            e.consume();
        });
        column.setOnDragEntered(e -> column.pseudoClassStateChanged(DROP, true));
        column.setOnDragExited(e -> column.pseudoClassStateChanged(DROP, false));
        column.setOnDragDropped(e -> {
            boolean done = false;
            Dragboard db = e.getDragboard();
            if (db.hasContent(TASK_FORMAT) && db.getContent(TASK_FORMAT) instanceof Long id) {
                TaskItem task = byId.get(id);
                if (task != null && task.status() != target) {
                    moveTask(task, target);
                    done = true;
                }
            }
            e.setDropCompleted(done);
            e.consume();
        });
        return column;
    }

    private VBox buildCard(TaskItem t) {
        Label title = new Label(t.title());
        title.setWrapText(true);
        title.getStyleClass().add("task-title");

        Label priority = new Label(t.priority() == null ? "" : t.priority().toString());
        priority.getStyleClass().addAll("task-chip", t.priority() == null ? "task-prio-medium" : t.priority().cssClass());
        Label type = new Label(t.type() == null ? "" : t.type().toString());
        type.getStyleClass().add("task-meta");
        HBox tags = new HBox(8, priority, type);
        tags.setAlignment(Pos.CENTER_LEFT);

        Label who = new Label(assigneeText(t));
        who.getStyleClass().add("task-meta");

        VBox card = new VBox(8, title, tags, who);
        card.getStyleClass().add("task-card");

        LocalDate due = TaskModels.parseDate(t.dueDate());
        if (due != null) {
            Label dueLabel = new Label("Échéance : " + DATE.format(due));
            dueLabel.getStyleClass().add("task-meta");
            if (t.status() != TaskStatus.DONE && due.isBefore(LocalDate.now())) {
                dueLabel.getStyleClass().add("task-overdue");
            }
            card.getChildren().add(dueLabel);
        }

        // Glisser
        card.setOnDragDetected(e -> {
            Dragboard db = card.startDragAndDrop(TransferMode.MOVE);
            ClipboardContent content = new ClipboardContent();
            content.put(TASK_FORMAT, t.id());
            db.setContent(content);
            db.setDragView(card.snapshot(null, null));
            e.consume();
        });
        // Double-clic : modifier
        card.setOnMouseClicked(e -> {
            if (e.getButton() == MouseButton.PRIMARY && e.getClickCount() == 2) {
                editTask(t);
            }
        });
        // Clic droit : menu
        boolean mine = isMine(t);
        MenuItem edit = new MenuItem("Modifier");
        edit.setOnAction(e -> editTask(t));
        MenuItem take = new MenuItem("Je prends cette tâche");
        take.setDisable(mine);
        take.setOnAction(e -> takeTask(t));
        MenuItem release = new MenuItem("Libérer la tâche");
        release.setDisable(!mine);
        release.setOnAction(e -> releaseTask(t));
        MenuItem history = new MenuItem("Historique");
        history.setOnAction(e -> showHistory(t));
        MenuItem delete = new MenuItem("Supprimer");
        delete.setOnAction(e -> deleteTask(t));
        ContextMenu menu = new ContextMenu(edit, take, release, history, new SeparatorMenuItem(), delete);
        card.setOnContextMenuRequested(e -> {
            menu.show(card, e.getScreenX(), e.getScreenY());
            e.consume();
        });
        return card;
    }

    // ===================== Données =====================

    public void refresh() {
        clearStatus();
        loadProjects();
    }

    private void loadProjects() {
        loadingLabel.setText("Chargement...");
        FxAsync.run(api::listMyProjects,
                projects -> {
                    loadingLabel.setText("");
                    ProjectRef previous = projectBox.getValue();
                    ProjectRef selected = projects.stream()
                            .filter(p -> previous != null && p.id().equals(previous.id()))
                            .findFirst()
                            .orElse(projects.isEmpty() ? null : projects.get(0));

                    updatingProjects = true;
                    projectBox.getItems().setAll(projects);
                    projectBox.setValue(selected);
                    updatingProjects = false;

                    addButton.setDisable(selected == null);
                    if (selected == null) {
                        board = null;
                        byId.clear();
                        render();
                        showInfo("Tu n'es membre d'aucun projet. Crée-en un dans le module « Projets ».");
                    } else {
                        loadBoard();
                    }
                },
                error -> {
                    loadingLabel.setText("");
                    showError(error.getMessage());
                });
    }

    private void loadBoard() {
        ProjectRef project = projectBox.getValue();
        if (project == null) {
            board = null;
            byId.clear();
            render();
            return;
        }
        long projectId = project.id();
        loadingLabel.setText("Chargement...");
        FxAsync.run(() -> api.getBoard(projectId),
                loaded -> {
                    loadingLabel.setText("");
                    ProjectRef current = projectBox.getValue();
                    if (current == null || !current.id().equals(projectId)) {
                        return;   // l'utilisateur a changé de projet entre-temps
                    }
                    clearStatus();
                    board = loaded;
                    byId.clear();
                    for (TaskStatus status : TaskStatus.values()) {
                        loaded.column(status).forEach(t -> byId.put(t.id(), t));
                    }
                    render();
                },
                error -> {
                    loadingLabel.setText("");
                    showError(error.getMessage());
                    board = null;
                    byId.clear();
                    render();
                });
    }

    private void render() {
        for (TaskStatus status : TaskStatus.values()) {
            List<TaskItem> tasks = board == null ? List.of()
                    : board.column(status).stream().filter(this::matches).sorted(BY_PRIORITY).toList();
            counters.get(status).setText(String.valueOf(tasks.size()));
            VBox box = cardBoxes.get(status);
            box.getChildren().clear();
            if (tasks.isEmpty()) {
                Label empty = new Label("Aucune tâche");
                empty.getStyleClass().add("empty-label");
                box.getChildren().add(empty);
            } else {
                tasks.forEach(t -> box.getChildren().add(buildCard(t)));
            }
        }
    }

    /* Filtres côté client : les tâches du projet sont déjà chargées */
    private boolean matches(TaskItem t) {
        TaskPriority priority = priorityBox.getValue();
        if (priority != null && t.priority() != priority) {
            return false;
        }
        if (mineOnly.isSelected() && !isMine(t)) {
            return false;
        }
        String query = searchField.getText() == null ? "" : searchField.getText().trim().toLowerCase(Locale.ROOT);
        if (query.isEmpty()) {
            return true;
        }
        String description = t.description() == null ? "" : t.description();
        return t.title().toLowerCase(Locale.ROOT).contains(query)
                || description.toLowerCase(Locale.ROOT).contains(query);
    }

    // ===================== Actions =====================

    private void createTask() {
        ProjectRef project = projectBox.getValue();
        if (project == null) {
            return;
        }
        TaskFormDialog.show(owner(), dialogCss(), null).ifPresent(form -> {
            Map<String, Object> body = body(form);
            body.put("projectId", project.id());
            FxAsync.run(() -> api.create(body),
                    created -> loadBoard(),
                    error -> showError(error.getMessage()));
        });
    }

    private void editTask(TaskItem t) {
        TaskFormDialog.show(owner(), dialogCss(), t).ifPresent(form ->
                FxAsync.run(() -> api.update(t.id(), body(form)),
                        updated -> loadBoard(),
                        error -> showError(error.getMessage())));
    }

    private void moveTask(TaskItem t, TaskStatus target) {
        FxAsync.run(() -> api.changeStatus(t.id(), target),
                moved -> loadBoard(),
                error -> showError(error.getMessage()));
    }

    private void takeTask(TaskItem t) {
        FxAsync.run(() -> api.selfAssign(t.id()),
                updated -> loadBoard(),
                error -> showError(error.getMessage()));
    }

    private void releaseTask(TaskItem t) {
        FxAsync.run(() -> api.assign(t.id(), null),
                updated -> loadBoard(),
                error -> showError(error.getMessage()));
    }

    private void showHistory(TaskItem t) {
        FxAsync.run(() -> api.history(t.id()),
                items -> TaskHistoryDialog.show(owner(), dialogCss(), t, items, currentUserId),
                error -> showError(error.getMessage()));
    }

    private void deleteTask(TaskItem t) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Supprimer la tâche « " + t.title() + " » et son historique ?",
                ButtonType.OK, ButtonType.CANCEL);
        confirm.setHeaderText(null);
        confirm.showAndWait()
                .filter(button -> button == ButtonType.OK)
                .ifPresent(button -> FxAsync.run(() -> {
                            api.delete(t.id());
                            return null;
                        },
                        ignored -> loadBoard(),
                        error -> showError(error.getMessage())));
    }

    private Map<String, Object> body(TaskFormDialog.Form form) {
        Map<String, Object> body = new LinkedHashMap<>();
        body.put("title", form.title());
        body.put("description", form.description());
        body.put("priority", form.priority().name());
        body.put("type", form.type().name());
        body.put("dueDate", form.dueDate() == null ? null : form.dueDate().toString());
        return body;
    }

    // ===================== Utilitaires =====================

    private boolean isMine(TaskItem t) {
        return currentUserId != null && currentUserId.equals(t.assigneeId());
    }

    private String assigneeText(TaskItem t) {
        if (t.assigneeId() == null) {
            return "Non assignée";
        }
        return isMine(t) ? "Assignée à moi" : "Assignée à l'utilisateur n° " + t.assigneeId();
    }

    private Window owner() {
        return getScene() == null ? null : getScene().getWindow();
    }

    private List<String> dialogCss() {
        return List.of(getClass().getResource(CSS).toExternalForm());
    }

    private void clearStatus() {
        statusLabel.setText("");
        statusLabel.getStyleClass().remove("error");
        hide(statusLabel);
    }

    private void showInfo(String message) {
        statusLabel.getStyleClass().remove("error");
        statusLabel.setText(message);
        show(statusLabel);
    }

    private void showError(String message) {
        if (!statusLabel.getStyleClass().contains("error")) {
            statusLabel.getStyleClass().add("error");
        }
        statusLabel.setText("Erreur : " + (message == null ? "inconnue" : message));
        show(statusLabel);
    }

    private static void show(Node node) {
        node.setVisible(true);
        node.setManaged(true);
    }

    private static void hide(Node node) {
        node.setVisible(false);
        node.setManaged(false);
    }
}
