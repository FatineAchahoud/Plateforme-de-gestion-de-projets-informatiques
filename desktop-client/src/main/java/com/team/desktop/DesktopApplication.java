package com.team.desktop;

import java.time.Instant;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.team.desktop.auth.AuthView;
import com.team.desktop.auth.GatewayApi;
import com.team.desktop.auth.ProfileApi;
import com.team.desktop.auth.ProfileView;
import com.team.desktop.auth.Session;
import com.team.desktop.auth.UserMenu;
import com.team.desktop.collaboration.CollaborationPage;
import com.team.desktop.dashboard.DashboardPage;
import com.team.desktop.github.GithubPage;
import com.team.desktop.project.ProjectsPage;
import com.team.desktop.ui.Assets;
import com.team.desktop.ui.TesseraTransition;
import com.team.desktop.task.TasksPage;

import com.team.desktop.diagrameditor.DiagramsPage;
import com.team.desktop.diagrameditor.api.DiagramApi;


import javafx.animation.FadeTransition;
import javafx.animation.KeyFrame;
import javafx.animation.Timeline;
import javafx.application.Application;
import javafx.application.Platform;
import javafx.scene.Node;
import javafx.scene.Scene;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.image.Image;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.geometry.Pos;
import javafx.scene.input.MouseEvent;
import javafx.stage.Stage;
import javafx.util.Duration;

public class DesktopApplication extends Application {

    private final String gatewayUrl = System.getenv().getOrDefault("GATEWAY_URL", "http://localhost:8080")
            .replaceAll("/+$", "");
    private final StackPane root = new StackPane();
    private StackPane content;
    private VBox sidebar;
    private BorderPane shell;
    private boolean diagramViewActive;
    private GatewayApi api;
    private UserMenu userMenu;
    private Session currentSession;
    private final Timeline expirationTimer = new Timeline();
    private final Map<String, Button> navButtons = new LinkedHashMap<>();
    private final Map<String, Node> views = new HashMap<>();
    private List<AppModule> modules;

    @Override
    public void start(Stage stage) {
        boolean classicFonts = Assets.loadFonts();

        SplashView splash = new SplashView();
        root.getChildren().add(splash);
        if (classicFonts) {
            root.getStyleClass().add("classic-fonts");
        }

        Scene scene = new Scene(root, 1240, 780);
        root.addEventFilter(MouseEvent.MOUSE_MOVED, event -> {
            if (!diagramViewActive || sidebar == null) {
                return;
            }
            if (event.getSceneX() <= 18) {
                sidebar.setVisible(true);
                sidebar.setMouseTransparent(false);
            } else if (event.getSceneX() > sidebar.getWidth() + 24) {
                sidebar.setVisible(false);
                sidebar.setMouseTransparent(true);
            }
        });
        scene.getStylesheets().add(getClass().getResource("/com/team/desktop/tesserae.css").toExternalForm());
        scene.getStylesheets().add(getClass().getResource("/com/team/desktop/auth/profile.css").toExternalForm());

        Image icon = Assets.image("icon-mark.png", 256);
        if (icon != null) {
            stage.getIcons().add(icon);
        }
        stage.setTitle("Tesserae");
        stage.setMinWidth(1000);
        stage.setMinHeight(660);
        stage.setScene(scene);
        stage.show();

        splash.setOnFinished(() -> {
            AuthView auth = new AuthView(gatewayUrl, this::showWorkspace);
            auth.setDisable(true);
            root.getChildren().add(0, auth);
            TesseraTransition.shatter(root, splash, () -> {
                auth.setDisable(false);
                auth.focusEmail();
            });
        });
        splash.play();
    }

