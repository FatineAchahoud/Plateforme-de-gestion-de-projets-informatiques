package com.team.desktop.issue;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

import com.team.desktop.dashboard.ProjectSummary;
import com.team.desktop.github.ApiException;
import com.team.desktop.github.FxAsync;
import com.team.desktop.github.IntegrationApi;
import com.team.desktop.issue.IssueModels.AssignRequest;
import com.team.desktop.issue.IssueModels.CreateRequest;
import com.team.desktop.issue.IssueModels.HistoryEntry;
import com.team.desktop.issue.IssueModels.Issue;
import com.team.desktop.issue.IssueModels.Member;
import com.team.desktop.issue.IssueModels.StatusRequest;
import com.team.desktop.issue.IssueModels.UpdateRequest;

import javafx.beans.property.SimpleStringProperty;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ListView;
import javafx.scene.control.TableColumn;
import javafx.scene.control.TableView;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/*
 * Onglet "Problèmes" : choisir un projet, voir et filtrer ses problèmes, en déclarer,
 * et agir sur celui qui est sélectionné (modifier, statut, assignation, suppression, historique).
 * Les boutons suivent les droits renvoyés par issue-service (canEdit, canAssign...), qui les revérifie toujours.
 */
public class IssuePane extends VBox {

    /* Un choix de liste déroulante : un libellé et une valeur (null = "Tous") */
    record Choice(String label, String value) {
    }

    private final IntegrationApi issueApi;
    private final IntegrationApi projectApi;

    /* En-tête et filtres */
    private final ComboBox<ProjectSummary> projectBox = new ComboBox<>();
    private final Label roleBadge = new Label();
    private final Button declareButton = new Button("Déclarer un problème");
    private final ComboBox<Choice> statusFilter = new ComboBox<>();
    private final ComboBox<Choice> priorityFilter = new ComboBox<>();
    private final ComboBox<Choice> categoryFilter = new ComboBox<>();
    private final ComboBox<Choice> assigneeFilter = new ComboBox<>();
    private final TextField searchField = new TextField();
    private final Label statusLabel = new Label();

    /* Liste */
    private final TableView<Issue> table = new TableView<>();

    /* Détail du problème sélectionné */
    private final VBox detailCard = new VBox(12);
    private final Label emptyDetail = new Label("Sélectionne un problème dans la liste pour voir son détail.");
    private final VBox detailBody = new VBox(12);
    private final Label detailTitle = new Label();
    private final FlowPane detailBadges = new FlowPane(6, 6);
    private final Label detailDescription = new Label();
    private final GridPane detailInfo = new GridPane();
    private final Button editButton = new Button("Modifier");
    private final Button deleteButton = new Button("Supprimer");
    private final ComboBox<String> statusChoice = IssueForm.enumBox(IssueLabels.STATUSES, "OPEN");
    private final Button statusButton = new Button("Changer le statut");
    private final HBox statusRow = new HBox(8);
    private final ComboBox<Choice> assignChoice = new ComboBox<>();
    private final Button assignButton = new Button("Assigner");
    private final HBox assignRow = new HBox(8);
    private final Label rightsHint = new Label();
    private final ListView<String> historyList = new ListView<>();

    private final Map<Long, String> memberNames = new HashMap<>();
    private Issue selected;
    private boolean updatingFilters;   /* évite de recharger pendant qu'on remplit les filtres */

    public IssuePane(IntegrationApi issueApi, IntegrationApi projectApi) {
        this.issueApi = issueApi;
        this.projectApi = projectApi;
        setSpacing(16);

        getChildren().addAll(buildHeader(), buildFilters(), statusLabel, buildBody());
        statusLabel.getStyleClass().add("status");
        statusLabel.setWrapText(true);

        projectBox.valueProperty().addListener((obs, old, project) -> loadProject(project));
        declareButton.setOnAction(event -> declare());
        table.getSelectionModel().selectedItemProperty().addListener((obs, old, issue) -> showDetails(issue));
        for (ComboBox<Choice> filter : List.of(statusFilter, priorityFilter, categoryFilter, assigneeFilter)) {
            filter.valueProperty().addListener((obs, old, value) -> {
                if (!updatingFilters) {
                    reloadIssues(null);
                }
            });
        }
        searchField.setOnAction(event -> reloadIssues(null));
        editButton.setOnAction(event -> edit());
        deleteButton.setOnAction(event -> delete());
        statusButton.setOnAction(event -> changeStatus());
        assignButton.setOnAction(event -> assign());

        showDetails(null);
        show(roleBadge, false);
        declareButton.setDisable(true);
    }

