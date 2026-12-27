package com.team.desktop;

import java.util.function.Supplier;

import javafx.scene.Node;

/* Un module de l'application (Projets, Tâches, GitHub...), avec son médaillon. view == null : "Bientôt" */
public record AppModule(String id, String name, String description, String emblem, Supplier<Node> view) {

    public boolean available() {
        return view != null;
    }
}
