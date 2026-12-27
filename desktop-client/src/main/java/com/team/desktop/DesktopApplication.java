package com.team.desktop;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.team.desktop.dashboard.DashboardPage;
import com.team.desktop.github.GithubPage;
import com.team.desktop.github.IntegrationApi;
import com.team.desktop.project.ProjectsPage;
import com.team.desktop.ui.Assets;
import com.team.desktop.ui.TesseraTransition;
import com.team.desktop.diagrameditor.DiagramEditorView;

import javafx.animation.FadeTransition;
import javafx.application.Application;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.stage.Stage;
import javafx.util.Duration;

public class DesktopApplication extends Application {

    private final StackPane content = new StackPane();
    private final Map<String, Button> navButtons = new LinkedHashMap<>();
    private final Map<String, Node> views = new HashMap<>();
    private List<AppModule> modules;

    @Override
    public void start(Stage stage) {
        boolean classicFonts = Assets.loadFonts();

        Session session = new Session("1");
        IntegrationApi integrationApi = new IntegrationApi("http://localhost:8088", session);
        IntegrationApi projectApi = new IntegrationApi("http://localhost:8082", session, "project-service (port 8082)");
        IntegrationApi taskApi = new IntegrationApi("http://localhost:8083", session, "task-service (port 8083)");
        GithubPage githubView = new GithubPage(
                integrationApi, projectApi, taskApi, url -> getHostServices().showDocument(url));
        IntegrationApi dashboardApi = new IntegrationApi("http://localhost:8084", session, "dashboard-service (port 8084)");
        IntegrationApi issueApi = new IntegrationApi("http://localhost:8085", session, "issue-service (port 8085)");
        DashboardPage dashboardView = new DashboardPage(projectApi, dashboardApi, issueApi);
        ProjectsPage projectsView = new ProjectsPage(projectApi);

        /* Les modules de l'application : chaque membre remplace null par son écran quand sa partie est prête */
        modules = List.of(
                new AppModule("dashboard", "Tableau de bord", "Statistiques, progression et problèmes",
                        "emblem-dashboard.png", () -> dashboardView),
                new AppModule("projects", "Projets", "Créer, organiser et suivre les projets",
                        "emblem-projects.png", () -> projectsView),
                new AppModule("tasks", "Tâches", "Le travail de chaque projet, pièce par pièce",
                        "emblem-tasks.png", null),
                new AppModule("diagrams", "Diagrammes", "Concevoir l'architecture visuellement",
                        "emblem-diagrams.png", DiagramEditorView::new),
                new AppModule("collaboration", "Collaboration", "Échanger avec l'équipe",
                        "emblem-collaboration.png", com.team.desktop.collaboration.CollaborationPage::new),
                new AppModule("github", "GitHub", "Compte, dépôts, commits et issues",
                        "emblem-github.png", () -> githubView));

        BorderPane workspace = new BorderPane(content);
        workspace.setTop(buildTopBar(session, githubView, projectsView));
        workspace.getStyleClass().add("workspace");

        BorderPane shell = new BorderPane(workspace);
        shell.setLeft(buildSidebar());

        /* L'écran d'ouverture est posé PAR-DESSUS l'application, qui se prépare en dessous */
        SplashView splash = new SplashView();
        StackPane root = new StackPane(shell, splash);
        if (classicFonts) {
            root.getStyleClass().add("classic-fonts");
        }

        Scene scene = new Scene(root, 1240, 780);
        scene.getStylesheets().add(getClass().getResource("/com/team/desktop/tesserae.css").toExternalForm());

        Image icon = Assets.image("icon-mark.png", 256);
        if (icon != null) {
            stage.getIcons().add(icon);
        }
        stage.setTitle("Tesserae");
        stage.setMinWidth(1000);
        stage.setMinHeight(660);
        stage.setScene(scene);
        stage.show();

        showView("home");
        githubView.refresh();   /* le statut GitHub se charge pendant l'écran d'ouverture */

        splash.setOnFinished(() -> TesseraTransition.shatter(root, splash, () -> navigate("home")));
        splash.play();
    }

    private VBox buildSidebar() {
        Label name = new Label("TESSERAE");
        name.getStyleClass().add("brand-name");
        Label tagline = new Label("Chaque pièce compte");
        tagline.getStyleClass().add("brand-tagline");

        HBox brand = new HBox(12, Assets.icon("icon-mark.png", 40), new VBox(1, name, tagline));
        brand.getStyleClass().add("brand");

        VBox sidebar = new VBox(brand, navButton("home", "Atelier", Assets.icon("icon-mark.png", 22)));
        sidebar.getStyleClass().add("sidebar");

        Label section = new Label("MODULES");
        section.getStyleClass().add("nav-section");
        sidebar.getChildren().add(section);

        for (AppModule module : modules) {
            Button button = navButton(module.id(), module.name(), Assets.emblem(module.emblem(), 24));
            if (!module.available()) {
                button.setText(module.name() + "  ·  bientôt");
                button.setDisable(true);
            }
            sidebar.getChildren().add(button);
        }
        return sidebar;
    }

    private Button navButton(String id, String text, Node graphic) {
        Button button = new Button(text, graphic);
        button.getStyleClass().add("nav-item");
        button.setMaxWidth(Double.MAX_VALUE);
        button.setOnAction(event -> navigate(id));
        navButtons.put(id, button);
        return button;
    }

    /* TEMPORAIRE : en attendant l'écran de login, on choisit l'utilisateur à la main */
    private HBox buildTopBar(Session session, GithubPage githubView, ProjectsPage projectsView) {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        Label hint = new Label("Utilisateur (temporaire, en attendant le login)");
        hint.getStyleClass().add("muted");

        TextField userField = new TextField(session.getUserId());
        userField.setPrefColumnCount(4);

        Button applyButton = new Button("Changer");
        applyButton.getStyleClass().add("secondary");
        applyButton.setOnAction(event -> {
            session.setUserId(userField.getText().trim());
            githubView.refresh();
            projectsView.refresh();
        });

        HBox bar = new HBox(10, spacer, hint, userField, applyButton);
        bar.getStyleClass().add("topbar");
        return bar;
    }

    /* Change de page avec un fondu court ; l'accueil rejoue la pose de ses tuiles */
    private void navigate(String id) {
        Node view = showView(id);
        if (view == null) {
            return;
        }
        view.setOpacity(0);
        FadeTransition fade = new FadeTransition(Duration.millis(150), view);
        fade.setToValue(1);
        fade.play();
        if (view instanceof HomeView home) {
            home.playEntrance();
        }
    }

    private Node showView(String id) {
        Node view = views.computeIfAbsent(id, key -> key.equals("home")
                ? new HomeView(modules, this::navigate)
                : modules.stream()
                        .filter(module -> module.id().equals(key) && module.available())
                        .findFirst()
                        .map(module -> module.view().get())
                        .orElse(null));
        if (view == null) {
            return null;
        }
        content.getChildren().setAll(view);
        navButtons.values().forEach(button -> button.getStyleClass().remove("active"));
        navButtons.get(id).getStyleClass().add("active");
        return view;
    }
}
