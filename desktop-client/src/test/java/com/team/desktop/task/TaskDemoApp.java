package com.team.desktop.task;

import com.team.desktop.github.IntegrationApi;

import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.StackPane;
import javafx.stage.Stage;

public class TaskDemoApp extends Application {

    @Override
    public void start(Stage stage) {
        long userId = Long.parseLong(System.getenv().getOrDefault("DEMO_USER_ID", "1"));
        IntegrationApi api = new TaskDirectApi("http://localhost:8083", "http://localhost:8082", userId);

        StackPane root = new StackPane(new TasksPage(api, userId));
        root.getStyleClass().add("workspace");
        Scene scene = new Scene(root, 1240, 780);
        scene.getStylesheets().add(getClass().getResource("/com/team/desktop/tesserae.css").toExternalForm());

        stage.setTitle("Tesserae : Tâches (démo directe)");
        stage.setScene(scene);
        stage.show();
    }
}