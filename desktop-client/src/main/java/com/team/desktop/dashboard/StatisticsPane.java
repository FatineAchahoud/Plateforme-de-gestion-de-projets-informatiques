package com.team.desktop.dashboard;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import com.team.desktop.dashboard.DashboardModels.MemberTaskStats;
import com.team.desktop.dashboard.DashboardModels.Overview;
import com.team.desktop.dashboard.DashboardModels.ProjectDashboard;
import com.team.desktop.dashboard.DashboardModels.ProjectProgress;
import com.team.desktop.dashboard.DashboardModels.TaskCounts;
import com.team.desktop.github.ApiException;
import com.team.desktop.github.FxAsync;
import com.team.desktop.github.IntegrationApi;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.chart.BarChart;
import javafx.scene.chart.CategoryAxis;
import javafx.scene.chart.NumberAxis;
import javafx.scene.chart.PieChart;
import javafx.scene.chart.StackedBarChart;
import javafx.scene.chart.XYChart;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.ProgressBar;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/*
 * Onglet "Statistiques" : vue globale (tous mes projets) ou vue d'un projet.
 * Cartes de chiffres, barre de progression, camembert des tâches par statut, barres par membre (ADMIN)
 * et barres des problèmes par priorité. Tout vient de dashboard-service (port 8084).
 * États gérés : chargement, service arrêté, aucune donnée, tâches indisponibles, données de démonstration.
 */
public class StatisticsPane extends VBox {

    /* Premier choix de la liste : la vue globale (id null) */
    private static final ProjectSummary GLOBAL = new ProjectSummary(null, "Tous mes projets — vue globale", null, null);

    private static final Map<String, String> TASK_STATUS_LABELS = new LinkedHashMap<>();
    private static final Map<String, String> PRIORITY_LABELS = new LinkedHashMap<>();
    private static final Map<String, String> PROJECT_STATUS_LABELS = new LinkedHashMap<>();

    static {
        TASK_STATUS_LABELS.put("TO_DO", "À faire");
        TASK_STATUS_LABELS.put("IN_PROGRESS", "En cours");
        TASK_STATUS_LABELS.put("IN_REVIEW", "En revue");
        TASK_STATUS_LABELS.put("DONE", "Terminées");
        PRIORITY_LABELS.put("LOW", "Basse");
        PRIORITY_LABELS.put("MEDIUM", "Moyenne");
        PRIORITY_LABELS.put("HIGH", "Haute");
        PRIORITY_LABELS.put("CRITICAL", "Critique");
        PROJECT_STATUS_LABELS.put("PLANNING", "Planification");
        PROJECT_STATUS_LABELS.put("IN_PROGRESS", "En cours");
        PROJECT_STATUS_LABELS.put("ON_HOLD", "En pause");
        PROJECT_STATUS_LABELS.put("COMPLETED", "Terminé");
        PROJECT_STATUS_LABELS.put("ARCHIVED", "Archivé");
    }

    private final IntegrationApi dashboardApi;

    private final ComboBox<ProjectSummary> viewBox = new ComboBox<>();
    private final Label roleBadge = new Label();
    private final Label demoBadge = new Label("Données de démonstration");
    private final ProgressIndicator spinner = new ProgressIndicator();
    private final Label statusLabel = new Label();
    private final VBox notices = new VBox(4);
    private final VBox results = new VBox(20);
    private int loadRequest;   /* numéro du dernier chargement : les réponses plus anciennes sont ignorées */

