package com.team.desktop.github;

import static com.team.desktop.github.GithubAccountCard.show;

import java.time.OffsetDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import java.util.function.Consumer;

import com.team.desktop.github.GithubModels.LinkIssueRequest;
import com.team.desktop.github.GithubModels.NewIssue;
import com.team.desktop.github.GithubModels.RepositoryLink;
import com.team.desktop.github.GithubModels.TaskIssueLink;
import com.team.desktop.ui.Assets;

import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/*
 * Carte "Tâches ↔ issues" : relie une tâche du projet à une issue GitHub (nouvelle ou existante)
 * et liste les liaisons du projet, avec l'état réel de chaque issue lu chez GitHub.
 * Elle ne dépend pas de l'écran des tâches : elle travaille avec le NUMÉRO de la tâche.
 * Quand l'écran des tâches existera, il pourra appeler le même serveur avec les mêmes routes.
 */
public class TaskIssueCard extends VBox {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("d MMM yyyy", Locale.FRENCH);
    private static final String MODE_CREATE = "Créer une nouvelle issue";
    private static final String MODE_LINK = "Lier une issue existante";

    private final IntegrationApi api;
    private final Consumer<String> openUrl;

    private final Label messageLabel = new Label();
    private final VBox linksList = new VBox(8);

    private final TextField taskField = new TextField();
    private final ComboBox<String> modeBox = new ComboBox<>();
    private final TextField issueTitle = new TextField();
    private final TextArea issueBody = new TextArea();
    private final TextField issueNumber = new TextField();
    private final VBox createFields = new VBox(10);
    private final VBox linkFields = new VBox(10);
    private final Button submitButton = new Button();

    private Long projectId;
    private int generation;   /* change à chaque projet : les réponses en retard sont ignorées */

    public TaskIssueCard(IntegrationApi api, Consumer<String> openUrl) {
        this.api = api;
        this.openUrl = openUrl;

        /* En-tête */
        Label title = new Label("Tâches ↔ issues");
        title.getStyleClass().add("card-title");
        Label subtitle = new Label("Relie une tâche du projet à une issue GitHub.");
        subtitle.getStyleClass().add("muted");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Button refreshButton = new Button("Actualiser");
        refreshButton.getStyleClass().add("secondary");
        refreshButton.setOnAction(event -> loadLinks());
        HBox header = new HBox(14, Assets.emblem("emblem-tasks.png", 44), new VBox(2, title, subtitle),
                spacer, refreshButton);
        header.setAlignment(Pos.CENTER_LEFT);

        messageLabel.getStyleClass().add("status");
        messageLabel.setWrapText(true);
        show(messageLabel, false);

        /* Formulaire : numéro de tâche, mode, puis les champs du mode choisi */
        Label taskLabel = new Label("Tâche n°");
        taskLabel.getStyleClass().add("field-label");
        taskField.setPromptText("ex. 101");
        taskField.setPrefColumnCount(6);
        modeBox.getItems().setAll(MODE_CREATE, MODE_LINK);
        modeBox.setValue(MODE_CREATE);
        modeBox.setOnAction(event -> updateMode());
        HBox topRow = new HBox(12, taskLabel, taskField, modeBox);
        topRow.setAlignment(Pos.CENTER_LEFT);

        issueTitle.setPromptText("Titre de l'issue (souvent le titre de la tâche)");
        issueBody.setPromptText("Description (facultative)");
        issueBody.setPrefRowCount(3);
        issueBody.setWrapText(true);
        createFields.getChildren().addAll(issueTitle, issueBody);

        issueNumber.setPromptText("Numéro de l'issue, ex. 3");
        issueNumber.setPrefColumnCount(10);
        linkFields.getChildren().add(issueNumber);

        submitButton.getStyleClass().add("primary");
        submitButton.setOnAction(event -> submit());

        VBox form = new VBox(10, topRow, createFields, linkFields, submitButton);
        form.getStyleClass().add("issue-form");

        Label listTitle = new Label("Tâches déjà liées");
        listTitle.getStyleClass().add("field-label");

        getChildren().addAll(header, messageLabel, form, listTitle, linksList);
        getStyleClass().add("card");
        updateMode();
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
        show(this, true);
        setMessage(null, false);
        loadLinks();
    }

    private void updateMode() {
        boolean create = MODE_CREATE.equals(modeBox.getValue());
        show(createFields, create);
        show(linkFields, !create);
        submitButton.setText(create ? "Créer l'issue et la lier" : "Lier l'issue");
    }

    /* ---------- Liste des liaisons du projet ---------- */

    private void loadLinks() {
        Long id = projectId;
        if (id == null) {
            return;
        }
        int gen = generation;
        linksList.getChildren().setAll(empty("Chargement..."));
        FxAsync.run(() -> api.get(base(id) + "/task-issues", TaskIssueLink[].class),
                links -> {
                    if (gen != generation) {
                        return;
                    }
                    linksList.getChildren().clear();
                    if (links == null || links.length == 0) {
                        linksList.getChildren().add(empty("Aucune tâche liée pour l'instant."));
                    }
                    for (TaskIssueLink link : links == null ? new TaskIssueLink[0] : links) {
                        linksList.getChildren().add(row(link, id, gen));
                    }
                },
                error -> {
                    if (gen == generation) {
                        linksList.getChildren().setAll(empty("—"));
                        setMessage("Erreur : " + error.getMessage(), true);
                    }
                });
    }

