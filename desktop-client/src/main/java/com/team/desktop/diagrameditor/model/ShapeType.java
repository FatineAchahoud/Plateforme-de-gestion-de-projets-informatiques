package com.team.desktop.diagrameditor.model;

/**
 * Les types de formes qu'on peut poser sur un diagramme de classes.
 */
public enum ShapeType {

    CLASS("Classe"),
    INTERFACE("Interface"),
    ABSTRACT_CLASS("Classe abstraite"),
    ENUMERATION("Énumération"),
    PACKAGE("Package"),
    NOTE("Note");

    private final String label;

    ShapeType(String label) {
        this.label = label;
    }

    public String getLabel() {
        return label;
    }
}
