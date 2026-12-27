package com.team.desktop.github;

import static com.team.desktop.github.GithubAccountCard.show;

import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import com.team.desktop.github.GithubModels.LinkRequest;
import com.team.desktop.github.GithubModels.Project;
import com.team.desktop.github.GithubModels.ProjectPage;
import com.team.desktop.github.GithubModels.Repository;
import com.team.desktop.github.GithubModels.RepositoryLink;

import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.ListCell;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/*
 * Bloc 1 : on choisit un de ses projets (lus dans project-service), puis on voit son dépôt.
 * Un ADMIN du projet peut lier un dépôt, en changer, ou le délier.
 */
public class ProjectRepositoryCard extends VBox {

    /* La page GitHub où l'on choisit à quels dépôts l'app Tesserae Hub a accès */
    private static final String INSTALLATIONS_URL = "https://github.com/settings/installations";

    private final IntegrationApi integrationApi;
    private final IntegrationApi projectApi;

    private final ComboBox<Project> projectBox = new ComboBox<>();
    private final Label roleBadge = new Label();
    private final Label statusLabel = new Label();

    private final Hyperlink repoLink = new Hyperlink();
    private final HBox adminActions = new HBox(8);
    private final HBox linkedRow;

    private final Label pickerTitle = new Label();
    private final ComboBox<Repository> repoBox = new ComboBox<>();
    private final Button linkButton = new Button("Lier ce dépôt");
    private final Button cancelButton = new Button("Annuler");
    private final HBox pickerRow = new HBox(10, repoBox, linkButton, cancelButton);
    private final Label pickerHint = new Label();
    private final VBox picker = new VBox(10);

    /* Prévient le bloc 2 : voici le dépôt du projet choisi (link), ou il n'y en a pas (null) */
    private Consumer<RepositoryLink> onLinkChanged = link -> { };
    private RepositoryLink currentLink;
    private int projectsRequest;   /* numéro de la dernière demande : une réponse en retard est ignorée */
    private int reposRequest;

    public ProjectRepositoryCard(IntegrationApi integrationApi, IntegrationApi projectApi, Consumer<String> openUrl) {
        this.integrationApi = integrationApi;
        this.projectApi = projectApi;

        /* Ligne 1 : le projet */
        Label projectLabel = new Label("Projet");
        projectLabel.getStyleClass().add("gh-heading");
        projectBox.setPrefWidth(340);
        projectBox.setPromptText("Choisis un projet");
        /* Le numéro distingue deux projets qui portent le même nom */
        projectBox.setConverter(converter(project -> project.name() + "  ·  n° " + project.id()));
        projectBox.setButtonCell(promptCell(projectBox));
        roleBadge.getStyleClass().add("badge");
        HBox projectRow = new HBox(14, projectLabel, projectBox,
                spacer(), roleBadge);
        projectRow.setAlignment(Pos.CENTER_LEFT);

        statusLabel.getStyleClass().add("status");
        statusLabel.setWrapText(true);

        /* Ligne 2 : le dépôt lié */
        Label repoLabel = new Label("Dépôt");
        repoLabel.getStyleClass().add("muted");
        repoLink.getStyleClass().add("repo-link");
        Button changeButton = small(new Button("Changer de dépôt"), "secondary");
        Button unlinkButton = small(new Button("Délier le dépôt"), "danger");
        adminActions.getChildren().addAll(changeButton, unlinkButton);
        linkedRow = new HBox(12, repoLabel, repoLink, spacer(), adminActions);
        linkedRow.setAlignment(Pos.CENTER_LEFT);
        linkedRow.getStyleClass().add("gh-repo");

        /* Choix d'un dépôt : visible sans dépôt lié, ou après "Changer de dépôt" */
        pickerTitle.getStyleClass().add("field-label");
        repoBox.setPrefWidth(340);
        repoBox.setConverter(converter(repo -> repo.fullName() + (repo.isPrivate() ? "  ·  privé" : "")));
        repoBox.setButtonCell(promptCell(repoBox));
        linkButton.getStyleClass().add("primary");
        cancelButton.getStyleClass().add("secondary");
        pickerRow.setAlignment(Pos.CENTER_LEFT);
        pickerHint.getStyleClass().add("muted");
        pickerHint.setWrapText(true);
        Label missing = new Label("Ton dépôt n'est pas dans la liste ?");
        missing.getStyleClass().add("muted");
        Button allowButton = small(new Button("Autoriser un autre dépôt sur GitHub  ↗"), "secondary");
        Button reloadButton = small(new Button("Recharger la liste"), "secondary");
        HBox missingRow = new HBox(10, missing, allowButton, reloadButton);
        missingRow.setAlignment(Pos.CENTER_LEFT);
        picker.getChildren().addAll(pickerTitle, pickerRow, pickerHint, missingRow);
        picker.getStyleClass().add("gh-form");

        getChildren().addAll(projectRow, statusLabel, linkedRow, picker);
        getStyleClass().addAll("card", "gh-card");

        projectBox.valueProperty().addListener((obs, old, project) -> loadLink(project));
        repoLink.setOnAction(event -> {
            if (currentLink != null) {
                openUrl.accept(currentLink.htmlUrl());
            }
        });
        changeButton.setOnAction(event -> openPicker());
        cancelButton.setOnAction(event -> show(picker, false));
        linkButton.setOnAction(event -> link());
        unlinkButton.setOnAction(event -> confirmUnlink());
        allowButton.setOnAction(event -> openUrl.accept(INSTALLATIONS_URL));
        reloadButton.setOnAction(event -> loadRepositories());

        hideDetails();
        show(roleBadge, false);
    }

