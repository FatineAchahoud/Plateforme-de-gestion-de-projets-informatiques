package com.team.desktop.github;

import static com.team.desktop.github.GithubAccountCard.show;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.function.Consumer;

import com.team.desktop.github.GithubModels.Branch;
import com.team.desktop.github.GithubModels.Commit;
import com.team.desktop.github.GithubModels.Issue;
import com.team.desktop.github.GithubModels.NewIssue;
import com.team.desktop.github.GithubModels.RepositoryLink;
import com.team.desktop.ui.Assets;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/*
 * Carte "Activité du dépôt" : issues, commits et branches du dépôt lié au projet choisi.
 * Elle se cache toute seule tant qu'aucun dépôt n'est lié (voir showRepository).
 */
public class ProjectActivityCard extends VBox {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH);
    private static final String DEFAULT_BRANCH = "Branche par défaut";

    private final IntegrationApi api;
    private final Consumer<String> openUrl;

    private final Label repoLabel = new Label();
    private final Label messageLabel = new Label();

    private final VBox issuesList = new VBox(8);
    private final VBox commitsList = new VBox(8);
    private final VBox branchesList = new VBox(8);

    private final ComboBox<String> stateBox = new ComboBox<>();
    private final ComboBox<String> branchBox = new ComboBox<>();
    private final Button newIssueButton = new Button("Nouvelle issue");
    private final VBox issueForm = new VBox(10);
    private final TextField issueTitle = new TextField();
    private final TextArea issueBody = new TextArea();
    private final Button createButton = new Button("Créer l'issue");

    private Long projectId;
    private int generation;              /* change à chaque projet : les réponses en retard sont ignorées */
    private boolean updatingBranches;    /* évite de recharger les commits quand on remplit la liste */

    public ProjectActivityCard(IntegrationApi api, Consumer<String> openUrl) {
        this.api = api;
        this.openUrl = openUrl;

        /* En-tête : médaillon, titre, nom du dépôt, bouton Actualiser */
        Label title = new Label("Activité du dépôt");
        title.getStyleClass().add("card-title");
        repoLabel.getStyleClass().add("muted");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button refreshButton = new Button("Actualiser");
        refreshButton.getStyleClass().add("secondary");
        refreshButton.setOnAction(event -> reload());
        HBox header = new HBox(14, Assets.emblem("emblem-github.png", 44), new VBox(2, title, repoLabel),
                spacer, refreshButton);
        header.setAlignment(Pos.CENTER_LEFT);

        messageLabel.getStyleClass().add("status");
        messageLabel.setWrapText(true);
        show(messageLabel, false);

        TabPane tabs = new TabPane(
                new Tab("Issues", issuesTab()),
                new Tab("Commits", commitsTab()),
                new Tab("Branches", scroll(branchesList)));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);

        getChildren().addAll(header, messageLabel, tabs);
        getStyleClass().add("card");
        show(this, false);
    }

    /* Appelée par la carte "Dépôt du projet" : un dépôt vient d'être lié (link) ou délié (null) */
    public void showRepository(RepositoryLink link) {
        generation++;
        if (link == null) {
            projectId = null;
            show(this, false);
            return;
        }
        projectId = link.projectId();
        repoLabel.setText(link.fullName());
        show(this, true);
        issueForm.setVisible(false);
        issueForm.setManaged(false);
        reload();
    }

    private void reload() {
        if (projectId == null) {
            return;
        }
        generation++;
        setMessage(null);
        loadBranches();
        loadCommits();
        loadIssues();
    }

    /* ---------- Onglet Issues ---------- */

    private Node issuesTab() {
        stateBox.getItems().setAll("Ouvertes", "Fermées", "Toutes");
        stateBox.getSelectionModel().select(0);
        stateBox.setOnAction(event -> loadIssues());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        newIssueButton.getStyleClass().add("primary");
        newIssueButton.setOnAction(event -> toggleIssueForm());
        HBox toolbar = new HBox(10, new Label("Afficher"), stateBox, spacer, newIssueButton);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        issueTitle.setPromptText("Titre de l'issue");
        issueBody.setPromptText("Description (facultative)");
        issueBody.setPrefRowCount(4);
        issueBody.setWrapText(true);
        createButton.getStyleClass().add("primary");
        createButton.setOnAction(event -> createIssue());
        Button cancelButton = new Button("Annuler");
        cancelButton.getStyleClass().add("secondary");
        cancelButton.setOnAction(event -> toggleIssueForm());
        issueForm.getChildren().addAll(issueTitle, issueBody, new HBox(10, createButton, cancelButton));
        issueForm.getStyleClass().add("issue-form");
        issueForm.setVisible(false);
        issueForm.setManaged(false);

        VBox box = new VBox(12, toolbar, issueForm, scroll(issuesList));
        box.setPadding(new Insets(14, 0, 0, 0));
        return box;
    }

    private void toggleIssueForm() {
        boolean open = !issueForm.isVisible();
        issueForm.setVisible(open);
        issueForm.setManaged(open);
        if (open) {
            issueTitle.requestFocus();
        }
    }

    private void loadIssues() {
        Long id = projectId;
        if (id == null) {
            return;
        }
        int gen = generation;
        String state = switch (stateBox.getSelectionModel().getSelectedIndex()) {
            case 1 -> "closed";
            case 2 -> "all";
            default -> "open";
        };
        setLoading(issuesList);
        FxAsync.run(() -> api.get(base(id) + "/issues?state=" + state, Issue[].class),
                issues -> {
                    if (gen != generation) {
                        return;
                    }
                    issuesList.getChildren().clear();
                    if (issues == null || issues.length == 0) {
                        issuesList.getChildren().add(empty("Aucune issue ici."));
                    }
                    for (Issue issue : issues == null ? new Issue[0] : issues) {
                        issuesList.getChildren().add(issueRow(issue));
                    }
                },
                error -> fail(issuesList, gen, error));
    }

    private HBox issueRow(Issue issue) {
        boolean open = "open".equals(issue.state());
        String labels = issue.labels() == null || issue.labels().isEmpty()
                ? "" : "  ·  " + String.join(", ", issue.labels());
        String meta = "ouverte par " + nullToDash(issue.authorLogin()) + "  ·  " + date(issue.createdAt())
                + "  ·  " + issue.comments() + (issue.comments() > 1 ? " commentaires" : " commentaire") + labels;
        return row("#" + issue.number(), open ? "chip-open" : "chip-closed",
                issue.title(), issue.htmlUrl(), meta, open ? "ouverte" : "fermée");
    }

    private void createIssue() {
        Long id = projectId;
        String title = issueTitle.getText() == null ? "" : issueTitle.getText().trim();
        if (id == null) {
            return;
        }
        if (title.isEmpty()) {
            setMessage("Le titre de l'issue est obligatoire.");
            return;
        }
        int gen = generation;
        createButton.setDisable(true);
        setMessage(null);
        NewIssue body = new NewIssue(title, issueBody.getText());
        FxAsync.run(() -> api.post(base(id) + "/issues", body, Issue.class),
                created -> {
                    createButton.setDisable(false);
                    if (gen != generation) {
                        return;
                    }
                    issueTitle.clear();
                    issueBody.clear();
                    toggleIssueForm();
                    stateBox.getSelectionModel().select(0);   /* la nouvelle issue est "ouverte" */
                    loadIssues();
                },
                error -> {
                    createButton.setDisable(false);
                    setMessage("Erreur : " + error.getMessage());
                });
    }

    /* ---------- Onglet Commits ---------- */

    private Node commitsTab() {
        branchBox.setPrefWidth(300);
        branchBox.setOnAction(event -> {
            if (!updatingBranches) {
                loadCommits();
            }
        });
        HBox toolbar = new HBox(10, new Label("Branche"), branchBox);
        toolbar.setAlignment(Pos.CENTER_LEFT);

        VBox box = new VBox(12, toolbar, scroll(commitsList));
        box.setPadding(new Insets(14, 0, 0, 0));
        return box;
    }

    private void loadCommits() {
        Long id = projectId;
        if (id == null) {
            return;
        }
        int gen = generation;
        String selected = branchBox.getValue();
        String query = selected == null || DEFAULT_BRANCH.equals(selected)
                ? "" : "?branch=" + URLEncoder.encode(selected, StandardCharsets.UTF_8);
        setLoading(commitsList);
        FxAsync.run(() -> api.get(base(id) + "/commits" + query, Commit[].class),
                commits -> {
                    if (gen != generation) {
                        return;
                    }
                    commitsList.getChildren().clear();
                    if (commits == null || commits.length == 0) {
                        commitsList.getChildren().add(empty("Aucun commit sur cette branche."));
                    }
                    for (Commit commit : commits == null ? new Commit[0] : commits) {
                        String author = commit.authorLogin() != null ? commit.authorLogin() : nullToDash(commit.authorName());
                        commitsList.getChildren().add(row(shortSha(commit.sha()), null,
                                commit.message(), commit.htmlUrl(), author + "  ·  " + date(commit.date()), null));
                    }
                },
                error -> fail(commitsList, gen, error));
    }

    /* ---------- Onglet Branches ---------- */

    private void loadBranches() {
        Long id = projectId;
        if (id == null) {
            return;
        }
        int gen = generation;
        setLoading(branchesList);
        FxAsync.run(() -> api.get(base(id) + "/branches", Branch[].class),
                branches -> {
                    if (gen != generation) {
                        return;
                    }
                    List<Branch> list = branches == null ? List.of() : List.of(branches);
                    branchesList.getChildren().clear();
                    if (list.isEmpty()) {
                        branchesList.getChildren().add(empty("Aucune branche."));
                    }
                    for (Branch branch : list) {
                        branchesList.getChildren().add(row("⎇", null, branch.name(), null,
                                "dernier commit " + shortSha(branch.lastCommitSha()),
                                branch.isProtected() ? "protégée" : null));
                    }

                    /* La liste déroulante des commits reprend les mêmes branches */
                    String previous = branchBox.getValue();
                    updatingBranches = true;
                    branchBox.getItems().setAll(DEFAULT_BRANCH);
                    list.forEach(branch -> branchBox.getItems().add(branch.name()));
                    branchBox.setValue(previous != null && branchBox.getItems().contains(previous)
                            ? previous : DEFAULT_BRANCH);
                    updatingBranches = false;
                },
                error -> fail(branchesList, gen, error));
    }

    /* ---------- Outils communs ---------- */

    private String base(Long id) {
        return "/api/integration/projects/" + id + "/github";
    }

    /* Une ligne : pastille à gauche, titre cliquable + détail, badge à droite */
    private HBox row(String chip, String chipStyle, String title, String url, String meta, String badge) {
        Label chipLabel = new Label(chip);
        chipLabel.getStyleClass().add("chip");
        if (chipStyle != null) {
            chipLabel.getStyleClass().add(chipStyle);
        }

        Node titleNode;
        if (url != null) {
            Hyperlink link = new Hyperlink(title == null ? "(sans titre)" : title);
            link.getStyleClass().add("row-title");
            link.setWrapText(true);
            link.setOnAction(event -> openUrl.accept(url));
            titleNode = link;
        } else {
            Label label = new Label(title);
            label.getStyleClass().add("row-title");
            titleNode = label;
        }
        Label metaLabel = new Label(meta);
        metaLabel.getStyleClass().add("row-meta");

        VBox text = new VBox(2, titleNode, metaLabel);
        HBox.setHgrow(text, Priority.ALWAYS);

        HBox row = new HBox(12, chipLabel, text);
        if (badge != null) {
            Label badgeLabel = new Label(badge);
            badgeLabel.getStyleClass().addAll("badge", "off");
            row.getChildren().add(badgeLabel);
        }
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("activity-row");
        return row;
    }

    private ScrollPane scroll(VBox list) {
        ScrollPane pane = new ScrollPane(list);
        pane.setFitToWidth(true);
        pane.setPrefHeight(340);
        pane.setMinHeight(200);
        pane.getStyleClass().add("list-scroll");
        return pane;
    }

    private void setLoading(VBox list) {
        list.getChildren().setAll(empty("Chargement..."));
    }

    private Label empty(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("empty-label");
        return label;
    }

    private void fail(VBox list, int gen, ApiException error) {
        if (gen != generation) {
            return;
        }
        list.getChildren().setAll(empty("—"));
        setMessage("Erreur : " + error.getMessage());
    }

    private void setMessage(String message) {
        if (message == null) {
            show(messageLabel, false);
            return;
        }
        if (!messageLabel.getStyleClass().contains("error")) {
            messageLabel.getStyleClass().add("error");
        }
        messageLabel.setText(message);
        show(messageLabel, true);
    }

    private static String shortSha(String sha) {
        return sha == null ? "—" : sha.substring(0, Math.min(7, sha.length()));
    }

    private static String nullToDash(String text) {
        return text == null || text.isBlank() ? "—" : text;
    }

    private static String date(String iso) {
        if (iso == null) {
            return "—";
        }
        try {
            return OffsetDateTime.parse(iso).format(DAY);
        } catch (RuntimeException e) {
            return iso;
        }
    }
}