package com.team.desktop.project;

import java.util.ArrayList;
import java.util.List;

import com.team.desktop.github.ApiException;
import com.team.desktop.github.FxAsync;
import com.team.desktop.github.IntegrationApi;
import com.team.desktop.project.ProjectModels.*;
import com.team.desktop.ui.Assets;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextField;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.GridPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/*
 * Module "Projets" (partie de Rabie) dans Tesserae :
 *  - KPI rapides (Total, En cours, Terminés, En retard)
 *  - Barre de recherche & filtres (statut, rôle, stack technologique) + pagination
 *  - Espace maître-détail : liste des projets à gauche, fiche complète à droite
 *    (Aperçu & CRUD, Équipe & rôles, Invitations, Stacks technologiques)
 *  - Fenêtre "Invitations" pour rejoindre un projet par lien/token ou répondre aux emails en attente.
 */
public class ProjectsPage extends ScrollPane {

    private static final int PAGE_SIZE = 10;

    private final ProjectApiClient api;

    /* En-tête & statut global */
    private final Label loadingLabel = new Label();
    private final Label globalStatusLabel = new Label();

    /* KPI */
    private final Label kpiTotal = new Label("—");
    private final Label kpiInProgress = new Label("—");
    private final Label kpiCompleted = new Label("—");
    private final Label kpiOverdue = new Label("—");

    /* Filtres */
    private final TextField searchField = new TextField();
    private final ComboBox<String> statusFilterBox = new ComboBox<>();
    private final ComboBox<String> roleFilterBox = new ComboBox<>();
    private final ComboBox<TechStackItem> stackFilterBox = new ComboBox<>();

    /* Liste de gauche + pagination */
    private final VBox projectListContainer = new VBox(10);
    private final Button prevPageBtn = new Button("← Précédent");
    private final Button nextPageBtn = new Button("Suivant →");
    private final Label pageInfoLabel = new Label("Page 1 / 1");

    /* Panneau de détail à droite */
    private final VBox detailCard = new VBox(16);
    private final Label emptyDetailLabel = new Label("Sélectionne un projet à gauche ou clique sur « + Nouveau projet » pour commencer.");
    private final VBox detailContent = new VBox(16);

    private final Label detailTitle = new Label();
    private final Label detailStatusBadge = new Label();
    private final Label detailRoleBadge = new Label();
    private final Label detailOverdueBadge = new Label("En retard");
    private final ComboBox<String> quickStatusBox = new ComboBox<>();
    private final Button editProjectBtn = new Button("Modifier");
    private final Button deleteProjectBtn = new Button("Supprimer");
    private final HBox adminActionsRow = new HBox(8);

    private final Label overviewDescription = new Label();
    private final Label overviewStart = new Label();
    private final Label overviewDeadline = new Label();
    private final Label overviewMembers = new Label();
    private final Label overviewCreated = new Label();
    private final FlowPane overviewStacks = new FlowPane(6, 6);

    private final TeamMembersPane teamMembersPane;
    private final InvitationsPane invitationsPane;
    private final TechStacksPane techStacksPane;

    /* État courant */
    private int currentPage = 0;
    private List<TechStackItem> techStackCatalog = List.of();
    private List<ProjectItem> displayedProjects = List.of();
    private ProjectItem selectedProject;
    private boolean updatingStatusBoxProgrammatically = false;

    public ProjectsPage(IntegrationApi projectApi) {
        this(projectApi, null);
    }

    public ProjectsPage(IntegrationApi projectApi, IntegrationApi userApi) {
        this.api = new ProjectApiClient(projectApi, userApi);

        this.teamMembersPane = new TeamMembersPane(api, this::reloadCurrentState);
        this.invitationsPane = new InvitationsPane(api);
        this.techStacksPane = new TechStacksPane(api, this::reloadCurrentState);

        VBox page = new VBox(16,
                buildHeader(),
                buildFrieze(),
                buildGlobalStatus(),
                buildKpiStrip(),
                buildFilterBar(),
                buildMasterDetail());
        page.getStyleClass().add("content");

        setContent(page);
        setFitToWidth(true);
        getStyleClass().add("page-scroll");
        getStylesheets().add(getClass().getResource("/com/team/desktop/project/projects.css").toExternalForm());

        parentProperty().addListener((obs, oldParent, newParent) -> {
            if (newParent != null) {
                refresh();
            }
        });
    }