    private void showWorkspace(Session session) {
        content = new StackPane();
        currentSession = session;
        api = new GatewayApi(gatewayUrl, session, () -> Platform.runLater(() -> expireSession(session)));
        Instant expiration = session.expiresAt();
        if (expiration != null) {
            if (!Instant.now().isBefore(expiration)) {
                expireSession(session);
                return;
            }
            expirationTimer.getKeyFrames().setAll(new KeyFrame(Duration.seconds(1), event -> {
                if (!Instant.now().isBefore(expiration)) {
                    expireSession(session);
                }
            }));
            expirationTimer.setCycleCount(Timeline.INDEFINITE);
            expirationTimer.play();
        }

        GithubPage githubView = new GithubPage(api, api, api, url -> getHostServices().showDocument(url));
        DashboardPage dashboardView = new DashboardPage(api, api, api);
        ProjectsPage projectsView = new ProjectsPage(api, api);
        TasksPage tasksView = new TasksPage(api, session.user().id());
        DiagramsPage diagramsView = new DiagramsPage(new DiagramApi(api, api));


        modules = List.of(
                new AppModule("dashboard", "Tableau de bord", "Statistiques, progression et problèmes",
                        "emblem-dashboard.png", () -> dashboardView),
                new AppModule("projects", "Projets", "Créer, organiser et suivre les projets",
                        "emblem-projects.png", () -> projectsView),
                new AppModule("tasks", "Tâches", "Le travail de chaque projet, pièce par pièce",
                        "emblem-tasks.png", () -> tasksView),
                new AppModule("diagrams", "Diagrammes", "Concevoir l'architecture visuellement",
                        "emblem-diagrams.png", () -> diagramsView),
                new AppModule("collaboration", "Collaboration", "Échanger avec l'équipe",
                        "emblem-collaboration.png", () -> new CollaborationPage(session, () -> expireSession(session))),
                new AppModule("github", "GitHub", "Compte, dépôts, commits et issues",
                        "emblem-github.png", () -> githubView));

        BorderPane workspace = new BorderPane(content);
        workspace.setTop(buildTopBar(session));
        workspace.getStyleClass().add("workspace");

        shell = new BorderPane(workspace);
        sidebar = buildSidebar();
        sidebar.setMinWidth(256);
        sidebar.setPrefWidth(256);
        sidebar.setMaxWidth(256);
        sidebar.setMaxHeight(Double.MAX_VALUE);
        shell.setLeft(sidebar);

        root.getChildren().setAll(shell);
        navigate("home");
        githubView.refresh();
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

    private HBox buildTopBar(Session session) {
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        userMenu = new UserMenu(session.user(), () -> navigate("profile"),
                () -> navigate("password"), () -> logout(false));

        HBox bar = new HBox(12, spacer, userMenu);
        bar.getStyleClass().add("topbar");
        return bar;
    }

    private void expireSession(Session session) {
        if (currentSession == session) {
            logout(true);
        }
    }

    private void logout(boolean expired) {
        expirationTimer.stop();
        expirationTimer.getKeyFrames().clear();
        if (userMenu != null) {
            userMenu.hide();
            userMenu = null;
        }
        currentSession = null;
        api.close();
        api = null;
        if (views.get("collaboration") instanceof CollaborationPage collaboration) {
            collaboration.logout();
        }
        views.clear();
        navButtons.clear();
        modules = List.of();
        content = null;
        diagramViewActive = false;
        sidebar = null;
        shell = null;
        AuthView auth = new AuthView(gatewayUrl, this::showWorkspace);
        if (expired) {
            auth.showSessionExpired();
        }
        root.getChildren().setAll(auth);
        auth.focusEmail();
    }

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
        Node view;
        if (id.equals("profile") || id.equals("password")) {
            view = new ProfileView(new ProfileApi(api), userMenu::setUser,
                    () -> navigate("profile"), () -> navigate("password"), id.equals("password"));
        } else {
            view = views.computeIfAbsent(id, key -> key.equals("home")
                    ? new HomeView(modules, this::navigate)
                    : modules.stream()
                            .filter(module -> module.id().equals(key) && module.available())
                            .findFirst()
                            .map(module -> module.view().get())
                            .orElse(null));
        }
        if (view == null) {
            return null;
        }
        content.getChildren().setAll(view);
        setDiagramNavigation(id.equals("diagrams"));
        navButtons.values().forEach(button -> button.getStyleClass().remove("active"));
        if (navButtons.containsKey(id)) {
            navButtons.get(id).getStyleClass().add("active");
        }
        return view;
    }

    private void setDiagramNavigation(boolean inDiagram) {
        if (diagramViewActive == inDiagram) {
            return;
        }
        if (inDiagram) {
            shell.setLeft(null);
            sidebar.setVisible(false);
            sidebar.setMouseTransparent(true);
            StackPane.setAlignment(sidebar, Pos.CENTER_LEFT);
            root.getChildren().add(sidebar);
        } else {
            root.getChildren().remove(sidebar);
            sidebar.setVisible(true);
            sidebar.setMouseTransparent(false);
            shell.setLeft(sidebar);
        }
        diagramViewActive = inDiagram;
    }
}