    public StatisticsPane(IntegrationApi dashboardApi) {
        this.dashboardApi = dashboardApi;
        setSpacing(14);

        Label viewLabel = new Label("Afficher");
        viewLabel.getStyleClass().add("field-label");
        viewBox.setPrefWidth(320);
        viewBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(ProjectSummary project) {
                return project == null ? "" : project.name();
            }

            @Override
            public ProjectSummary fromString(String text) {
                return null;
            }
        });
        viewBox.getItems().setAll(GLOBAL);
        roleBadge.getStyleClass().add("badge");
        demoBadge.getStyleClass().addAll("badge", "demo-badge");
        spinner.setPrefSize(22, 22);

        HBox header = new HBox(12, viewLabel, viewBox, roleBadge, demoBadge, spinner);
        header.setAlignment(Pos.CENTER_LEFT);
        statusLabel.getStyleClass().add("status");
        statusLabel.setWrapText(true);

        getChildren().addAll(header, statusLabel, notices, results);
        viewBox.valueProperty().addListener((obs, old, value) -> load());
        show(roleBadge, false);
        show(demoBadge, false);
        show(spinner, false);
    }

    /* Appelé par DashboardPage avec les projets de l'utilisateur (garde la vue choisie si possible) */
    public void setProjects(List<ProjectSummary> projects) {
        ProjectSummary previous = viewBox.getValue();
        List<ProjectSummary> items = new ArrayList<>();
        items.add(GLOBAL);
        items.addAll(projects);
        viewBox.getItems().setAll(items);
        ProjectSummary toSelect = items.stream()
                .filter(item -> previous != null && previous.id() != null && previous.id().equals(item.id()))
                .findFirst()
                .orElse(GLOBAL);
        viewBox.setValue(null);   /* force le rechargement */
        viewBox.setValue(toSelect);
    }

    public void showProjectsError(ApiException error) {
        loadRequest++;
        viewBox.getItems().setAll(GLOBAL);
        results.getChildren().clear();
        notices.getChildren().clear();
        showError("Impossible de lire tes projets : " + error.getMessage());
    }

    /* ---------- Chargement ---------- */

    private void load() {
        ProjectSummary selection = viewBox.getValue();
        if (selection == null) {
            return;
        }
        int request = ++loadRequest;
        results.getChildren().clear();
        notices.getChildren().clear();
        show(demoBadge, false);
        show(spinner, true);
        setInfo("Chargement des statistiques...");

        if (selection.id() == null) {
            show(roleBadge, false);
            FxAsync.run(() -> dashboardApi.get("/api/dashboard/overview", Overview.class),
                    overview -> {
                        if (request == loadRequest) {
                            showOverview(overview);
                        }
                    },
                    error -> {
                        if (request == loadRequest) {
                            showLoadError(error);
                        }
                    });
        } else {
            roleBadge.setText(selection.isAdmin() ? "Administrateur" : "Membre");
            roleBadge.getStyleClass().removeAll("ok", "off");
            roleBadge.getStyleClass().add(selection.isAdmin() ? "ok" : "off");
            show(roleBadge, true);
            FxAsync.run(() -> dashboardApi.get("/api/dashboard/projects/" + selection.id(), ProjectDashboard.class),
                    dashboard -> {
                        if (request == loadRequest) {
                            showProject(dashboard);
                        }
                    },
                    error -> {
                        if (request == loadRequest) {
                            showLoadError(error);
                        }
                    });
        }
    }

    private void showLoadError(ApiException error) {
        show(spinner, false);
        if (error.getStatus() == 0) {
            showError(error.getMessage() + " Lance dashboard-service pour voir les statistiques.");
        } else {
            showError("Erreur : " + error.getMessage());
        }
    }

    /* ---------- Vue d'un projet ---------- */

    private void showProject(ProjectDashboard data) {
        show(spinner, false);
        setInfo(data.projectName() + " · " + PROJECT_STATUS_LABELS.getOrDefault(data.projectStatus(), data.projectStatus())
                + " · " + data.memberCount() + " membre(s)");
        showAvailability(data.tasksAvailable(), data.demo(), data.issuesAvailable(), data.tasks(), data.warnings());

        boolean taskData = data.tasksAvailable() || data.demo();
        TaskCounts tasks = data.tasks();

        FlowPane cards = new FlowPane(14, 14);
        cards.getChildren().addAll(
                statCard("Tâches", taskData ? tasks.total() : null, null),
                statCard("Terminées", taskData ? tasks.done() : null, "stat-done"),
                statCard("En cours", taskData ? tasks.inProgress() : null, "stat-progress"),
                statCard("Non commencées", taskData ? tasks.notStarted() : null, null),
                statCard("En retard", taskData ? tasks.overdue() : null, "stat-late"),
                statCard("Problèmes ouverts", data.issuesAvailable() ? data.openIssues() : null, "stat-issues"));
        results.getChildren().add(cards);

        if (taskData) {
            results.getChildren().add(progressRow("Progression du projet", tasks.progressPercent()));
            TaskCounts mine = data.myTasks();
            if (mine != null) {
                Label myLine = new Label("Mes tâches : " + mine.total() + " · " + mine.done() + " terminée(s) · "
                        + mine.overdue() + " en retard · " + mine.progressPercent() + " %");
                myLine.getStyleClass().add("my-tasks");
                results.getChildren().add(myLine);
            }
        }

        FlowPane charts = new FlowPane(18, 18);
        if (taskData && tasks.total() > 0) {
            charts.getChildren().add(tasksByStatusChart(tasks));
        }
        if (data.tasksPerMember() != null && taskData && tasks.total() > 0 && !data.tasksPerMember().isEmpty()) {
            charts.getChildren().add(memberChart("Tâches par membre", data.tasksPerMember()));
        }
        if (data.issuesAvailable() && data.totalIssues() > 0) {
            charts.getChildren().add(issuesByPriorityChart(data.issuesByPriority()));
        }
        if (charts.getChildren().isEmpty()) {
            results.getChildren().add(emptyMessage(taskData
                    ? "Aucune tâche ni aucun problème dans ce projet pour l'instant : les graphiques apparaîtront ici."
                    : "Pas de graphique de tâches tant que task-service ne répond pas."));
        } else {
            results.getChildren().add(charts);
        }
        if (data.tasksPerMember() == null && taskData) {
            Label hint = new Label("Le détail par membre est réservé aux administrateurs du projet.");
            hint.getStyleClass().add("muted");
            results.getChildren().add(hint);
        }
    }

    /* ---------- Vue globale ---------- */

    private void showOverview(Overview data) {
        show(spinner, false);
        if (data.totalProjects() == 0) {
            setInfo("Tu n'es membre d'aucun projet pour l'instant.");
            results.getChildren().add(emptyMessage("Crée ou rejoins un projet pour voir des statistiques."));
            return;
        }
        setInfo("Vue globale sur tes " + data.totalProjects() + " projet(s).");
        showAvailability(data.tasksAvailable(), data.demo(), data.issuesAvailable(), data.tasks(), data.warnings());

        boolean taskData = data.tasksAvailable() || data.demo();
        TaskCounts tasks = data.tasks();

        FlowPane cards = new FlowPane(14, 14);
        cards.getChildren().addAll(
                statCard("Projets", data.totalProjects(), null),
                statCard("Projets en cours", data.inProgressProjects(), "stat-progress"),
                statCard("Projets terminés", data.completedProjects(), "stat-done"),
                statCard("Tâches", taskData ? tasks.total() : null, null),
                statCard("Tâches en retard", taskData ? tasks.overdue() : null, "stat-late"),
                statCard("Problèmes ouverts", data.issuesAvailable() ? data.openIssues() : null, "stat-issues"));
        results.getChildren().add(cards);

        if (taskData) {
            results.getChildren().add(progressRow("Progression globale", tasks.progressPercent()));
            TaskCounts mine = data.myTasks();
            Label myLine = new Label("Mon activité : " + mine.total() + " tâche(s) assignée(s) · " + mine.done()
                    + " terminée(s) · " + mine.inProgress() + " en cours · " + mine.overdue() + " en retard");
            myLine.getStyleClass().add("my-tasks");
            results.getChildren().add(myLine);
        }

        FlowPane charts = new FlowPane(18, 18);
        if (taskData && tasks.total() > 0) {
            charts.getChildren().add(tasksByStatusChart(tasks));
            charts.getChildren().add(projectProgressChart(data.projects()));
        }
        if (taskData && tasks.total() > 0 && data.memberActivity() != null && !data.memberActivity().isEmpty()) {
            charts.getChildren().add(memberChart("Activité des membres (projets où tu es admin)", data.memberActivity()));
        }
        charts.getChildren().add(projectStatusChart(data.projectsByStatus()));
        results.getChildren().add(charts);
    }

    /* ---------- États ---------- */

    private void showAvailability(boolean tasksAvailable, boolean demo, boolean issuesAvailable, TaskCounts tasks,
                                  List<String> warnings) {
        show(demoBadge, demo);
        if (demo) {
            notices.getChildren().add(notice("Données de démonstration : task-service ne répond pas, les tâches affichées "
                    + "sont fictives et ne doivent pas être prises pour des données réelles.", "notice-demo"));
        } else if (!tasksAvailable) {
            notices.getChildren().add(notice("Tâches indisponibles : task-service ne répond pas. "
                    + "Les autres chiffres (projets, problèmes) restent à jour.", "notice-warning"));
        }
        if (!issuesAvailable) {
            notices.getChildren().add(notice("Problèmes indisponibles : issue-service ne répond pas.", "notice-warning"));
        }
        if (tasks != null && tasks.unknown() > 0) {
            notices.getChildren().add(notice(tasks.unknown() + " tâche(s) ont un statut inconnu ("
                    + String.join(", ", tasks.unknownStatuses()) + ") : comptées dans le total seulement.", "notice-warning"));
        }
        if (warnings != null && !warnings.isEmpty()) {
            Label details = new Label("Détail : " + String.join(" · ", warnings));
            details.getStyleClass().add("muted");
            details.setWrapText(true);
            notices.getChildren().add(details);
        }
    }

    /* ---------- Composants ---------- */

    /* Une carte "nombre + libellé" ; value null = donnée indisponible ("—") */
    private static VBox statCard(String label, Long value, String accentClass) {
        Label number = new Label(value == null ? "—" : String.valueOf(value));
        number.getStyleClass().add("stat-value");
        Label caption = new Label(label);
        caption.getStyleClass().add("stat-label");
        Region tessera = new Region();   /* la petite pièce de couleur */
        tessera.getStyleClass().add("stat-tessera");
        tessera.setRotate(-6);
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox line = new HBox(number, spacer, tessera);
        line.setAlignment(Pos.CENTER_LEFT);
        VBox card = new VBox(4, line, caption);
        card.getStyleClass().add("stat-card");
        if (accentClass != null) {
            card.getStyleClass().add(accentClass);
        }
        return card;
    }

    private static VBox statCard(String label, long value, String accentClass) {
        return statCard(label, Long.valueOf(value), accentClass);
    }

    private static Node progressRow(String title, int percent) {
        Label label = new Label(title);
        label.getStyleClass().add("field-label");
        ProgressBar bar = new ProgressBar(percent / 100.0);
        bar.setMaxWidth(Double.MAX_VALUE);
        bar.getStyleClass().add("project-progress");
        HBox.setHgrow(bar, Priority.ALWAYS);
        Label value = new Label(percent + " %");
        value.getStyleClass().add("progress-value");
        HBox row = new HBox(14, label, bar, value);
        row.setAlignment(Pos.CENTER_LEFT);
        row.setMaxWidth(760);
        return row;
    }

    private static Node tasksByStatusChart(TaskCounts tasks) {
        return chartCard("Tâches par statut", statusPie(tasks.byStatus(), TASK_STATUS_LABELS));
    }

    /* Barres empilées : terminées / en cours / non commencées, pour chaque membre */
    private static Node memberChart(String title, List<MemberTaskStats> members) {
        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = countAxis("Tâches", members.stream()
                .mapToLong(member -> member.done() + member.inProgress() + member.notStarted()).max().orElse(0));
        StackedBarChart<String, Number> chart = new StackedBarChart<>(xAxis, yAxis);
        chart.setCategoryGap(categoryGap(members.size()));
        XYChart.Series<String, Number> done = new XYChart.Series<>();
        done.setName("Terminées");
        XYChart.Series<String, Number> progress = new XYChart.Series<>();
        progress.setName("En cours");
        XYChart.Series<String, Number> todo = new XYChart.Series<>();
        todo.setName("Non commencées");
        for (MemberTaskStats member : members) {
            String name = shorten(member.label());
            done.getData().add(new XYChart.Data<>(name, member.done()));
            progress.getData().add(new XYChart.Data<>(name, member.inProgress()));
            todo.getData().add(new XYChart.Data<>(name, member.notStarted()));
        }
        chart.getData().add(done);
        chart.getData().add(progress);
        chart.getData().add(todo);
        return chartCard(title, chart);
    }

    private static Node issuesByPriorityChart(Map<String, Long> byPriority) {
        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = countAxis("Problèmes", byPriority.values().stream()
                .mapToLong(count -> count == null ? 0 : count).max().orElse(0));
        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setCategoryGap(categoryGap(PRIORITY_LABELS.size()));
        chart.setLegendVisible(false);
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        PRIORITY_LABELS.forEach((priority, label) ->
                series.getData().add(new XYChart.Data<>(label, byPriority.getOrDefault(priority, 0L))));
        chart.getData().add(series);
        int index = 0;
        for (String priority : PRIORITY_LABELS.keySet()) {
            series.getData().get(index++).getNode().getStyleClass().add("piece-" + priority);
        }
        return chartCard("Problèmes par priorité", chart);
    }

    private static Node projectProgressChart(List<ProjectProgress> projects) {
        CategoryAxis xAxis = new CategoryAxis();
        NumberAxis yAxis = new NumberAxis(0, 100, 20);
        yAxis.setLabel("%");
        yAxis.setMinorTickVisible(false);
        BarChart<String, Number> chart = new BarChart<>(xAxis, yAxis);
        chart.setCategoryGap(categoryGap(projects.size()));
        chart.setLegendVisible(false);
        XYChart.Series<String, Number> series = new XYChart.Series<>();
        for (ProjectProgress project : projects) {
            series.getData().add(new XYChart.Data<>(shorten(project.name()), project.progressPercent()));
        }
        chart.getData().add(series);
        return chartCard("Progression par projet", chart);
    }

    private static Node projectStatusChart(Map<String, Long> byStatus) {
        return chartCard("Projets par statut", statusPie(byStatus, PROJECT_STATUS_LABELS));
    }

    /* Un camembert où chaque part a la couleur de son statut (dashboard.css : .piece-DONE, .piece-IN_PROGRESS...) */
    private static PieChart statusPie(Map<String, Long> byStatus, Map<String, String> labels) {
        PieChart chart = new PieChart();
        chart.setLegendVisible(false);   /* chaque part porte déjà son nom */
        List<String> statuses = new ArrayList<>();
        byStatus.forEach((status, count) -> {
            if (count != null && count > 0) {
                statuses.add(status);
                chart.getData().add(new PieChart.Data(
                        labels.getOrDefault(status, status + " (inconnu)") + " (" + count + ")", count));
            }
        });
        /* À la fin seulement : à chaque ajout, JavaFX remet à zéro les classes de style des parts */
        for (int i = 0; i < statuses.size(); i++) {
            chart.getData().get(i).getNode().getStyleClass().add("piece-" + statuses.get(i));
        }
        if (statuses.size() == 1) {
            chart.getStyleClass().add("one-piece");   /* pas de joint quand il n'y a qu'une pièce */
        }
        return chart;
    }

    /* Un axe qui compte des choses entières : jamais 0,5 tâche */
    private static NumberAxis countAxis(String label, long max) {
        long step = Math.max(1, (max + 4) / 5);
        NumberAxis axis = new NumberAxis(0, step * Math.max(1, (max + step - 1) / step), step);
        axis.setLabel(label);
        axis.setMinorTickVisible(false);
        return axis;
    }

    /* Garde des barres fines, même quand il n'y en a qu'une ou deux */
    private static double categoryGap(int bars) {
        return Math.max(12, 330.0 / Math.max(1, bars) - 54);
    }

    private static Node chartCard(String title, javafx.scene.chart.Chart chart) {
        chart.setAnimated(false);   /* pas d'animation : les données sont remplacées à chaque actualisation */
        chart.setPrefSize(430, 300);
        Label label = new Label(title);
        label.getStyleClass().add("chart-title");
        VBox card = new VBox(6, label, chart);
        card.getStyleClass().add("chart-card");
        return card;
    }

    private static Node emptyMessage(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("muted");
        label.setWrapText(true);
        VBox box = new VBox(label);
        box.getStyleClass().add("empty-state");
        return box;
    }

    private static Label notice(String text, String styleClass) {
        Label label = new Label(text);
        label.setWrapText(true);
        label.getStyleClass().addAll("notice", styleClass);
        return label;
    }

    private static String shorten(String text) {
        if (text == null) {
            return "?";
        }
        return text.length() > 18 ? text.substring(0, 16) + "…" : text;
    }

    private void setInfo(String message) {
        statusLabel.getStyleClass().remove("error");
        statusLabel.setText(message);
    }

    private void showError(String message) {
        if (!statusLabel.getStyleClass().contains("error")) {
            statusLabel.getStyleClass().add("error");
        }
        statusLabel.setText(message);
    }

    private static void show(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
