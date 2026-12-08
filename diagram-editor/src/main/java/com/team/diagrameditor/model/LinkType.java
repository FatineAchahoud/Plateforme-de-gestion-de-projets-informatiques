package com.team.diagrameditor.model;

/**
 * Les types de liens qu'on peut tracer entre deux éléments d'un diagramme de classes.
 */
public enum LinkType {

    ASSOCIATION("Association"),
    INHERITANCE("Héritage"),
    IMPLEMENTATION("Implémentation"),
    DEPENDENCY("Dépendance"),
    AGGREGATION("Agrégation"),
    COMPOSITION("Composition"),
    NOTE_LINK("Lien de note");

    private final String label;

    LinkType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}