    /* Une ligne par liaison ; l'état réel (ouverte / fermée) est demandé à GitHub ligne par ligne */
    private HBox row(TaskIssueLink link, Long id, int gen) {
        Label chip = new Label("Tâche " + link.taskId());
        chip.getStyleClass().add("chip");

        Hyperlink issueLink = new Hyperlink(link.issueTitle() == null ? "(sans titre)" : link.issueTitle());
        issueLink.getStyleClass().add("row-title");
        issueLink.setWrapText(true);
        issueLink.setOnAction(event -> openUrl.accept(link.htmlUrl()));
        Label meta = new Label("issue #" + link.issueNumber() + "  ·  liée le " + date(link.linkedAt()));
        meta.getStyleClass().add("row-meta");
        VBox text = new VBox(2, issueLink, meta);
        HBox.setHgrow(text, Priority.ALWAYS);

        Label state = new Label("…");
        state.getStyleClass().addAll("badge", "off");

        Button unlink = new Button("Délier");
        unlink.getStyleClass().add("danger");
        unlink.setOnAction(event -> confirmUnlink(link, id));

        HBox row = new HBox(12, chip, text, state, unlink);
        row.setAlignment(Pos.CENTER_LEFT);
        row.getStyleClass().add("activity-row");

        FxAsync.run(() -> api.get(base(id) + "/tasks/" + link.taskId() + "/issue", TaskIssueLink.class),
                fresh -> {
                    if (gen != generation) {
                        return;
                    }
                    boolean open = "open".equals(fresh.issueState());
                    state.setText(open ? "ouverte" : "fermée");
                    state.getStyleClass().removeAll("ok", "off");
                    state.getStyleClass().add(open ? "ok" : "off");
                    if (fresh.issueTitle() != null) {
                        issueLink.setText(fresh.issueTitle());   /* le titre a pu changer sur GitHub */
                    }
                },
                error -> state.setText("?"));
        return row;
    }

    /* ---------- Créer ou lier ---------- */

    private void submit() {
        Long id = projectId;
        if (id == null) {
            return;
        }
        Long taskId = parseNumber(taskField.getText());
        if (taskId == null) {
            setMessage("Le numéro de tâche doit être un nombre, par exemple 101.", true);
            return;
        }
        int gen = generation;
        setMessage(null, false);

        if (MODE_CREATE.equals(modeBox.getValue())) {
            String title = issueTitle.getText() == null ? "" : issueTitle.getText().trim();
            if (title.isEmpty()) {
                setMessage("Le titre de l'issue est obligatoire.", true);
                return;
            }
            submitButton.setDisable(true);
            NewIssue body = new NewIssue(title, issueBody.getText());
            FxAsync.run(() -> api.post(base(id) + "/tasks/" + taskId + "/issue", body, TaskIssueLink.class),
                    created -> done(gen, "Issue #" + created.issueNumber() + " créée et liée à la tâche " + taskId + "."),
                    this::failed);
        } else {
            Long number = parseNumber(issueNumber.getText());
            if (number == null) {
                setMessage("Le numéro de l'issue doit être un nombre, par exemple 3.", true);
                return;
            }
            submitButton.setDisable(true);
            FxAsync.run(() -> api.put(base(id) + "/tasks/" + taskId + "/issue",
                            new LinkIssueRequest(number), TaskIssueLink.class),
                    linked -> done(gen, "Tâche " + taskId + " liée à l'issue #" + linked.issueNumber() + "."),
                    this::failed);
        }
    }

    private void done(int gen, String message) {
        submitButton.setDisable(false);
        if (gen != generation) {
            return;
        }
        taskField.clear();
        issueTitle.clear();
        issueBody.clear();
        issueNumber.clear();
        setMessage(message, false);
        loadLinks();
    }

    private void failed(ApiException error) {
        submitButton.setDisable(false);
        setMessage("Erreur : " + error.getMessage(), true);
    }

    private void confirmUnlink(TaskIssueLink link, Long id) {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Délier la tâche " + link.taskId() + " de l'issue #" + link.issueNumber() + " ?\n"
                        + "L'issue reste sur GitHub.",
                ButtonType.OK, ButtonType.CANCEL);
        confirm.setHeaderText(null);
        int gen = generation;
        confirm.showAndWait()
                .filter(button -> button == ButtonType.OK)
                .ifPresent(button -> FxAsync.run(() -> {
                            api.delete(base(id) + "/tasks/" + link.taskId() + "/issue");
                            return null;
                        },
                        ignored -> {
                            if (gen == generation) {
                                setMessage("Tâche " + link.taskId() + " déliée.", false);
                                loadLinks();
                            }
                        },
                        this::failed));
    }

    /* ---------- Outils ---------- */

    private String base(Long id) {
        return "/api/integration/projects/" + id;
    }

    private static Long parseNumber(String text) {
        try {
            return text == null ? null : Long.parseLong(text.trim());
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private Label empty(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("empty-label");
        return label;
    }

    private void setMessage(String message, boolean error) {
        if (message == null) {
            show(messageLabel, false);
            return;
        }
        messageLabel.getStyleClass().remove("error");
        if (error) {
            messageLabel.getStyleClass().add("error");
        }
        messageLabel.setText(message);
        show(messageLabel, true);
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
