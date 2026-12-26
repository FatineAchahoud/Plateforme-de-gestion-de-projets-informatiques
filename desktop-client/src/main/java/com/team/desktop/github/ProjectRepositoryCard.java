package com.team.desktop.github;

import static com.team.desktop.github.GithubAccountCard.show;

import java.util.List;
import java.util.function.Consumer;

import com.team.desktop.github.GithubModels.LinkRequest;
import com.team.desktop.github.GithubModels.Project;
import com.team.desktop.github.GithubModels.ProjectPage;
import com.team.desktop.github.GithubModels.Repository;
import com.team.desktop.github.GithubModels.RepositoryLink;
import com.team.desktop.ui.Assets;

import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/*
 * Carte "Dépôt du projet" : on choisit un de ses projets (lus dans project-service),
 * puis on voit son dépôt lié, ou on en lie un (réservé aux ADMIN du projet).
 */
public class ProjectRepositoryCard extends VBox {

    private final IntegrationApi integrationApi;
    private final IntegrationApi projectApi;
    private final Consumer<String> openUrl;

    private final ComboBox<Project> projectBox = new ComboBox<>();
    private final Label roleBadge = new Label();
    private final Label statusLabel = new Label();

    private final HBox linkedRow;
    private final Hyperlink repoLink = new Hyperlink();
    private final Button unlinkButton = new Button("Délier");

    private final VBox linkForm = new VBox(10);
    private final ComboBox<Repository> repoBox = new ComboBox<>();
    private final Button linkButton = new Button("Lier ce dépôt");

    private final Label hintLabel = new Label();

    /* Prévient la carte "Activité" : un dépôt vient d'être lié (link) ou il n'y en a plus (null) */
    private Consumer<RepositoryLink> onLinkChanged = link -> { };

    public void setOnLinkChanged(Consumer<RepositoryLink> onLinkChanged) {
        this.onLinkChanged = onLinkChanged;
    }
    private RepositoryLink currentLink;

