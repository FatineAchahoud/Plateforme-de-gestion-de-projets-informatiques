package com.team.desktop.diagrameditor.view;

import com.team.desktop.diagrameditor.model.ShapeType;

public enum TextZone {

    NAME,
    ATTRIBUTES,
    METHODS;

    public boolean isMultiLine(ShapeType type) {
        return this != NAME || type.hasMultiLineName();
    }
}