    private HBox buildHeader() {
        Label title = new Label("Projets");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("Crée tes projets, constitue tes équipes et organise tes stacks technologiques.");
        subtitle.getStyleClass().add("page-subtitle");

        loadingLabel.getStyleClass().add("muted");

        Button refreshBtn = new Button("Actualiser");
        refreshBtn.getStyleClass().add("secondary");
        refreshBtn.setOnAction(e -> refresh());

        Button myInvitesBtn = new Button("Invitations");
        myInvitesBtn.getStyleClass().add("secondary");
        myInvitesBtn.setOnAction(e -> openMyInvitationsDialog());

        Button createBtn = new Button("+ Nouveau projet");
        createBtn.getStyleClass().add("primary");
        createBtn.setOnAction(e -> openCreateDialog());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        HBox row = new HBox(10, new VBox(4, title, subtitle), spacer, loadingLabel, refreshBtn, myInvitesBtn, createBtn);
        row.setAlignment(Pos.CENTER_LEFT);
        return row;
    }

    private Region buildFrieze() {
        Region frieze = new Region();
        frieze.getStyleClass().add("frieze");
        VBox.setMargin(frieze, new Insets(-4, -44, 0, -44));
        return frieze;
    }

    private Label buildGlobalStatus() {
        globalStatusLabel.getStyleClass().add("status");
        globalStatusLabel.setWrapText(true);
        hide(globalStatusLabel);
        return globalStatusLabel;
    }

    private HBox buildKpiStrip() {
        HBox strip = new HBox(14,
                kpiCard("Total projets", kpiTotal, null),
                kpiCard("En cours", kpiInProgress, "accent-progress"),
                kpiCard("Terminés", kpiCompleted, "accent-done"),
                kpiCard("En retard", kpiOverdue, "accent-overdue"));
        for (Node child : strip.getChildren()) {
            HBox.setHgrow(child, Priority.ALWAYS);
        }
        return strip;
    }

    private VBox kpiCard(String labelText, Label valueLabel, String accentClass) {
        valueLabel.getStyleClass().add("proj-kpi-value");
        if (accentClass != null) {
            valueLabel.getStyleClass().add(accentClass);
        }
        Label label = new Label(labelText);
        label.getStyleClass().add("proj-kpi-label");
        VBox card = new VBox(2, valueLabel, label);
        card.getStyleClass().add("proj-kpi-card");
        card.setMaxWidth(Double.MAX_VALUE);
        return card;
    }