    public ProjectRepositoryCard(IntegrationApi integrationApi, IntegrationApi projectApi, Consumer<String> openUrl) {
        this.integrationApi = integrationApi;
        this.projectApi = projectApi;
        this.openUrl = openUrl;

        /* En-tête : médaillon, titre, rôle dans le projet */
        Label cardTitle = new Label("Dépôt du projet");
        cardTitle.getStyleClass().add("card-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        roleBadge.getStyleClass().add("badge");
        HBox header = new HBox(14, Assets.emblem("emblem-projects.png", 52), cardTitle, spacer, roleBadge);
        header.setAlignment(Pos.CENTER_LEFT);

        /* Choix du projet */
        Label projectLabel = new Label("Projet");
        projectLabel.getStyleClass().add("field-label");
        projectBox.setPrefWidth(340);
        projectBox.setPromptText("Choisis un projet");
        projectBox.setConverter(converter(project -> project.name()));
        HBox projectRow = new HBox(12, projectLabel, projectBox);
        projectRow.setAlignment(Pos.CENTER_LEFT);

        statusLabel.getStyleClass().add("status");
        statusLabel.setWrapText(true);

        /* Dépôt lié : lien cliquable vers GitHub + bouton Délier */
        Region linkedSpacer = new Region();
        HBox.setHgrow(linkedSpacer, Priority.ALWAYS);
        repoLink.getStyleClass().add("repo-link");
        unlinkButton.getStyleClass().add("danger");
        linkedRow = new HBox(10, repoLink, linkedSpacer, unlinkButton);
        linkedRow.setAlignment(Pos.CENTER_LEFT);
        linkedRow.getStyleClass().add("linked-repo");

        /* Formulaire de liaison */
        Label formLabel = new Label("Choisis un dépôt parmi ceux auxquels Tesserae Hub a accès :");
        formLabel.getStyleClass().add("muted");
        repoBox.setPrefWidth(340);
        repoBox.setConverter(converter(repo -> repo.fullName() + (repo.isPrivate() ? "  ·  privé" : "")));
        linkButton.getStyleClass().add("primary");
        HBox formRow = new HBox(10, repoBox, linkButton);
        formRow.setAlignment(Pos.CENTER_LEFT);
        linkForm.getChildren().addAll(formLabel, formRow);

        hintLabel.getStyleClass().add("muted");
        hintLabel.setWrapText(true);

        getChildren().addAll(header, projectRow, statusLabel, linkedRow, linkForm, hintLabel);
        getStyleClass().add("card");

        projectBox.valueProperty().addListener((obs, old, project) -> loadLink(project));
        repoLink.setOnAction(event -> {
            if (currentLink != null) {
                openUrl.accept(currentLink.htmlUrl());
            }
        });
        linkButton.setOnAction(event -> link());
        unlinkButton.setOnAction(event -> confirmUnlink());

        hideDetails();
        show(roleBadge, false);
    }

    /* Recharge la liste des projets de l'utilisateur (en gardant le projet choisi si possible) */
    public void refresh() {
        Project previous = projectBox.getValue();
        hideDetails();
        setInfo("Chargement de tes projets...");
        FxAsync.run(() -> projectApi.get("/api/projects?size=100", ProjectPage.class),
                page -> {
                    List<Project> projects = page == null || page.items() == null ? List.of() : page.items();
                    projectBox.getItems().setAll(projects);
                    if (projects.isEmpty()) {
                        show(roleBadge, false);
                        setInfo("Tu n'es membre d'aucun projet pour l'instant.");
                        return;
                    }
                    Project toSelect = projects.stream()
                            .filter(project -> previous != null && project.id().equals(previous.id()))
                            .findFirst()
                            .orElse(projects.get(0));
                    projectBox.setValue(null);   /* force le rechargement même si c'est le même projet */
                    projectBox.setValue(toSelect);
                },
                this::showError);
    }

    private void loadLink(Project project) {
        hideDetails();
        currentLink = null;
        if (project == null) {
            show(roleBadge, false);
            return;
        }
        roleBadge.setText(project.isAdmin() ? "Administrateur" : "Membre");
        roleBadge.getStyleClass().removeAll("ok", "off");
        roleBadge.getStyleClass().add(project.isAdmin() ? "ok" : "off");
        show(roleBadge, true);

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
        currentLink = link;
        hideDetails();
        setInfo("Ce projet est relié à son dépôt GitHub :");
        repoLink.setText(link.fullName() + "  ↗");
        show(linkedRow, true);
        show(unlinkButton, project.isAdmin());
        onLinkChanged.accept(link);
    }

    private void showUnlinked(Project project) {
        hideDetails();
        setInfo("Aucun dépôt GitHub n'est lié à ce projet.");
        if (!project.isAdmin()) {
            setHint("Seul un administrateur du projet peut lier un dépôt.");
            return;
        }
        show(linkForm, true);
        loadRepositories();
    }

    /* Les dépôts que l'utilisateur peut lier : ceux où l'app Tesserae Hub est installée */
    private void loadRepositories() {
        repoBox.getItems().clear();
        repoBox.setDisable(true);
        linkButton.setDisable(true);
        repoBox.setPromptText("Chargement des dépôts...");
        FxAsync.run(() -> integrationApi.get("/api/integration/github/repositories", Repository[].class),
                repos -> {
                    repoBox.getItems().setAll(repos == null ? List.of() : List.of(repos));
                    repoBox.setPromptText("Choisis un dépôt");
                    repoBox.setDisable(false);
                    linkButton.setDisable(false);
                    if (repoBox.getItems().isEmpty()) {
                        show(linkForm, false);
                        setHint("Aucun dépôt accessible : installe l'app Tesserae Hub sur un dépôt GitHub.");
                    } else {
                        repoBox.setValue(repoBox.getItems().get(0));
                    }
                },
                error -> {
                    show(linkForm, false);
                    if (error.getStatus() == 404) {
                        setHint("Connecte d'abord ton compte GitHub (carte ci-dessus) pour voir tes dépôts.");
                    } else {
                        showError(error);
                    }
                });
    }

    private void link() {
        Project project = projectBox.getValue();
        Repository repo = repoBox.getValue();
        if (project == null || repo == null) {
            return;
        }
        linkButton.setDisable(true);
        setInfo("Liaison en cours...");
        FxAsync.run(() -> integrationApi.post("/api/integration/repository-links",
                        new LinkRequest(project.id(), repo.id()), RepositoryLink.class),
                link -> showLinked(link, project),
                error -> {
                    linkButton.setDisable(false);
                    showError(error);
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
                .ifPresent(button -> FxAsync.run(() -> {
                            integrationApi.delete("/api/integration/repository-links/" + project.id());
                            return null;
                        },
                        ignored -> {
                            currentLink = null;
                            showUnlinked(project);
                        },
                        this::showError));
    }

    private boolean isStillSelected(Project project) {
        Project selected = projectBox.getValue();
        return selected != null && selected.id().equals(project.id());
    }

    private void hideDetails() {
        show(linkedRow, false);
        show(linkForm, false);
        show(hintLabel, false);
    }

    private void setHint(String message) {
        hintLabel.setText(message);
        show(hintLabel, true);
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

    /* Ce que la liste déroulante affiche pour chaque élément */
    private static <T> StringConverter<T> converter(java.util.function.Function<T, String> toText) {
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
