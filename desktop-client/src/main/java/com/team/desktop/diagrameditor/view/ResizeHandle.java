package com.team.desktop.diagrameditor.view;

import javafx.scene.Cursor;

public enum ResizeHandle {

    NORTH_WEST(0, 0, Cursor.NW_RESIZE),
    NORTH(0.5, 0, Cursor.N_RESIZE),
    NORTH_EAST(1, 0, Cursor.NE_RESIZE),
    EAST(1, 0.5, Cursor.E_RESIZE),
    SOUTH_EAST(1, 1, Cursor.SE_RESIZE),
    SOUTH(0.5, 1, Cursor.S_RESIZE),
    SOUTH_WEST(0, 1, Cursor.SW_RESIZE),
    WEST(0, 0.5, Cursor.W_RESIZE);

    private final double relativeX;
    private final double relativeY;
    private final Cursor cursor;

    ResizeHandle(double relativeX, double relativeY, Cursor cursor) {
        this.relativeX = relativeX;
        this.relativeY = relativeY;
        this.cursor = cursor;
    }

    public double getRelativeX() { return relativeX; }
    public double getRelativeY() { return relativeY; }
    public Cursor getCursor() { return cursor; }

    public boolean movesLeft() { return relativeX == 0; }
    public boolean movesRight() { return relativeX == 1; }
    public boolean movesTop() { return relativeY == 0; }
    public boolean movesBottom() { return relativeY == 1; }
}