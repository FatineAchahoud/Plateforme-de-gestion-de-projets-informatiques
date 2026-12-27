package com.team.desktop.dashboard;

import java.util.ArrayList;
import java.util.List;

import com.team.desktop.github.ApiException;
import com.team.desktop.github.FxAsync;
import com.team.desktop.github.IntegrationApi;
import com.team.desktop.issue.IssuePane;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Tab;
import javafx.scene.control.TabPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/*
 * Le module "Tableau de bord" (partie de Hafsa) : onglets "Statistiques" et "Problèmes".
 * Charge la liste des projets de l'utilisateur une seule fois et la donne à chaque onglet.
 * Se recharge à chaque fois que la page est affichée (l'utilisateur a pu changer dans la barre du haut).
 */
public class DashboardPage extends ScrollPane {

    private final IntegrationApi projectApi;
    private final StatisticsPane statisticsPane;
    private final IssuePane issuePane;
    private final Label loadingLabel = new Label();

    /* projectApi : project-service (8082) ; dashboardApi : dashboard-service (8084) ; issueApi : issue-service (8085) */
    public DashboardPage(IntegrationApi projectApi, IntegrationApi dashboardApi, IntegrationApi issueApi) {
        this.projectApi = projectApi;
        this.statisticsPane = new StatisticsPane(dashboardApi);
        this.issuePane = new IssuePane(issueApi, projectApi);

        Label title = new Label("Tableau de bord");
        title.getStyleClass().add("page-title");
        Label subtitle = new Label("Suis la progression de tes projets et les problèmes rencontrés.");
        subtitle.getStyleClass().add("page-subtitle");

        Button refreshButton = new Button("Actualiser");
        refreshButton.getStyleClass().add("secondary");
        refreshButton.setOnAction(event -> refresh());
        loadingLabel.getStyleClass().add("muted");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox titleRow = new HBox(12, new VBox(4, title, subtitle), spacer, loadingLabel, refreshButton);
        titleRow.setAlignment(Pos.CENTER_LEFT);

        Region frieze = new Region();
        frieze.getStyleClass().add("frieze");
        VBox.setMargin(frieze, new Insets(14, -44, 0, -44));   /* comme GithubPage : la frise va d'un bord à l'autre */

        TabPane tabs = new TabPane(tab("Statistiques", statisticsPane), tab("Problèmes", issuePane));
        tabs.setTabClosingPolicy(TabPane.TabClosingPolicy.UNAVAILABLE);
        tabs.getStyleClass().add("dashboard-tabs");
        VBox.setMargin(tabs, new Insets(18, 0, 0, 0));

        VBox page = new VBox(6, titleRow, frieze, tabs);
        page.getStyleClass().add("content");
        setContent(page);
        setFitToWidth(true);
        getStyleClass().add("page-scroll");
        getStylesheets().add(getClass().getResource("/com/team/desktop/dashboard/dashboard.css").toExternalForm());

        /* Chaque fois que la page est (ré)affichée dans la fenêtre : on recharge */
        parentProperty().addListener((obs, oldParent, newParent) -> {
            if (newParent != null) {
                refresh();
            }
        });
    }

    /* Recharge les projets de l'utilisateur courant, puis chaque onglet */
    public void refresh() {
        loadingLabel.setText("Chargement...");
        FxAsync.run(this::fetchAllProjects,
                projects -> {
                    loadingLabel.setText("");
                    statisticsPane.setProjects(projects);
                    issuePane.setProjects(projects);
                },
                error -> {
                    loadingLabel.setText("");
                    statisticsPane.showProjectsError(error);
                    issuePane.showProjectsError(error);
                });
    }

    /* GET /api/projects est paginé (100 au plus par page) : on lit les pages tant que hasNext (au plus 10) */
    private List<ProjectSummary> fetchAllProjects() throws ApiException {
        List<ProjectSummary> all = new ArrayList<>();
        for (int page = 0; page < 10; page++) {
            ProjectSummary.Page result = projectApi.get("/api/projects?page=" + page + "&size=100", ProjectSummary.Page.class);
            if (result == null || result.items() == null) {
                break;
            }
            all.addAll(result.items());
            if (!result.hasNext()) {
                break;
            }
        }
        return all;
    }

    private static Tab tab(String name, javafx.scene.Node content) {
        Tab tab = new Tab(name, content);
        tab.setClosable(false);
        return tab;
    }
}