    /* ---------- Construction de l'écran ---------- */

    private Node buildHeader() {
        Label projectLabel = new Label("Projet");
        projectLabel.getStyleClass().add("field-label");
        projectBox.setPrefWidth(300);
        projectBox.setPromptText("Choisis un projet");
        projectBox.setConverter(converter(ProjectSummary::name));
        roleBadge.getStyleClass().add("badge");
        declareButton.getStyleClass().add("primary");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox header = new HBox(12, projectLabel, projectBox, roleBadge, spacer, declareButton);
        header.setAlignment(Pos.CENTER_LEFT);
        return header;
    }

    private Node buildFilters() {
        fillChoices(statusFilter, "Tous les statuts", IssueLabels.STATUSES);
        fillChoices(priorityFilter, "Toutes les priorités", IssueLabels.PRIORITIES);
        fillChoices(categoryFilter, "Toutes les catégories", IssueLabels.CATEGORIES);
        assigneeFilter.setConverter(converter(Choice::label));
        assigneeFilter.getItems().setAll(new Choice("Tous les membres", null));
        assigneeFilter.getSelectionModel().selectFirst();

        searchField.setPromptText("Rechercher (titre, description) puis Entrée");
        searchField.setPrefColumnCount(22);
        Button searchButton = new Button("Rechercher");
        searchButton.getStyleClass().add("secondary");
        searchButton.setOnAction(event -> reloadIssues(null));

        FlowPane filters = new FlowPane(10, 10, statusFilter, priorityFilter, categoryFilter, assigneeFilter,
                searchField, searchButton);
        filters.setAlignment(Pos.CENTER_LEFT);
        return filters;
    }

    private Node buildBody() {
        table.getColumns().add(column("N°", 50, issue -> "#" + issue.id()));
        table.getColumns().add(column("Titre", 230, Issue::title));
        table.getColumns().add(column("Catégorie", 105, issue -> IssueLabels.category(issue.category())));
        table.getColumns().add(column("Priorité", 90, issue -> IssueLabels.priority(issue.priority())));
        table.getColumns().add(column("Statut", 90, issue -> IssueLabels.status(issue.status())));
        table.getColumns().add(column("Assigné à", 140, issue -> memberName(issue.assigneeId())));
        table.setPlaceholder(new Label("Aucun problème à afficher."));
        table.setPrefHeight(480);
        table.setMinWidth(420);
        table.getStyleClass().add("issue-table");
        HBox.setHgrow(table, Priority.ALWAYS);

        /* Carte de détail */
        detailTitle.getStyleClass().add("card-title");
        detailTitle.setWrapText(true);
        detailDescription.setWrapText(true);
        detailInfo.setHgap(12);
        detailInfo.setVgap(6);

        editButton.getStyleClass().add("secondary");
        deleteButton.getStyleClass().add("danger");
        statusButton.getStyleClass().add("secondary");
        assignButton.getStyleClass().add("secondary");
        assignChoice.setConverter(converter(Choice::label));
        assignChoice.setPrefWidth(190);
        statusRow.getChildren().addAll(statusChoice, statusButton);
        statusRow.setAlignment(Pos.CENTER_LEFT);
        assignRow.getChildren().addAll(assignChoice, assignButton);
        assignRow.setAlignment(Pos.CENTER_LEFT);
        HBox editRow = new HBox(8, editButton, deleteButton);
        rightsHint.getStyleClass().add("muted");
        rightsHint.setWrapText(true);

        Label historyTitle = new Label("Historique");
        historyTitle.getStyleClass().add("field-label");
        historyList.setPrefHeight(170);
        historyList.setPlaceholder(new Label("Aucune modification."));

        detailBody.getChildren().addAll(detailTitle, detailBadges, detailDescription, detailInfo,
                editRow, statusRow, assignRow, rightsHint, historyTitle, historyList);
        emptyDetail.getStyleClass().add("muted");
        emptyDetail.setWrapText(true);
        detailCard.getChildren().addAll(emptyDetail, detailBody);
        detailCard.getStyleClass().addAll("card", "issue-detail");
        detailCard.setPrefWidth(390);
        detailCard.setMinWidth(340);

        HBox body = new HBox(18, table, detailCard);
        body.setAlignment(Pos.TOP_LEFT);
        return body;
    }

    /* ---------- Projets ---------- */

