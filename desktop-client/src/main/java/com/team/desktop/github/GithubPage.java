package com.team.desktop.github;

import java.util.function.Consumer;

import javafx.geometry.Insets;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/* La page du module GitHub : le compte de l'utilisateur, puis le dépôt de chaque projet */
public class GithubPage extends ScrollPane {

    private final GithubAccountCard accountCard;
    private final ProjectRepositoryCard projectCard;

    /* integrationApi : integration-service (8088) ; projectApi : project-service (8082), pour lister les projets */
    public GithubPage(IntegrationApi integrationApi, IntegrationApi projectApi, Consumer<String> openUrl) {
        Label title = new Label("GitHub");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("Relie ton compte GitHub, puis associe chaque projet à son dépôt.");
        subtitle.getStyleClass().add("page-subtitle");
        Region frieze = new Region();
        frieze.getStyleClass().add("frieze");
        VBox.setMargin(frieze, new Insets(14, -44, 0, -44));   /* marges négatives : la frise va d'un bord à l'autre */

        projectCard = new ProjectRepositoryCard(integrationApi, projectApi, openUrl);
        /* Quand le compte GitHub change, la liste des dépôts disponibles change aussi */
        accountCard = new GithubAccountCard(integrationApi, openUrl, projectCard::refresh);

        /* Quand un dépôt est lié à un projet, la carte "Activité" affiche ses issues, commits et branches */
        ProjectActivityCard activityCard = new ProjectActivityCard(integrationApi, openUrl);
        /* ... et la carte "Tâches ↔ issues" permet de relier les tâches du projet à ces issues */
        TaskIssueCard taskIssueCard = new TaskIssueCard(integrationApi, openUrl);
        projectCard.setOnLinkChanged(link -> {
            activityCard.showRepository(link);
            taskIssueCard.showRepository(link);
        });

        VBox cards = new VBox(22, accountCard, projectCard, activityCard, taskIssueCard);
        cards.setMaxWidth(860);
        VBox.setMargin(cards, new Insets(22, 0, 0, 0));

        VBox page = new VBox(6, title, subtitle, frieze, cards);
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
