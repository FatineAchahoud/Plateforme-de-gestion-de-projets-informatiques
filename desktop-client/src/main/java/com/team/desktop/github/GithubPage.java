package com.team.desktop.github;

import java.util.function.Consumer;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/*
 * La page GitHub, en deux blocs :
 *   1. le projet et son dépôt (ProjectRepositoryCard) ;
 *   2. ce qui se passe dans ce dépôt : issues et leurs tâches, commits, branches (ProjectActivityCard).
 * Le compte GitHub est un petit menu en haut à droite ; sa carte ne s'ouvre que s'il faut se connecter.
 */
public class GithubPage extends ScrollPane {

    private final GithubAccountCard accountCard;
    private final ProjectRepositoryCard projectCard;

    /* integrationApi : integration-service (8088) ; projectApi : project-service (8082), pour les projets ;
       taskApi : task-service (8083), pour les titres des tâches */
    public GithubPage(IntegrationApi integrationApi, IntegrationApi projectApi, IntegrationApi taskApi,
                      Consumer<String> openUrl) {
        projectCard = new ProjectRepositoryCard(integrationApi, projectApi, openUrl);
        /* Quand le compte GitHub change, la liste des dépôts disponibles change aussi */
        accountCard = new GithubAccountCard(integrationApi, openUrl, projectCard::refresh);
        ProjectActivityCard activityCard = new ProjectActivityCard(integrationApi, taskApi, openUrl);
        projectCard.setOnLinkChanged(activityCard::showRepository);

        Label title = new Label("GitHub");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("Le dépôt de ton projet, ses issues et les tâches qui s'y rattachent.");
        subtitle.getStyleClass().add("page-subtitle");
        GithubGuide guide = new GithubGuide();
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(12, new VBox(6, title, subtitle), spacer, guide.toggle(), accountCard.menu());
        header.setAlignment(Pos.CENTER_LEFT);
        header.setMaxWidth(980);

        /* Un filet discret à la place de la frise : la page reste sobre */
        Region rule = new Region();
        rule.getStyleClass().add("gh-rule");
        rule.setMaxWidth(980);
        VBox.setMargin(rule, new Insets(16, 0, 0, 0));

        VBox cards = new VBox(18, guide, accountCard, projectCard, activityCard);
        cards.setMaxWidth(980);
        VBox.setMargin(cards, new Insets(20, 0, 0, 0));

        VBox page = new VBox(header, rule, cards);
        page.getStyleClass().add("content");
        setContent(page);
        setFitToWidth(true);
        getStyleClass().add("page-scroll");
    }

    /* Au démarrage et après un changement d'utilisateur */
    public void refresh() {
        accountCard.refresh();
        projectCard.refresh();
    }
}