    private HBox buildFilterBar() {
        searchField.setPromptText("Rechercher par nom ou description...");
        searchField.setPrefWidth(250);
        searchField.setOnAction(e -> {
            currentPage = 0;
            loadProjects();
        });
        HBox.setHgrow(searchField, Priority.ALWAYS);

        List<String> statusOptions = new ArrayList<>();
        statusOptions.add(null);
        statusOptions.addAll(ProjectLabels.PROJECT_STATUSES);
        statusFilterBox.getItems().setAll(statusOptions);
        statusFilterBox.setValue(null);
        statusFilterBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(String s) {
                return ProjectLabels.statusLabel(s);
            }

            @Override
            public String fromString(String s) {
                return s;
            }
        });
        statusFilterBox.valueProperty().addListener((obs, o, n) -> {
            currentPage = 0;
            loadProjects();
        });

        List<String> roleOptions = new ArrayList<>();
        roleOptions.add(null);
        roleOptions.addAll(ProjectLabels.PROJECT_ROLES);
        roleFilterBox.getItems().setAll(roleOptions);
        roleFilterBox.setValue(null);
        roleFilterBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(String r) {
                return ProjectLabels.roleLabel(r);
            }

            @Override
            public String fromString(String s) {
                return s;
            }
        });
        roleFilterBox.valueProperty().addListener((obs, o, n) -> {
            currentPage = 0;
            loadProjects();
        });

        stackFilterBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(TechStackItem item) {
                return item == null ? "Toutes les stacks" : item.name();
            }

            @Override
            public TechStackItem fromString(String s) {
                return null;
            }
        });
        stackFilterBox.valueProperty().addListener((obs, o, n) -> {
            currentPage = 0;
            loadProjects();
        });

        Button searchBtn = new Button("Filtrer");
        searchBtn.getStyleClass().addAll("primary", "proj-btn-sm");
        searchBtn.setOnAction(e -> {
            currentPage = 0;
            loadProjects();
        });

        Button resetBtn = new Button("Réinitialiser");
        resetBtn.getStyleClass().addAll("secondary", "proj-btn-sm");
        resetBtn.setOnAction(e -> resetFilters());

        HBox bar = new HBox(10, searchField, statusFilterBox, roleFilterBox, stackFilterBox, searchBtn, resetBtn);
        bar.setAlignment(Pos.CENTER_LEFT);
        bar.getStyleClass().add("proj-filter-bar");
        return bar;
    }

    private HBox buildMasterDetail() {
        /* Colonne gauche : liste + pagination */
        prevPageBtn.getStyleClass().addAll("secondary", "proj-btn-sm");
        prevPageBtn.setOnAction(e -> {
            if (currentPage > 0) {
                currentPage--;
                loadProjects();
            }
        });
        nextPageBtn.getStyleClass().addAll("secondary", "proj-btn-sm");
        nextPageBtn.setOnAction(e -> {
            currentPage++;
            loadProjects();
        });
        pageInfoLabel.getStyleClass().add("muted");

        Region leftSpacer = new Region();
        HBox.setHgrow(leftSpacer, Priority.ALWAYS);
        Region rightSpacer = new Region();
        HBox.setHgrow(rightSpacer, Priority.ALWAYS);
        HBox pagination = new HBox(8, prevPageBtn, leftSpacer, pageInfoLabel, rightSpacer, nextPageBtn);
        pagination.setAlignment(Pos.CENTER);

        VBox leftColumn = new VBox(12, projectListContainer, pagination);
        leftColumn.setPrefWidth(340);
        leftColumn.setMinWidth(300);

        /* Colonne droite : carte de détail */
        buildDetailCard();
        HBox.setHgrow(detailCard, Priority.ALWAYS);

        HBox split = new HBox(20, leftColumn, detailCard);
        split.setAlignment(Pos.TOP_LEFT);
        return split;
    }

    private void buildDetailCard() {
        emptyDetailLabel.getStyleClass().add("empty-label");
        emptyDetailLabel.setWrapText(true);

        detailTitle.getStyleClass().add("card-title");
        detailTitle.setWrapText(true);

        detailStatusBadge.getStyleClass().add("badge");
        detailRoleBadge.getStyleClass().add("badge");
        detailOverdueBadge.getStyleClass().addAll("badge", "proj-overdue");
        hide(detailOverdueBadge);

        HBox badgesRow = new HBox(8, detailStatusBadge, detailRoleBadge, detailOverdueBadge);
        badgesRow.setAlignment(Pos.CENTER_LEFT);

        VBox titleBlock = new VBox(4, detailTitle, badgesRow);

        quickStatusBox.getItems().setAll(ProjectLabels.PROJECT_STATUSES);
        quickStatusBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(String s) {
                return ProjectLabels.statusLabel(s);
            }

            @Override
            public String fromString(String s) {
                return s;
            }
        });
        quickStatusBox.valueProperty().addListener((obs, oldVal, newVal) -> {
            if (!updatingStatusBoxProgrammatically && newVal != null && selectedProject != null
                    && !newVal.equals(selectedProject.status())) {
                handleQuickStatusChange(newVal);
            }
        });

        editProjectBtn.getStyleClass().addAll("secondary", "proj-btn-sm");
        editProjectBtn.setOnAction(e -> openEditDialog());

        deleteProjectBtn.getStyleClass().addAll("danger", "proj-btn-sm");
        deleteProjectBtn.setOnAction(e -> confirmDeleteProject());

        adminActionsRow.getChildren().setAll(quickStatusBox, editProjectBtn, deleteProjectBtn);
        adminActionsRow.setAlignment(Pos.CENTER_RIGHT);

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox detailHeader = new HBox(12, Assets.emblem("emblem-projects.png", 44), titleBlock, spacer, adminActionsRow);
        detailHeader.setAlignment(Pos.CENTER_LEFT);

        TabPane tabs = new TabPane(
                tab("Aperçu", buildOverviewTab()),
                tab("Équipe & rôles", teamMembersPane),
                tab("Invitations", invitationsPane),
                tab("Stacks technologiques", techStacksPane));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        detailContent.getChildren().setAll(detailHeader, tabs);
        hide(detailContent);

        detailCard.getChildren().setAll(emptyDetailLabel, detailContent);
        detailCard.getStyleClass().add("card");
        detailCard.setMinHeight(460);
    }

    private VBox buildOverviewTab() {
        Label descHeading = new Label("Description");
        descHeading.getStyleClass().add("field-label");
        overviewDescription.getStyleClass().add("proj-description");
        overviewDescription.setWrapText(true);

        GridPane metaGrid = new GridPane();
        metaGrid.setHgap(28);
        metaGrid.setVgap(10);
        metaGrid.getStyleClass().add("proj-meta-grid");

        metaGrid.add(mutedBold("Date de début"), 0, 0);
        metaGrid.add(overviewStart, 1, 0);
        metaGrid.add(mutedBold("Date limite (deadline)"), 2, 0);
        metaGrid.add(overviewDeadline, 3, 0);
        metaGrid.add(mutedBold("Membres"), 0, 1);
        metaGrid.add(overviewMembers, 1, 1);
        metaGrid.add(mutedBold("Créé le"), 2, 1);
        metaGrid.add(overviewCreated, 3, 1);

        Label stacksHeading = new Label("Stacks technologiques");
        stacksHeading.getStyleClass().add("field-label");

        VBox box = new VBox(12, descHeading, overviewDescription, metaGrid, stacksHeading, overviewStacks);
        box.setPadding(new Insets(12, 0, 4, 0));
        return box;
    }

    /* ---------- Chargement & rafraîchissement ---------- */

    public void refresh() {
        clearGlobalStatus();
        loadCatalog();
        loadStats();
        loadProjects();
    }

    private void reloadCurrentState() {
        loadStats();
        loadProjects();
    }

    private void loadCatalog() {
        FxAsync.run(() -> api.listTechStackCatalog(null, null),
                catalog -> {
                    this.techStackCatalog = catalog;
                    techStacksPane.setCatalog(catalog);

                    TechStackItem previous = stackFilterBox.getValue();
                    List<TechStackItem> options = new ArrayList<>();
                    options.add(null);
                    options.addAll(catalog);
                    stackFilterBox.getItems().setAll(options);
                    if (previous != null) {
                        catalog.stream()
                                .filter(s -> s.id().equals(previous.id()))
                                .findFirst()
                                .ifPresent(stackFilterBox::setValue);
                    }
                },
                ignored -> { /* si le service est injoignable, l'erreur principale s'affiche déjà via loadProjects */ });
    }

    private void loadStats() {
        FxAsync.run(api::getMyStats,
                stats -> {
                    if (stats == null) {
                        return;
                    }
                    kpiTotal.setText(String.valueOf(stats.totalProjects()));
                    kpiInProgress.setText(String.valueOf(stats.inProgressCount()));
                    kpiCompleted.setText(String.valueOf(stats.completedCount()));
                    kpiOverdue.setText(String.valueOf(stats.overdueCount()));
                },
                ignored -> {
                    kpiTotal.setText("—");
                    kpiInProgress.setText("—");
                    kpiCompleted.setText("—");
                    kpiOverdue.setText("—");
                });
    }

    private void loadProjects() {
        loadingLabel.setText("Chargement...");
        String status = statusFilterBox.getValue();
        String search = searchField.getText();
        TechStackItem stackFilter = stackFilterBox.getValue();
        Long stackId = stackFilter == null ? null : stackFilter.id();
        String role = roleFilterBox.getValue();
        int requestedPage = currentPage;

        FxAsync.run(() -> api.listProjects(status, search, stackId, role, requestedPage, PAGE_SIZE, "createdAt", "desc"),
                page -> {
                    loadingLabel.setText("");
                    clearGlobalStatus();
                    renderProjectsPage(page);
                },
                error -> {
                    loadingLabel.setText("");
                    showGlobalError(error.getMessage());
                    projectListContainer.getChildren().clear();
                    showProjectDetail(null);
                });
    }

    private void renderProjectsPage(ProjectPage page) {
        displayedProjects = (page == null || page.items() == null) ? List.of() : page.items();
        int totalPages = page == null ? 0 : Math.max(page.totalPages(), 1);
        int pageNum = page == null ? 0 : page.pageNumber();
        currentPage = pageNum;

        pageInfoLabel.setText("Page " + (pageNum + 1) + " / " + totalPages);
        prevPageBtn.setDisable(page == null || !page.hasPrevious());
        nextPageBtn.setDisable(page == null || !page.hasNext());

        if (displayedProjects.isEmpty()) {
            projectListContainer.getChildren().setAll(emptyListLabel("Aucun projet trouvé."));
            showProjectDetail(null);
            return;
        }

        Long previousId = selectedProject == null ? null : selectedProject.id();
        ProjectItem toSelect = displayedProjects.stream()
                .filter(p -> previousId != null && p.id().equals(previousId))
                .findFirst()
                .orElse(displayedProjects.get(0));

        renderProjectList(toSelect.id());
        showProjectDetail(toSelect);
    }

    private void renderProjectList(Long selectedId) {
        projectListContainer.getChildren().clear();
        for (ProjectItem project : displayedProjects) {
            Label name = new Label(project.name());
            name.getStyleClass().add("proj-item-name");
            name.setWrapText(true);

            Label roleBadge = new Label(project.isAdmin() ? "Admin" : "Membre");
            roleBadge.getStyleClass().addAll("badge", project.isAdmin() ? "ok" : "off");

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);
            HBox top = new HBox(8, name, spacer, roleBadge);
            top.setAlignment(Pos.CENTER_LEFT);

            Label statusBadge = new Label(ProjectLabels.statusLabel(project.status()));
            statusBadge.getStyleClass().addAll("badge", ProjectLabels.statusBadgeClass(project.status()));

            HBox metaRow = new HBox(6, statusBadge);
            metaRow.setAlignment(Pos.CENTER_LEFT);
            if (project.overdue()) {
                Label overdue = new Label("En retard");
                overdue.getStyleClass().addAll("badge", "proj-overdue");
                metaRow.getChildren().add(overdue);
            }

            Label membersMeta = new Label(project.memberCount() + " membre(s)"
                    + (project.deadline() != null ? "  ·  Échéance : " + ProjectLabels.formatDate(project.deadline()) : ""));
            membersMeta.getStyleClass().add("row-meta");

            VBox card = new VBox(6, top, metaRow, membersMeta);

            List<TechStackItem> stacks = project.techStacks() == null ? List.of() : project.techStacks();
            if (!stacks.isEmpty()) {
                FlowPane miniStacks = new FlowPane(5, 5);
                int limit = Math.min(stacks.size(), 4);
                for (int i = 0; i < limit; i++) {
                    Label chip = new Label(stacks.get(i).name());
                    chip.getStyleClass().add("proj-stack-mini");
                    miniStacks.getChildren().add(chip);
                }
                if (stacks.size() > limit) {
                    Label more = new Label("+" + (stacks.size() - limit));
                    more.getStyleClass().add("proj-stack-mini");
                    miniStacks.getChildren().add(more);
                }
                card.getChildren().add(miniStacks);
            }

            card.getStyleClass().add("proj-list-item");
            if (project.id().equals(selectedId)) {
                card.getStyleClass().add("selected");
            }
            card.setOnMouseClicked(e -> {
                renderProjectList(project.id());
                showProjectDetail(project);
            });
            projectListContainer.getChildren().add(card);
        }
    }

    private void showProjectDetail(ProjectItem project) {
        this.selectedProject = project;

        if (project == null) {
            show(emptyDetailLabel);
            hide(detailContent);
            teamMembersPane.loadProject(null);
            invitationsPane.loadProject(null);
            techStacksPane.loadProject(null);
            return;
        }

        hide(emptyDetailLabel);
        show(detailContent);

        detailTitle.setText(project.name());

        detailStatusBadge.setText(ProjectLabels.statusLabel(project.status()));
        detailStatusBadge.getStyleClass().setAll("badge", ProjectLabels.statusBadgeClass(project.status()));

        detailRoleBadge.setText(ProjectLabels.roleLabel(project.currentUserRole()));
        detailRoleBadge.getStyleClass().setAll("badge", project.isAdmin() ? "ok" : "off");

        if (project.overdue()) {
            show(detailOverdueBadge);
        } else {
            hide(detailOverdueBadge);
        }

        if (project.isAdmin()) {
            show(adminActionsRow);
            updatingStatusBoxProgrammatically = true;
            quickStatusBox.setValue(project.status());
            updatingStatusBoxProgrammatically = false;
        } else {
            hide(adminActionsRow);
        }

        /* Onglet Aperçu */
        String desc = project.description();
        overviewDescription.setText(desc == null || desc.isBlank() ? "Aucune description renseignée." : desc);
        overviewStart.setText(ProjectLabels.formatDate(project.startDate()));
        overviewDeadline.setText(ProjectLabels.formatDate(project.deadline()));
        overviewMembers.setText(project.memberCount() + " membre(s)");
        overviewCreated.setText(ProjectLabels.formatDate(project.createdAt()));

        overviewStacks.getChildren().clear();
        List<TechStackItem> stacks = project.techStacks() == null ? List.of() : project.techStacks();
        if (stacks.isEmpty()) {
            overviewStacks.getChildren().add(emptyListLabel("Aucune stack technologique associée."));
        } else {
            for (TechStackItem stack : stacks) {
                Label chip = new Label(stack.name());
                chip.getStyleClass().add("proj-stack-mini");
                overviewStacks.getChildren().add(chip);
            }
        }

        /* Autres onglets */
        teamMembersPane.loadProject(project);
        invitationsPane.loadProject(project);
        techStacksPane.loadProject(project);
    }

    /* ---------- Actions utilisateur ---------- */

    private void openCreateDialog() {
        ProjectFormDialog dialog = new ProjectFormDialog(null, techStackCatalog);
        dialog.showAndWait().ifPresent(form -> {
            loadingLabel.setText("Création...");
            CreateProjectPayload payload = new CreateProjectPayload(
                    form.name(), form.description(), form.status(), form.startDate(), form.deadline(), form.techStackIds());
            FxAsync.run(() -> api.createProject(payload),
                    created -> {
                        loadingLabel.setText("");
                        selectedProject = created;
                        currentPage = 0;
                        showGlobalSuccess("Projet « " + created.name() + " » créé avec succès.");
                        reloadCurrentState();
                    },
                    error -> {
                        loadingLabel.setText("");
                        showGlobalError(error.getMessage());
                    });
        });
    }

    private void openEditDialog() {
        if (selectedProject == null || !selectedProject.isAdmin()) {
            return;
        }
        Long projectId = selectedProject.id();
        ProjectFormDialog dialog = new ProjectFormDialog(selectedProject, techStackCatalog);
        dialog.showAndWait().ifPresent(form -> {
            loadingLabel.setText("Enregistrement...");
            UpdateProjectPayload payload = new UpdateProjectPayload(
                    form.name(), form.description(), form.status(), form.startDate(), form.deadline());
            FxAsync.run(() -> api.updateProject(projectId, payload),
                    updated -> {
                        loadingLabel.setText("");
                        selectedProject = updated;
                        showGlobalSuccess("Projet « " + updated.name() + " » mis à jour.");
                        reloadCurrentState();
                    },
                    error -> {
                        loadingLabel.setText("");
                        showGlobalError(error.getMessage());
                    });
        });
    }

    private void handleQuickStatusChange(String newStatus) {
        if (selectedProject == null || !selectedProject.isAdmin()) {
            return;
        }
        Long projectId = selectedProject.id();
        FxAsync.run(() -> api.updateProjectStatus(projectId, newStatus),
                updated -> {
                    selectedProject = updated;
                    showGlobalSuccess("Statut passé à « " + ProjectLabels.statusLabel(updated.status()) + " ».");
                    reloadCurrentState();
                },
                error -> {
                    showGlobalError(error.getMessage());
                    updatingStatusBoxProgrammatically = true;
                    quickStatusBox.setValue(selectedProject.status());
                    updatingStatusBoxProgrammatically = false;
                });
    }

    private void confirmDeleteProject() {
        if (selectedProject == null || !selectedProject.isAdmin()) {
            return;
        }
        ProjectItem target = selectedProject;
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Supprimer définitivement le projet « " + target.name() + " » ?\n"
                        + "Les membres, invitations et stacks associées seront supprimés.",
                ButtonType.OK, ButtonType.CANCEL);
        confirm.setHeaderText(null);
        confirm.showAndWait()
                .filter(btn -> btn == ButtonType.OK)
                .ifPresent(btn -> {
                    loadingLabel.setText("Suppression...");
                    FxAsync.run(() -> {
                                api.deleteProject(target.id());
                                return null;
                            },
                            ignored -> {
                                loadingLabel.setText("");
                                selectedProject = null;
                                showGlobalSuccess("Projet « " + target.name() + " » supprimé.");
                                reloadCurrentState();
                            },
                            error -> {
                                loadingLabel.setText("");
                                showGlobalError(error.getMessage());
                            });
                });
    }

    private void openMyInvitationsDialog() {
        MyInvitationsDialog dialog = new MyInvitationsDialog(api);
        dialog.showAndWait().ifPresent(joined -> {
            if (Boolean.TRUE.equals(joined)) {
                showGlobalSuccess("Tu as rejoint un nouveau projet !");
                reloadCurrentState();
            }
        });
    }

    private void resetFilters() {
        searchField.clear();
        statusFilterBox.setValue(null);
        roleFilterBox.setValue(null);
        stackFilterBox.setValue(null);
        currentPage = 0;
        loadProjects();
    }

    /* ---------- Utilitaires UI ---------- */

    private void clearGlobalStatus() {
        globalStatusLabel.setText("");
        globalStatusLabel.getStyleClass().remove("error");
        hide(globalStatusLabel);
    }

    private void showGlobalSuccess(String message) {
        globalStatusLabel.getStyleClass().remove("error");
        globalStatusLabel.setText(message);
        show(globalStatusLabel);
    }

    private void showGlobalError(String message) {
        if (!globalStatusLabel.getStyleClass().contains("error")) {
            globalStatusLabel.getStyleClass().add("error");
        }
        globalStatusLabel.setText("Erreur : " + message);
        show(globalStatusLabel);
    }

    private static Label mutedBold(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("muted");
        l.setStyle("-fx-font-weight: bold;");
        return l;
    }

    private static Label emptyListLabel(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("empty-label");
        l.setWrapText(true);
        return l;
    }

    private static Tab tab(String title, Node content) {
        Tab tab = new Tab(title, content);
        tab.setClosable(false);
        return tab;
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