    /* Appelé par DashboardPage après le chargement des projets (garde le projet choisi si possible) */
    public void setProjects(List<ProjectSummary> projects) {
        ProjectSummary previous = projectBox.getValue();
        projectBox.getItems().setAll(projects);
        if (projects.isEmpty()) {
            projectBox.setValue(null);
            setInfo("Tu n'es membre d'aucun projet pour l'instant.");
            return;
        }
        ProjectSummary toSelect = projects.stream()
                .filter(project -> previous != null && project.id().equals(previous.id()))
                .findFirst()
                .orElse(projects.get(0));
        projectBox.setValue(null);      /* force le rechargement, même pour le même projet */
        projectBox.setValue(toSelect);
    }

    public void showProjectsError(ApiException error) {
        projectBox.getItems().clear();
        table.getItems().clear();
        declareButton.setDisable(true);
        showError(error);
    }

    /* Nouveau projet choisi : rôle, membres (pour les noms et l'assignation), puis les problèmes */
    private void loadProject(ProjectSummary project) {
        table.getItems().clear();
        showDetails(null);
        memberNames.clear();
        if (project == null) {
            show(roleBadge, false);
            declareButton.setDisable(true);
            return;
        }
        roleBadge.setText(project.isAdmin() ? "Administrateur" : "Membre");
        roleBadge.getStyleClass().removeAll("ok", "off");
        roleBadge.getStyleClass().add(project.isAdmin() ? "ok" : "off");
        show(roleBadge, true);
        declareButton.setDisable(false);

        setInfo("Chargement des membres du projet...");
        FxAsync.run(() -> projectApi.get("/api/projects/" + project.id() + "/members", Member[].class),
                members -> {
                    if (!isCurrent(project)) {
                        return;
                    }
                    fillMembers(members == null ? List.of() : List.of(members));
                    reloadIssues(null);
                },
                error -> {
                    if (!isCurrent(project)) {
                        return;
                    }
                    fillMembers(List.of());   /* les problèmes restent lisibles, avec des numéros d'utilisateur */
                    reloadIssues(null);
                    showError(error);
                });
    }

    private void fillMembers(List<Member> members) {
        updatingFilters = true;
        memberNames.clear();
        members.forEach(member -> memberNames.put(member.userId(), member.display()));

        assigneeFilter.getItems().setAll(new Choice("Tous les membres", null));
        assignChoice.getItems().setAll(new Choice("Personne", null));
        for (Member member : members) {
            Choice choice = new Choice(member.display(), String.valueOf(member.userId()));
            assigneeFilter.getItems().add(choice);
            assignChoice.getItems().add(choice);
        }
        assigneeFilter.getSelectionModel().selectFirst();
        updatingFilters = false;
    }

    /* ---------- Liste ---------- */

    /* Recharge la liste avec les filtres ; reselect : id du problème à resélectionner */
    private void reloadIssues(Long reselect) {
        ProjectSummary project = projectBox.getValue();
        if (project == null) {
            return;
        }
        Long keep = reselect != null ? reselect : (selected == null ? null : selected.id());
        StringBuilder path = new StringBuilder("/api/issues?projectId=").append(project.id());
        appendFilter(path, "status", statusFilter.getValue());
        appendFilter(path, "priority", priorityFilter.getValue());
        appendFilter(path, "category", categoryFilter.getValue());
        appendFilter(path, "assigneeId", assigneeFilter.getValue());
        String search = searchField.getText() == null ? "" : searchField.getText().trim();
        if (!search.isEmpty()) {
            path.append("&search=").append(URLEncoder.encode(search, StandardCharsets.UTF_8));
        }

        setInfo("Chargement des problèmes...");
        FxAsync.run(() -> issueApi.get(path.toString(), Issue[].class),
                issues -> {
                    if (!isCurrent(project)) {
                        return;
                    }
                    List<Issue> list = issues == null ? List.of() : List.of(issues);
                    table.getItems().setAll(list);
                    setInfo(list.isEmpty() ? "Aucun problème ne correspond." : list.size() + " problème(s).");
                    table.getItems().stream()
                            .filter(issue -> issue.id().equals(keep))
                            .findFirst()
                            .ifPresentOrElse(issue -> table.getSelectionModel().select(issue),
                                    () -> showDetails(null));
                },
                error -> {
                    if (isCurrent(project)) {
                        table.getItems().clear();
                        showDetails(null);
                        showError(error);
                    }
                });
    }

    /* ---------- Détail ---------- */

