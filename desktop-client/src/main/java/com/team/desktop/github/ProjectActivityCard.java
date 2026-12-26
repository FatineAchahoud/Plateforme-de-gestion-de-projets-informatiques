package com.team.desktop.github;

import static com.team.desktop.github.GithubAccountCard.show;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.function.Consumer;

import com.team.desktop.github.GithubModels.Branch;
import com.team.desktop.github.GithubModels.Commit;
import com.team.desktop.github.GithubModels.Issue;
import com.team.desktop.github.GithubModels.LinkIssueRequest;
import com.team.desktop.github.GithubModels.NewIssue;
import com.team.desktop.github.GithubModels.RepositoryLink;
import com.team.desktop.github.GithubModels.Task;
import com.team.desktop.github.GithubModels.TaskCommits;
import com.team.desktop.github.GithubModels.TaskIssueLink;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.ToggleButton;
import javafx.scene.control.ToggleGroup;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/*
 * Bloc 2 : ce qui se passe dans le dépôt du projet choisi.
 * Onglet Issues : chaque ligne montre l'issue ET sa tâche ; on lie ou délie directement sur la ligne.
 * Onglets Commits et Branches : lecture seule.
 * Le bloc se cache tout seul quand le projet n'a pas de dépôt (voir showRepository).
 */
