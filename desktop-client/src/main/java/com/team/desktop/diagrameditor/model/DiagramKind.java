package com.team.desktop.diagrameditor.model;

import java.util.List;

public enum DiagramKind {

    CLASS("Diagramme de classes",
            List.of(ShapeType.CLASS, ShapeType.INTERFACE, ShapeType.ABSTRACT_CLASS, ShapeType.ENUMERATION,
                    ShapeType.PACKAGE, ShapeType.NOTE),
            List.of(LinkType.ASSOCIATION, LinkType.INHERITANCE, LinkType.IMPLEMENTATION, LinkType.DEPENDENCY,
                    LinkType.AGGREGATION, LinkType.COMPOSITION, LinkType.NOTE_LINK)),

    USE_CASE("Diagramme de cas d'utilisation",
            List.of(ShapeType.ACTOR, ShapeType.USE_CASE, ShapeType.SYSTEM_BOUNDARY, ShapeType.NOTE),
            List.of(LinkType.LINE, LinkType.INCLUDE, LinkType.EXTEND, LinkType.GENERALIZATION, LinkType.NOTE_LINK)),

    ACTIVITY("Diagramme d'activité",
            List.of(ShapeType.INITIAL_NODE, ShapeType.ACTION, ShapeType.DECISION, ShapeType.FORK,
                    ShapeType.FINAL_NODE, ShapeType.SWIMLANE, ShapeType.NOTE),
            List.of(LinkType.FLOW, LinkType.NOTE_LINK)),

    SEQUENCE("Diagramme de séquence",
            List.of(ShapeType.LIFELINE, ShapeType.ACTOR_LIFELINE, ShapeType.ACTIVATION, ShapeType.FRAGMENT,
                    ShapeType.NOTE),
            List.of(LinkType.SYNC_MESSAGE, LinkType.ASYNC_MESSAGE, LinkType.REPLY_MESSAGE, LinkType.NOTE_LINK));

    private final String label;
    private final List<ShapeType> shapeTypes;
    private final List<LinkType> linkTypes;

    DiagramKind(String label, List<ShapeType> shapeTypes, List<LinkType> linkTypes) {
        this.label = label;
        this.shapeTypes = shapeTypes;
        this.linkTypes = linkTypes;
    }

    public String getLabel() {
        return label;
    }

    public List<ShapeType> getShapeTypes() {
        return shapeTypes;
    }

    public List<LinkType> getLinkTypes() {
        return linkTypes;
    }
}
