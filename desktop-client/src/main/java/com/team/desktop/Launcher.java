package com.team.desktop;

import javafx.application.Application;

/* Point d'entrée à lancer depuis IntelliJ (évite l'erreur "JavaFX runtime components are missing") */
public class Launcher {

    public static void main(String[] args) {
        Application.launch(DesktopApplication.class, args);
    }
}