package com.team.desktop.diagrameditor.model;

public enum LinkEnd {

    NONE(0),
    OPEN_ARROW(0),
    FILLED_ARROW(12),
    TRIANGLE(14),
    DIAMOND(24),
    FILLED_DIAMOND(24);

    private final double length;

    LinkEnd(double length) {
        this.length = length;
    }

    public double getLength() {
        return length;
    }
}