    private void showDetails(Issue issue) {
        selected = issue;
        show(emptyDetail, issue == null);
        show(detailBody, issue != null);
        if (issue == null) {
            return;
        }
        detailTitle.setText("#" + issue.id() + "  " + issue.title());
        detailBadges.getChildren().setAll(
                badge(IssueLabels.status(issue.status()), "issue-status-" + issue.status()),
                badge(IssueLabels.priority(issue.priority()), "issue-priority-" + issue.priority()),
                badge(IssueLabels.category(issue.category()), "off"));
        detailDescription.setText(issue.description() == null || issue.description().isBlank()
                ? "(pas de description)" : issue.description());

        detailInfo.getChildren().clear();
        infoRow(0, "Déclaré par", memberName(issue.reporterId()));
        infoRow(1, "Assigné à", memberName(issue.assigneeId()));
        infoRow(2, "Créé le", IssueLabels.date(issue.createdAt()));
        infoRow(3, "Mis à jour", IssueLabels.date(issue.updatedAt()));
        infoRow(4, "Résolu le", IssueLabels.date(issue.resolvedAt()));

        /* Les actions visibles = les droits donnés par le serveur */
        show(editButton, issue.canEdit());
        show(deleteButton, issue.canDelete());
        show(statusRow, issue.canChangeStatus());
        show(assignRow, issue.canAssign());
        statusChoice.setValue(issue.status());
        assignChoice.getItems().stream()
                .filter(choice -> choice.value() == null
                        ? issue.assigneeId() == null
                        : choice.value().equals(String.valueOf(issue.assigneeId())))
                .findFirst()
                .ifPresent(assignChoice::setValue);
        boolean anyRight = issue.canEdit() || issue.canDelete() || issue.canChangeStatus() || issue.canAssign();
        rightsHint.setText(anyRight
                ? rightsSummary(issue)
                : "Tu peux consulter ce problème. Seuls l'administrateur, l'auteur ou le membre assigné peuvent le modifier.");

        loadHistory(issue);
    }

    private void loadHistory(Issue issue) {
        historyList.getItems().setAll("Chargement...");
        FxAsync.run(() -> issueApi.get("/api/issues/" + issue.id() + "/history", HistoryEntry[].class),
                entries -> {
                    if (selected == null || !selected.id().equals(issue.id())) {
                        return;
                    }
                    historyList.getItems().clear();
                    if (entries != null) {
                        for (int i = entries.length - 1; i >= 0; i--) {   /* le plus récent en haut */
                            historyList.getItems().add(describe(entries[i]));
                        }
                    }
                },
                error -> historyList.getItems().setAll("Historique indisponible : " + error.getMessage()));
    }

    private String describe(HistoryEntry entry) {
        String who = memberName(entry.changedBy());
        String when = IssueLabels.date(entry.changedAt());
        if ("creation".equals(entry.field())) {
            return when + " — " + who + " a déclaré le problème";
        }
        return when + " — " + who + " : " + IssueLabels.field(entry.field()) + " « "
                + readable(entry.field(), entry.oldValue()) + " » → « " + readable(entry.field(), entry.newValue()) + " »";
    }

    private String readable(String field, String value) {
        if (value == null) {
            return "vide";
        }
        return switch (field) {
            case "status" -> IssueLabels.status(value);
            case "priority" -> IssueLabels.priority(value);
            case "category" -> IssueLabels.category(value);
            case "assignee" -> memberName(Long.valueOf(value));
            default -> value.length() > 60 ? value.substring(0, 57) + "..." : value;
        };
    }

    /* ---------- Actions ---------- */

    private void declare() {
        ProjectSummary project = projectBox.getValue();
        if (project == null) {
            return;
        }
        IssueForm.show(null, true).ifPresent(form -> {
            setInfo("Déclaration en cours...");
            FxAsync.run(() -> issueApi.post("/api/issues", new CreateRequest(project.id(), form.title(),
                            form.description(), form.category(), form.priority()), Issue.class),
                    created -> {
                        setInfo("Problème #" + created.id() + " déclaré.");
                        reloadIssues(created.id());
                    },
                    this::showError);
        });
    }

    private void edit() {
        Issue issue = selected;
        if (issue == null) {
            return;
        }
        IssueForm.show(issue, issue.canChangePriority()).ifPresent(form -> {
            setInfo("Enregistrement...");
            FxAsync.run(() -> issueApi.put("/api/issues/" + issue.id(), form, Issue.class),
                    this::afterChange,
                    this::showError);
        });
    }