    public void setOnLinkChanged(Consumer<RepositoryLink> onLinkChanged) {
        this.onLinkChanged = onLinkChanged;
    }

    /* Recharge la liste des projets de l'utilisateur (en gardant le projet choisi si possible) */
    public void refresh() {
        int request = ++projectsRequest;
        Project previous = projectBox.getValue();
        projectBox.setValue(null);   /* vide aussi le bloc 2, et force le rechargement du même projet */
        setInfo("Chargement de tes projets...");
        FxAsync.run(() -> projectApi.get("/api/projects?size=100", ProjectPage.class),
                page -> {
                    if (request != projectsRequest) {
                        return;
                    }
                    List<Project> projects = page == null || page.items() == null ? List.of() : page.items();
                    projectBox.getItems().setAll(projects);
                    if (projects.isEmpty()) {
                        setInfo("Tu n'es membre d'aucun projet pour l'instant.");
                        return;
                    }
                    projectBox.setValue(projects.stream()
                            .filter(project -> previous != null && project.id().equals(previous.id()))
                            .findFirst()
                            .orElse(projects.get(0)));
                },
                error -> {
                    if (request == projectsRequest) {
                        showError(error);
                    }
                });
    }

    private void loadLink(Project project) {
        hideDetails();
        currentLink = null;
        onLinkChanged.accept(null);   /* sinon les issues du projet précédent resteraient affichées */
        show(roleBadge, project != null);
        if (project == null) {
            return;
        }
        roleBadge.setText(project.isAdmin() ? "Administrateur" : "Membre");
        roleBadge.getStyleClass().removeAll("ok", "off");
        roleBadge.getStyleClass().add(project.isAdmin() ? "ok" : "off");

        setInfo("Lecture du dépôt lié...");
        FxAsync.run(() -> integrationApi.get("/api/integration/repository-links/" + project.id(), RepositoryLink.class),
                link -> {
                    if (isStillSelected(project)) {
                        showLinked(link, project);
                    }
                },
                error -> {
                    if (!isStillSelected(project)) {
                        return;
                    }
                    if (error.getStatus() == 404) {
                        showUnlinked(project);
                    } else {
                        showError(error);
                    }
                });
    }

    private void showLinked(RepositoryLink link, Project project) {
        hideDetails();
        setInfo(null);
        currentLink = link;
        repoLink.setText(link.fullName() + "  ↗");
        show(linkedRow, true);
        show(adminActions, project.isAdmin());
        onLinkChanged.accept(link);
    }

    private void showUnlinked(Project project) {
        hideDetails();
        currentLink = null;
        onLinkChanged.accept(null);
        if (!project.isAdmin()) {
            setInfo("Aucun dépôt n'est lié à ce projet. Seul un administrateur du projet peut en lier un.");
            return;
        }
        setInfo(null);
        openPicker();
    }

    /* ---------- Choisir un dépôt ---------- */

    private void openPicker() {
        boolean replacing = currentLink != null;
        pickerTitle.setText(replacing
                ? "Remplacer le dépôt de ce projet par :"
                : "Aucun dépôt n'est lié à ce projet. Choisis-en un :");
        show(cancelButton, replacing);
        show(picker, true);
        loadRepositories();
    }

