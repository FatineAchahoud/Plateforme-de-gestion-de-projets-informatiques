package com.team.desktop.diagrameditor.model;

public enum ShapeType {

    CLASS("Classe", "Classe", 160, 100, 100, 60, false),
    INTERFACE("Interface", "Interface", 160, 100, 100, 60, false),
    ABSTRACT_CLASS("Classe abstraite", "ClasseAbstraite", 160, 100, 100, 60, false),
    ENUMERATION("Énumération", "Enumeration", 160, 100, 100, 60, false),
    PACKAGE("Package", "Package", 240, 160, 120, 80, true),
    NOTE("Note", "Note", 160, 80, 60, 40, false),

    ACTOR("Acteur", "Acteur", 80, 100, 60, 80, false),
    USE_CASE("Cas d'utilisation", "Cas d'utilisation", 160, 80, 100, 40, false),
    SYSTEM_BOUNDARY("Système", "Système", 320, 400, 160, 120, true),

    INITIAL_NODE("Début", "", 20, 20, 20, 20, false),
    ACTION("Action", "Action", 140, 60, 80, 40, false),
    DECISION("Décision", "", 40, 40, 40, 40, false),
    FORK("Fourche", "", 120, 10, 40, 10, false),
    FINAL_NODE("Fin", "", 20, 20, 20, 20, false),
    SWIMLANE("Couloir", "Couloir", 240, 480, 120, 120, true),

    LIFELINE("Ligne de vie", ":Objet", 120, 400, 80, 120, true),
    ACTOR_LIFELINE("Acteur", "Acteur", 120, 400, 80, 160, true),
    ACTIVATION("Activation", "", 20, 80, 20, 20, false),
    FRAGMENT("Fragment", "loop", 320, 160, 120, 60, true);

    private final String label;
    private final String defaultName;
    private final double defaultWidth;
    private final double defaultHeight;
    private final double minWidth;
    private final double minHeight;
    private final boolean container;

    ShapeType(String label, String defaultName, double defaultWidth, double defaultHeight,
              double minWidth, double minHeight, boolean container) {
        this.label = label;
        this.defaultName = defaultName;
        this.defaultWidth = defaultWidth;
        this.defaultHeight = defaultHeight;
        this.minWidth = minWidth;
        this.minHeight = minHeight;
        this.container = container;
    }

    public String getLabel() { return label; }
    public String getDefaultName() { return defaultName; }
    public double getDefaultWidth() { return defaultWidth; }
    public double getDefaultHeight() { return defaultHeight; }
    public double getMinWidth() { return minWidth; }
    public double getMinHeight() { return minHeight; }
    public boolean isContainer() { return container; }

    public boolean isClassifier() {
        return this == CLASS || this == INTERFACE || this == ABSTRACT_CLASS || this == ENUMERATION;
    }

    public boolean hasMethods() {
        return this == CLASS || this == INTERFACE || this == ABSTRACT_CLASS;
    }

    public boolean hasName() {
        return !defaultName.isEmpty();
    }

    public boolean hasMultiLineName() {
        return this == NOTE || this == ACTION || this == USE_CASE;
    }

    public boolean isLifeline() {
        return this == LIFELINE || this == ACTOR_LIFELINE;
    }

    public boolean acceptsMessages() {
        return isLifeline() || this == ACTIVATION;
    }
}