    private void changeStatus() {
        Issue issue = selected;
        String status = statusChoice.getValue();
        if (issue == null || status == null || status.equals(issue.status())) {
            return;
        }
        setInfo("Changement de statut...");
        FxAsync.run(() -> issueApi.put("/api/issues/" + issue.id() + "/status", new StatusRequest(status), Issue.class),
                this::afterChange,
                this::showError);
    }

    private void assign() {
        Issue issue = selected;
        Choice choice = assignChoice.getValue();
        if (issue == null || choice == null) {
            return;
        }
        Long assigneeId = choice.value() == null ? null : Long.valueOf(choice.value());
        setInfo("Assignation...");
        FxAsync.run(() -> issueApi.put("/api/issues/" + issue.id() + "/assignee", new AssignRequest(assigneeId), Issue.class),
                this::afterChange,
                this::showError);
    }

    private void delete() {
        Issue issue = selected;
        if (issue == null) {
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Supprimer le problème #" + issue.id() + " « " + issue.title() + " » et son historique ?",
                ButtonType.OK, ButtonType.CANCEL);
        confirm.setHeaderText(null);
        confirm.showAndWait()
                .filter(button -> button == ButtonType.OK)
                .ifPresent(button -> FxAsync.run(() -> {
                            issueApi.delete("/api/issues/" + issue.id());
                            return null;
                        },
                        ignored -> {
                            setInfo("Problème #" + issue.id() + " supprimé.");
                            selected = null;
                            reloadIssues(null);
                        },
                        this::showError));
    }

    /* Après une modification : on recharge la liste (les filtres peuvent l'exclure) en gardant la sélection */
    private void afterChange(Issue updated) {
        setInfo("Problème #" + updated.id() + " mis à jour.");
        reloadIssues(updated.id());
    }

    /* Appelé par le bouton "Actualiser" de DashboardPage */
    public void reload() {
        ProjectSummary project = projectBox.getValue();
        if (project != null) {
            loadProject(project);
        }
    }

    /* ---------- Outils ---------- */

    private String rightsSummary(Issue issue) {
        StringBuilder text = new StringBuilder("Tes droits sur ce problème : ");
        if (issue.canEdit()) {
            text.append("modifier, ");
        }
        if (issue.canChangeStatus()) {
            text.append("changer le statut, ");
        }
        if (issue.canAssign()) {
            text.append("assigner, ");
        }
        if (issue.canDelete()) {
            text.append("supprimer, ");
        }
        return text.substring(0, text.length() - 2) + ".";
    }

    private String memberName(Long userId) {
        if (userId == null) {
            return "—";
        }
        return memberNames.getOrDefault(userId, "Utilisateur #" + userId);
    }

    private boolean isCurrent(ProjectSummary project) {
        ProjectSummary current = projectBox.getValue();
        return current != null && current.id().equals(project.id());
    }

    private void infoRow(int row, String name, String value) {
        Label label = new Label(name);
        label.getStyleClass().add("muted");
        detailInfo.addRow(row, label, new Label(value));
    }

    private static Label badge(String text, String styleClass) {
        Label badge = new Label(text);
        badge.getStyleClass().addAll("badge", styleClass);
        return badge;
    }

    private static void appendFilter(StringBuilder path, String name, Choice choice) {
        if (choice != null && choice.value() != null) {
            path.append('&').append(name).append('=').append(choice.value());
        }
    }

    private static void fillChoices(ComboBox<Choice> box, String allLabel, Map<String, String> labels) {
        box.setConverter(converter(Choice::label));
        box.getItems().add(new Choice(allLabel, null));
        labels.forEach((value, label) -> box.getItems().add(new Choice(label, value)));
        box.getSelectionModel().selectFirst();
    }

    private static TableColumn<Issue, String> column(String title, double width, Function<Issue, String> value) {
        TableColumn<Issue, String> column = new TableColumn<>(title);
        column.setPrefWidth(width);
        column.setCellValueFactory(cell -> new SimpleStringProperty(value.apply(cell.getValue())));
        return column;
    }

    private void setInfo(String message) {
        statusLabel.getStyleClass().remove("error");
        statusLabel.setText(message);
    }

    private void showError(ApiException error) {
        if (!statusLabel.getStyleClass().contains("error")) {
            statusLabel.getStyleClass().add("error");
        }
        statusLabel.setText("Erreur : " + error.getMessage());
    }

    static void show(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }

    static <T> StringConverter<T> converter(Function<T, String> toText) {
        return new StringConverter<>() {
            @Override
            public String toString(T item) {
                return item == null ? "" : toText.apply(item);
            }

            @Override
            public T fromString(String text) {
                return null;
            }
        };
    }
}