public class ProjectActivityCard extends VBox {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH);
    private static final String DEFAULT_BRANCH = "Branche par défaut";

    private static final int MAX_TASK_COMMITS = 3;   /* par tâche, pour garder des lignes courtes */

    private static final String ALL = "Toutes";
    private static final String OPEN = "Ouvertes";
    private static final String CLOSED = "Fermées";
    private static final String LINKED = "Liées à une tâche";

    private final IntegrationApi api;
    private final IntegrationApi taskApi;
    private final Consumer<String> openUrl;

    private final Label messageLabel = new Label();

    private final Button newIssueButton = new Button("Nouvelle issue");
    private final VBox issueForm = new VBox(12);
    private final TextField issueTitle = new TextField();
    private final TextArea issueBody = new TextArea();
    private final TaskPicker issueTask = new TaskPicker(true);
    private final Button createButton = new Button("Créer l'issue");

    private final VBox issuesList = list();
    private final VBox commitsList = list();
    private final VBox branchesList = list();
    private final ComboBox<String> branchBox = new ComboBox<>();

    private Long projectId;
    private int generation;              /* change à chaque projet : les réponses en retard sont ignorées */
    private int issuesRequest;           /* idem pour les changements rapides de filtre */
    private int commitsRequest;
    private boolean updatingBranches;    /* évite de recharger les commits quand on remplit la liste */

    private String filter = ALL;
    private List<Issue> issues;          /* null : pas encore reçues */
    private List<TaskIssueLink> links;   /* null : pas encore reçues */
    private List<Task> tasks;            /* null : task-service ne répond pas (ou pas encore) */
    private Map<Long, List<Commit>> commitsByIssue = Map.of();   /* les commits qui citent chaque issue liée */
    private Long linkingIssue;           /* l'issue dont la ligne montre le champ "Tâche n°" */

    public ProjectActivityCard(IntegrationApi api, IntegrationApi taskApi, Consumer<String> openUrl) {
        this.api = api;
        this.taskApi = taskApi;
        this.openUrl = openUrl;

        VBox issuesTab = issuesTab();
        VBox commitsTab = commitsTab();
        VBox branchesTab = new VBox(branchesList);
        HBox tabs = choices("gh-tab", "Issues", name -> {
            show(issuesTab, name.equals("Issues"));
            show(commitsTab, name.equals("Commits"));
            show(branchesTab, name.equals("Branches"));
            show(newIssueButton, name.equals("Issues"));
        }, "Issues", "Commits", "Branches");

        show(commitsTab, false);    /* on commence par les issues */
        show(branchesTab, false);

        Button refreshButton = small("Actualiser", "secondary", this::reload);
        newIssueButton.getStyleClass().addAll("primary", "gh-small");
        newIssueButton.setOnAction(event -> openIssueForm(!issueForm.isVisible()));
        HBox header = new HBox(10, tabs, spacer(), refreshButton, newIssueButton);
        header.setAlignment(Pos.CENTER_LEFT);
        header.getStyleClass().add("gh-tabs");

        messageLabel.getStyleClass().add("gh-message");
        messageLabel.setWrapText(true);
        messageLabel.setMaxWidth(Double.MAX_VALUE);
        show(messageLabel, false);

        getChildren().addAll(header, messageLabel, issuesTab, commitsTab, branchesTab);
        getStyleClass().addAll("card", "gh-card");
        show(this, false);
    }

    /* Appelée par le bloc 1 : voici le dépôt du projet choisi (link), ou il n'y en a pas (null) */
    public void showRepository(RepositoryLink link) {
        generation++;
        projectId = link == null ? null : link.projectId();
        tasks = null;
        issueTask.setChoices(null);
        show(this, link != null);
        branchBox.setValue(null);
        clearIssueForm();
        reload();
    }

    private void reload() {
        if (projectId == null) {
            return;
        }
        setMessage(null, false);
        loadIssues();
        loadTasks();
        loadLinks();
        loadBranches();
        loadCommits();
    }

    /* ---------- Onglet Issues ---------- */

    private VBox issuesTab() {
        HBox filters = choices("gh-filter", ALL, name -> {
            filter = name;
            linkingIssue = null;
            if (name.equals(LINKED)) {
                renderIssues();   /* les liaisons sont déjà en mémoire */
            } else {
                loadIssues();
            }
        }, ALL, OPEN, CLOSED, LINKED);

        issueTitle.setPromptText("Titre de l'issue");
        issueBody.setPromptText("Description (facultative)");
        issueBody.setPrefRowCount(3);
        issueBody.setWrapText(true);
        Label taskLabel = new Label("Tâche");
        taskLabel.getStyleClass().add("field-label");
        issueTask.setOnTaskChosen(task -> {
            if (issueTitle.getText().isBlank()) {
                issueTitle.setText(task.title());   /* l'issue porte par défaut le nom de la tâche */
            }
        });
        createButton.getStyleClass().addAll("primary", "gh-small");
        createButton.setOnAction(event -> createIssue());
        HBox bottom = new HBox(10, taskLabel, issueTask, spacer(),
                small("Annuler", "secondary", this::clearIssueForm), createButton);
        bottom.setAlignment(Pos.CENTER_LEFT);
        issueForm.getChildren().addAll(issueTitle, issueBody, bottom);
        issueForm.getStyleClass().add("gh-form");
        show(issueForm, false);

        return new VBox(14, issueForm, filters, issuesList);
    }

    private void openIssueForm(boolean open) {
        show(issueForm, open);
        if (open) {
            issueTitle.requestFocus();
        }
    }

    private void clearIssueForm() {
        issueTitle.clear();
        issueBody.clear();
        issueTask.clear();
        createButton.setDisable(false);
        openIssueForm(false);
    }

    private void loadIssues() {
        Long id = projectId;
        if (id == null) {
            return;
        }
        int gen = generation;
        int request = ++issuesRequest;
        String state = switch (filter) {
            case OPEN -> "open";
            case CLOSED -> "closed";
            default -> "all";
        };
        issues = null;
        linkingIssue = null;
        renderIssues();
        FxAsync.run(() -> api.get(github(id) + "/issues?state=" + state, Issue[].class),
                received -> {
                    if (gen == generation && request == issuesRequest) {
                        issues = received == null ? List.of() : List.of(received);
                        renderIssues();
                    }
                },
                error -> {
                    if (gen == generation && request == issuesRequest) {
                        fail(issuesList, error);
                    }
                });
    }

    /* Les titres des tâches. Sans task-service, la page marche quand même, avec les numéros */
    private void loadTasks() {
        Long id = projectId;
        int gen = generation;
        FxAsync.run(() -> taskApi.get("/api/tasks?projectId=" + id, Task[].class),
                received -> {
                    if (gen == generation) {
                        tasks = received == null ? List.of() : List.of(received);
                        issueTask.setChoices(freeTasks());
                        if (linkingIssue == null) {
                            renderIssues();
                        }
                    }
                },
                error -> {
                    if (gen == generation) {
                        tasks = null;
                        issueTask.setChoices(null);
                    }
                });
    }

    /* Les tâches qui n'ont pas encore d'issue : une tâche ne peut en avoir qu'une */
    private List<Task> freeTasks() {
        if (tasks == null) {
            return null;
        }
        return tasks.stream()
                .filter(task -> links == null || links.stream().noneMatch(link -> task.id().equals(link.taskId())))
                .toList();
    }

    private Task findTask(Long taskId) {
        return tasks == null ? null
                : tasks.stream().filter(task -> taskId.equals(task.id())).findFirst().orElse(null);
    }

    private String taskName(Long taskId) {
        Task task = findTask(taskId);
        return task == null ? "Tâche " + taskId : "Tâche « " + task.title() + " »";
    }

    private void loadLinks() {
        Long id = projectId;
        if (id == null) {
            return;
        }
        int gen = generation;
        links = null;
        commitsByIssue = Map.of();
        FxAsync.run(() -> api.get(project(id) + "/task-issues", TaskIssueLink[].class),
                received -> {
                    if (gen == generation) {
                        links = received == null ? List.of() : List.of(received);
                        issueTask.setChoices(freeTasks());
                        renderIssues();
                        if (!links.isEmpty()) {
                            loadTaskCommits(id, gen);
                        }
                    }
                },
                error -> {
                    if (gen == generation) {
                        setMessage("Tâches liées indisponibles : " + error.getMessage(), true);
                    }
                });
    }

    /* Les commits arrivent après la liste : la page reste utilisable en attendant */
    private void loadTaskCommits(Long id, int gen) {
        FxAsync.run(() -> api.get(project(id) + "/task-commits", TaskCommits[].class),
                received -> {
                    if (gen != generation) {
                        return;
                    }
                    Map<Long, List<Commit>> found = new HashMap<>();
                    for (TaskCommits task : received == null ? new TaskCommits[0] : received) {
                        found.put(task.issueNumber(), task.commits() == null ? List.of() : task.commits());
                    }
                    commitsByIssue = found;
                    if (linkingIssue == null) {   /* ne pas effacer un numéro en cours de saisie */
                        renderIssues();
                    }
                },
                error -> {
                    if (gen == generation) {
                        setMessage("Commits des tâches indisponibles : " + error.getMessage(), true);
                    }
                });
    }

    /* Redessine la liste à partir de ce qui est en mémoire : issues + liaisons */
    private void renderIssues() {
        if (filter.equals(LINKED)) {
            if (links == null) {
                fill(issuesList, List.of(), "Chargement...");
                return;
            }
            fill(issuesList, links.stream().map(TaskIssueLink::issueNumber).distinct()
                    .map(this::linkedIssueRow).toList(), "Aucune tâche n'est encore liée à une issue.");
            return;
        }
        if (issues == null) {
            fill(issuesList, List.of(), "Chargement...");
            return;
        }
        fill(issuesList, issues.stream().map(this::issueRow).toList(), switch (filter) {
            case OPEN -> "Aucune issue ouverte.";
            case CLOSED -> "Aucune issue fermée.";
            default -> "Ce dépôt n'a pas encore d'issue. Crée la première avec « Nouvelle issue ».";
        });
    }

    private Node issueRow(Issue issue) {
        String meta = "#" + issue.number() + "  ·  " + date(issue.createdAt())
                + "  ·  " + nullToDash(issue.authorLogin())
                + (issue.comments() == 0 ? "" : "  ·  " + issue.comments()
                        + (issue.comments() > 1 ? " commentaires" : " commentaire"))
                + (issue.labels() == null || issue.labels().isEmpty() ? "" : "  ·  " + String.join(", ", issue.labels()));
        boolean open = "open".equals(issue.state());
        return row(issue.title(), issue.htmlUrl(), meta, taskCommits(issue.number()),
                badge(open ? "ouverte" : "fermée", open), taskZone(issue.number()));
    }

    /* Filtre "Liées à une tâche" : l'issue peut être trop ancienne pour la liste reçue, le lien suffit alors */
    private Node linkedIssueRow(Long number) {
        Issue known = issues == null ? null
                : issues.stream().filter(issue -> number.equals(issue.number())).findFirst().orElse(null);
        if (known != null) {
            return issueRow(known);
        }
        TaskIssueLink link = links.stream().filter(l -> number.equals(l.issueNumber())).findFirst().orElseThrow();
        return row(link.issueTitle(), link.htmlUrl(), "#" + number, taskCommits(number), taskZone(number));
    }

    /* Sous l'issue d'une tâche : les commits qui la citent, du plus récent au plus ancien */
    private List<Node> taskCommits(Long issueNumber) {
        List<Commit> commits = commitsByIssue.getOrDefault(issueNumber, List.of());
        List<Node> lines = new ArrayList<>();
        for (Commit commit : commits.stream().limit(MAX_TASK_COMMITS).toList()) {
            Hyperlink message = new Hyperlink(commit.message());
            message.getStyleClass().add("gh-commit");
            message.setOnAction(event -> openUrl.accept(commit.htmlUrl()));
            Label meta = new Label(author(commit) + "  ·  " + date(commit.date()));
            meta.getStyleClass().add("row-meta");
            meta.setMinWidth(Region.USE_PREF_SIZE);
            HBox line = new HBox(8, sha(commit.sha()), message, meta);
            line.setAlignment(Pos.CENTER_LEFT);
            lines.add(line);
        }
        if (commits.size() > MAX_TASK_COMMITS) {
            int more = commits.size() - MAX_TASK_COMMITS;
            Label label = new Label("et " + more + (more > 1 ? " autres commits" : " autre commit"));
            label.getStyleClass().add("row-meta");
            lines.add(label);
        }
        return lines;
    }

    /* À droite d'une issue : ses tâches avec "Délier", ou de quoi en lier une */
    private Node taskZone(Long issueNumber) {
        if (links == null) {
            return new Region();
        }
        if (issueNumber.equals(linkingIssue)) {
            return linkEditor(issueNumber);
        }
        List<TaskIssueLink> mine = links.stream().filter(link -> issueNumber.equals(link.issueNumber())).toList();
        if (mine.isEmpty()) {
            return small("Lier à une tâche", "secondary", () -> {
                linkingIssue = issueNumber;
                renderIssues();
            });
        }
        VBox zone = new VBox(6);
        zone.setAlignment(Pos.CENTER_RIGHT);
        for (TaskIssueLink link : mine) {
            Task task = findTask(link.taskId());
            Label chip = new Label(task == null ? "Tâche " + link.taskId() : task.title());
            chip.getStyleClass().add("gh-task");
            chip.setMaxWidth(230);   /* un titre trop long finit par "..." ; il est entier dans l'infobulle */
            if (task != null) {
                chip.setTooltip(new Tooltip(task.title() + "\nTâche n° " + task.id() + "  ·  " + task.statusText()));
            }
            HBox line = new HBox(8, chip, small("Délier", "danger", () -> confirmUnlink(link)));
            line.setAlignment(Pos.CENTER_RIGHT);
            zone.getChildren().add(line);
        }
        return zone;
    }

    private Node linkEditor(Long issueNumber) {
        TaskPicker picker = new TaskPicker(false);
        picker.setChoices(freeTasks());
        Button confirm = small("Lier", "primary", () -> linkTask(issueNumber, picker));
        picker.setOnEnter(confirm::fire);
        HBox editor = new HBox(8, picker, confirm, small("Annuler", "secondary", () -> {
            linkingIssue = null;
            renderIssues();
        }));
        editor.setAlignment(Pos.CENTER_RIGHT);
        picker.sceneProperty().addListener((obs, old, scene) -> {
            if (scene != null) {
                picker.focusInput();
            }
        });
        return editor;
    }

    private void linkTask(Long issueNumber, TaskPicker picker) {
        Long id = projectId;
        Long taskId = picker.taskId();
        if (id == null) {
            return;
        }
        if (taskId == null) {
            setMessage(picker.emptyMessage(), true);
            return;
        }
        int gen = generation;
        FxAsync.run(() -> api.put(project(id) + "/tasks/" + taskId + "/issue",
                        new LinkIssueRequest(issueNumber), TaskIssueLink.class),
                linked -> {
                    if (gen == generation) {
                        linkingIssue = null;
                        setMessage(taskName(taskId) + " liée à l'issue #" + issueNumber + ".", false);
                        loadLinks();
                    }
                },
                error -> failAction(gen, error));
    }

    private void confirmUnlink(TaskIssueLink link) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                taskName(link.taskId()) + " : délier de l'issue #" + link.issueNumber() + " ?\n"
                        + "L'issue reste sur GitHub.",
                ButtonType.OK, ButtonType.CANCEL);
        confirm.setHeaderText(null);
        confirm.showAndWait()
                .filter(button -> button == ButtonType.OK)
                .ifPresent(button -> unlinkTask(link));
    }

    private void unlinkTask(TaskIssueLink link) {
        int gen = generation;
        FxAsync.run(() -> {
                    api.delete(project(link.projectId()) + "/tasks/" + link.taskId() + "/issue");
                    return null;
                },
                ignored -> {
                    if (gen == generation) {
                        setMessage(taskName(link.taskId()) + " déliée.", false);
                        loadLinks();
                    }
                },
                error -> failAction(gen, error));
    }

    /* Avec un numéro de tâche, le serveur crée l'issue ET la liaison en une seule fois */
    private void createIssue() {
        Long id = projectId;
        if (id == null) {
            return;
        }
        String title = issueTitle.getText() == null ? "" : issueTitle.getText().trim();
        if (title.isEmpty()) {
            setMessage("Le titre de l'issue est obligatoire.", true);
            return;
        }
        Long taskId = issueTask.taskId();
        if (issueTask.isInvalid()) {
            setMessage(issueTask.emptyMessage(), true);
            return;
        }
        int gen = generation;
        createButton.setDisable(true);
        NewIssue body = new NewIssue(title, issueBody.getText());
        FxAsync.run(() -> taskId == null
                        ? "Issue #" + api.post(github(id) + "/issues", body, Issue.class).number() + " créée."
                        : "Issue #" + api.post(project(id) + "/tasks/" + taskId + "/issue", body, TaskIssueLink.class)
                                .issueNumber() + " créée. " + taskName(taskId) + " y est liée.",
                message -> {
                    if (gen == generation) {
                        clearIssueForm();
                        setMessage(message, false);
                        loadLinks();
                        loadIssues();
                    }
                },
                error -> {
                    if (gen == generation) {
                        createButton.setDisable(false);
                        failAction(gen, error);
                    }
                });
    }

    /* ---------- Onglet Commits ---------- */

    private VBox commitsTab() {
        branchBox.setPrefWidth(300);
        branchBox.setOnAction(event -> {
            if (!updatingBranches) {
                loadCommits();
            }
        });
        Label label = new Label("Branche");
        label.getStyleClass().add("muted");
        HBox toolbar = new HBox(10, label, branchBox);
        toolbar.setAlignment(Pos.CENTER_LEFT);
        return new VBox(14, toolbar, commitsList);
    }

    private void loadCommits() {
        Long id = projectId;
        if (id == null) {
            return;
        }
        int gen = generation;
        int request = ++commitsRequest;
        String selected = branchBox.getValue();
        String query = selected == null || DEFAULT_BRANCH.equals(selected)
                ? "" : "?branch=" + URLEncoder.encode(selected, StandardCharsets.UTF_8);
        fill(commitsList, List.of(), "Chargement...");
        FxAsync.run(() -> api.get(github(id) + "/commits" + query, Commit[].class),
                commits -> {
                    if (gen == generation && request == commitsRequest) {
                        fill(commitsList, (commits == null ? List.<Commit>of() : List.of(commits)).stream()
                                .map(this::commitRow).toList(), "Aucun commit sur cette branche.");
                    }
                },
                error -> {
                    if (gen == generation && request == commitsRequest) {
                        fail(commitsList, error);
                    }
                });
    }

    private Node commitRow(Commit commit) {
        return row(commit.message(), commit.htmlUrl(), author(commit) + "  ·  " + date(commit.date()), List.of(),
                sha(commit.sha()));
    }

    private static String author(Commit commit) {
        return commit.authorLogin() != null ? commit.authorLogin() : nullToDash(commit.authorName());
    }

    /* ---------- Onglet Branches ---------- */

    private void loadBranches() {
        Long id = projectId;
        if (id == null) {
            return;
        }
        int gen = generation;
        fill(branchesList, List.of(), "Chargement...");
        FxAsync.run(() -> api.get(github(id) + "/branches", Branch[].class),
                received -> {
                    if (gen != generation) {
                        return;
                    }
                    List<Branch> branches = received == null ? List.of() : List.of(received);
                    fill(branchesList, branches.stream().map(this::branchRow).toList(), "Aucune branche.");

                    /* La liste déroulante des commits reprend les mêmes branches */
                    String previous = branchBox.getValue();
                    updatingBranches = true;
                    branchBox.getItems().setAll(DEFAULT_BRANCH);
                    branches.forEach(branch -> branchBox.getItems().add(branch.name()));
                    branchBox.setValue(previous != null && branchBox.getItems().contains(previous)
                            ? previous : DEFAULT_BRANCH);
                    updatingBranches = false;
                },
                error -> {
                    if (gen == generation) {
                        fail(branchesList, error);
                    }
                });
    }

    private Node branchRow(Branch branch) {
        return branch.isProtected()
                ? row(branch.name(), null, null, List.of(), badge("protégée", false), sha(branch.lastCommitSha()))
                : row(branch.name(), null, null, List.of(), sha(branch.lastCommitSha()));
    }

    /* ---------- Éléments d'interface communs ---------- */

    /* Une ligne : titre (cliquable s'il y a une adresse), détail et lignes en plus à gauche, le reste à droite */
    private HBox row(String title, String url, String meta, List<Node> details, Node... right) {
        String text = title == null || title.isBlank() ? "(sans titre)" : title;
        VBox left = new VBox(3);
        if (url != null) {
            Hyperlink link = new Hyperlink(text);
            link.getStyleClass().add("row-title");
            link.setWrapText(true);
            link.setOnAction(event -> openUrl.accept(url));
            left.getChildren().add(link);
        } else {
            Label label = new Label(text);
            label.getStyleClass().add("row-title");
            left.getChildren().add(label);
        }
        if (meta != null) {
            Label metaLabel = new Label(meta);
            metaLabel.getStyleClass().add("row-meta");
            left.getChildren().add(metaLabel);
        }
        if (!details.isEmpty()) {
            VBox box = new VBox(5);
            box.getChildren().addAll(details);
            box.getStyleClass().add("gh-commits");
            left.getChildren().add(box);
        }
        left.setAlignment(Pos.CENTER_LEFT);
        left.setMinWidth(0);
        HBox.setHgrow(left, Priority.ALWAYS);

        HBox row = new HBox(14, left);
        row.getChildren().addAll(right);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("gh-row");
        return row;
    }

    /* Remplit une liste, ou montre un message si elle est vide */
    private static void fill(VBox list, List<? extends Node> rows, String emptyText) {
        if (rows.isEmpty()) {
            Label empty = new Label(emptyText);
            empty.getStyleClass().add("gh-empty");
            empty.setMaxWidth(Double.MAX_VALUE);
            list.getChildren().setAll(empty);
            return;
        }
        list.getChildren().setAll(rows);
        rows.get(rows.size() - 1).getStyleClass().add("last");
    }

    private static VBox list() {
        VBox list = new VBox();
        list.getStyleClass().add("gh-list");
        return list;
    }

    /* Une rangée de boutons dont un seul est actif : les onglets et les filtres */
    private static HBox choices(String style, String selected, Consumer<String> onChoice, String... names) {
        HBox box = new HBox(6);
        box.setAlignment(Pos.CENTER_LEFT);
        ToggleGroup group = new ToggleGroup();
        for (String name : names) {
            ToggleButton button = new ToggleButton(name);
            button.getStyleClass().setAll(style);
            button.setToggleGroup(group);
            button.setSelected(name.equals(selected));
            button.setMinWidth(Region.USE_PREF_SIZE);
            box.getChildren().add(button);
        }
        group.selectedToggleProperty().addListener((obs, old, now) -> {
            if (now == null) {
                old.setSelected(true);   /* recliquer sur le choix actif ne le désactive pas */
            } else if (old != null) {
                onChoice.accept(((ToggleButton) now).getText());
            }
        });
        return box;
    }

    private static Button small(String text, String style, Runnable action) {
        Button button = new Button(text);
        button.getStyleClass().addAll(style, "gh-small");
        button.setMinWidth(Region.USE_PREF_SIZE);
        button.setOnAction(event -> action.run());
        return button;
    }

    private static Label badge(String text, boolean ok) {
        Label badge = new Label(text);
        badge.getStyleClass().addAll("badge", ok ? "ok" : "off");
        badge.setMinWidth(Region.USE_PREF_SIZE);
        return badge;
    }

    private static Label sha(String sha) {
        Label label = new Label(sha == null ? "—" : sha.substring(0, Math.min(7, sha.length())));
        label.getStyleClass().add("chip");
        label.setMinWidth(Region.USE_PREF_SIZE);
        return label;
    }

    private static Region spacer() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    /* ---------- Outils ---------- */

    private static String project(Long id) {
        return "/api/integration/projects/" + id;
    }

    private static String github(Long id) {
        return project(id) + "/github";
    }

    private void fail(VBox list, ApiException error) {
        fill(list, List.of(), "Impossible de charger la liste.");
        setMessage("Erreur : " + error.getMessage(), true);
    }

    private void failAction(int gen, ApiException error) {
        if (gen == generation) {
            setMessage("Erreur : " + error.getMessage(), true);
        }
    }

    private void setMessage(String message, boolean error) {
        messageLabel.getStyleClass().remove("error");
        if (error) {
            messageLabel.getStyleClass().add("error");
        }
        messageLabel.setText(message);
        show(messageLabel, message != null);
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
