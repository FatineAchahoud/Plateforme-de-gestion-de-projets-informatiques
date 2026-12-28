package com.team.desktop.task;

import javafx.application.Application;

/* Classe de lancement séparée : évite l'erreur « JavaFX runtime components are missing » */
public class TaskDemoLauncher {
    public static void main(String[] args) {
        Application.launch(TaskDemoApp.class, args);
    }
}