package com.team.desktop.diagrameditor.model;

public enum LinkType {

    ASSOCIATION("Association", false, LinkEnd.OPEN_ARROW, null, true, false, true),
    INHERITANCE("Héritage", false, LinkEnd.TRIANGLE, null, false, false, false),
    IMPLEMENTATION("Implémentation", true, LinkEnd.TRIANGLE, null, false, false, false),
    DEPENDENCY("Dépendance", true, LinkEnd.OPEN_ARROW, null, true, false, false),
    AGGREGATION("Agrégation", false, LinkEnd.DIAMOND, null, true, false, true),
    COMPOSITION("Composition", false, LinkEnd.FILLED_DIAMOND, null, true, false, true),
    NOTE_LINK("Lien de note", true, LinkEnd.NONE, null, false, false, false),

    LINE("Association", false, LinkEnd.NONE, null, false, false, false),
    INCLUDE("Inclusion", true, LinkEnd.OPEN_ARROW, "«include»", false, false, false),
    EXTEND("Extension", true, LinkEnd.OPEN_ARROW, "«extend»", false, false, false),
    GENERALIZATION("Généralisation", false, LinkEnd.TRIANGLE, null, false, false, false),

    FLOW("Flux", false, LinkEnd.OPEN_ARROW, null, true, false, false),

    SYNC_MESSAGE("Message synchrone", false, LinkEnd.FILLED_ARROW, null, true, true, false),
    ASYNC_MESSAGE("Message asynchrone", false, LinkEnd.OPEN_ARROW, null, true, true, false),
    REPLY_MESSAGE("Message de retour", true, LinkEnd.OPEN_ARROW, null, true, true, false);

    private final String label;
    private final boolean dashed;
    private final LinkEnd end;
    private final String stereotype;
    private final boolean reflexive;
    private final boolean message;
    private final boolean endLabels;

    LinkType(String label, boolean dashed, LinkEnd end, String stereotype,
             boolean reflexive, boolean message, boolean endLabels) {
        this.label = label;
        this.dashed = dashed;
        this.end = end;
        this.stereotype = stereotype;
        this.reflexive = reflexive;
        this.message = message;
        this.endLabels = endLabels;
    }

    public String getLabel() { return label; }
    public boolean isDashed() { return dashed; }
    public LinkEnd getEnd() { return end; }
    public String getStereotype() { return stereotype; }
    public boolean allowsReflexive() { return reflexive; }
    public boolean isMessage() { return message; }
    public boolean hasEndLabels() { return endLabels; }
}