    /* Les dépôts que l'utilisateur peut lier : ceux où l'app Tesserae Hub est installée */
    private void loadRepositories() {
        int request = ++reposRequest;
        repoBox.getItems().clear();
        repoBox.setPromptText("Chargement des dépôts...");
        setPickerEnabled(false);
        show(pickerHint, false);
        FxAsync.run(() -> integrationApi.get("/api/integration/github/repositories", Repository[].class),
                repos -> {
                    if (request != reposRequest) {
                        return;
                    }
                    List<Repository> choices = (repos == null ? List.<Repository>of() : List.of(repos)).stream()
                            .filter(repo -> currentLink == null || !repo.id().equals(currentLink.githubRepoId()))
                            .toList();
                    repoBox.getItems().setAll(choices);
                    if (choices.isEmpty()) {
                        repoBox.setPromptText("Aucun dépôt disponible");
                        setHint(currentLink == null
                                ? "Tesserae Hub n'a accès à aucun de tes dépôts : autorise-en un sur GitHub, puis recharge la liste."
                                : "Tesserae Hub n'a accès à aucun autre dépôt : autorise-en un sur GitHub, puis recharge la liste.");
                        return;
                    }
                    repoBox.setPromptText("Choisis un dépôt");
                    repoBox.setValue(choices.size() == 1 ? choices.get(0) : null);
                    setPickerEnabled(true);
                },
                error -> {
                    if (request != reposRequest) {
                        return;
                    }
                    repoBox.setPromptText("Aucun dépôt disponible");
                    setHint(error.getStatus() == 404
                            ? "Connecte d'abord ton compte GitHub pour voir tes dépôts."
                            : "Erreur : " + error.getMessage());
                });
    }

    private void link() {
        Project project = projectBox.getValue();
        Repository repo = repoBox.getValue();
        if (project == null) {
            return;
        }
        if (repo == null) {
            setHint("Choisis d'abord un dépôt dans la liste.");
            return;
        }
        setPickerEnabled(false);
        FxAsync.run(() -> integrationApi.post("/api/integration/repository-links",
                        new LinkRequest(project.id(), repo.id()), RepositoryLink.class),
                link -> {
                    if (isStillSelected(project)) {
                        showLinked(link, project);
                    }
                },
                error -> {
                    if (isStillSelected(project)) {
                        setPickerEnabled(true);
                        setHint("Erreur : " + error.getMessage());
                    }
                });
    }

    private void confirmUnlink() {
        Project project = projectBox.getValue();
        if (project == null || currentLink == null) {
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Délier " + currentLink.fullName() + " du projet « " + project.name() + " » ?\n"
                        + "Le dépôt GitHub lui-même n'est pas modifié.",
                ButtonType.OK, ButtonType.CANCEL);
        confirm.setHeaderText(null);
        confirm.showAndWait()
                .filter(button -> button == ButtonType.OK)
                .ifPresent(button -> unlink(project));
    }

    private void unlink(Project project) {
        FxAsync.run(() -> {
                    integrationApi.delete("/api/integration/repository-links/" + project.id());
                    return null;
                },
                ignored -> {
                    if (isStillSelected(project)) {
                        showUnlinked(project);
                    }
                },
                error -> {
                    if (isStillSelected(project)) {
                        showError(error);
                    }
                });
    }

    /* ---------- Outils ---------- */

    private boolean isStillSelected(Project project) {
        Project selected = projectBox.getValue();
        return selected != null && selected.id().equals(project.id());
    }

    private void hideDetails() {
        show(linkedRow, false);
        show(picker, false);
        reposRequest++;
    }

    private void setPickerEnabled(boolean enabled) {
        repoBox.setDisable(!enabled);
        linkButton.setDisable(!enabled);
    }

    private void setHint(String message) {
        pickerHint.setText(message);
        show(pickerHint, true);
    }

    private void setInfo(String message) {
        statusLabel.getStyleClass().remove("error");
        statusLabel.setText(message);
        show(statusLabel, message != null);
    }

    private void showError(ApiException error) {
        setInfo("Erreur : " + error.getMessage());
        statusLabel.getStyleClass().add("error");
    }

    private static Region spacer() {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        return spacer;
    }

    private static Button small(Button button, String style) {
        button.getStyleClass().addAll(style, "gh-small");
        button.setMinWidth(Region.USE_PREF_SIZE);
        return button;
    }

    /* JavaFX n'affiche plus le texte d'invite une fois la liste vidée : on le remet nous-mêmes */
    static <T> ListCell<T> promptCell(ComboBox<T> box) {
        ListCell<T> cell = new ListCell<>() {
            @Override
            protected void updateItem(T item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null) {
                    setText(box.getPromptText());
                } else {
                    setText(box.getConverter().toString(item));
                }
            }
        };
        box.promptTextProperty().addListener((obs, old, prompt) -> {
            if (cell.getItem() == null) {
                cell.setText(prompt);
            }
        });
        return cell;
    }

    /* Ce que la liste déroulante affiche pour chaque élément */
    private static <T> StringConverter<T> converter(Function<T, String> toText) {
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
