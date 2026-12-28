package com.team.desktop.diagrameditor.view;

import com.team.desktop.diagrameditor.model.ShapeType;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.paint.Color;

public final class DiagramStyle {

    public static final Color PAPER = Color.web("#fffbf3");
    public static final Color SHEET = Color.web("#fbf6ec");
    public static final Color GRID = Color.web("#efe5d3");
    public static final Color GRID_MAJOR = Color.web("#e7dbc6");
    public static final Color PANEL = Color.rgb(255, 251, 243, 0.62);
    public static final Color INK = Color.web("#241d16");
    public static final Color MUTED = Color.web("#6b5e4e");
    public static final Color OUTLINE = Color.web("#4a3d30");
    public static final Color GROUT = Color.web("#d8cab3");
    public static final Color GOLD = Color.web("#c9a14a");
    public static final Color NOTE = Color.web("#f6ead0");
    public static final Color NOTE_FOLD = Color.web("#e6d2a8");

    public static final Color TERRACOTTA = Color.web("#a9532f");
    public static final Color OCHRE = Color.web("#c08a2e");
    public static final Color AEGEAN = Color.web("#2f5a7a");
    public static final Color OLIVE = Color.web("#5f6f36");

    public static final double STROKE_WIDTH = 1.3;

    private static final Color SHADOW = Color.rgb(36, 29, 22, 0.16);
    private static final Color HOVER_SHADOW = Color.rgb(36, 29, 22, 0.20);

    private DiagramStyle() {
    }

    public static Color accent(ShapeType type) {
        return switch (type) {
            case CLASS, ACTION, LIFELINE -> TERRACOTTA;
            case INTERFACE, USE_CASE, ACTIVATION -> AEGEAN;
            case ABSTRACT_CLASS, SWIMLANE, ACTOR, ACTOR_LIFELINE -> OLIVE;
            case ENUMERATION, NOTE, DECISION -> OCHRE;
            case PACKAGE, SYSTEM_BOUNDARY, FRAGMENT -> GOLD;
            case INITIAL_NODE, FINAL_NODE, FORK -> INK;
        };
    }

    public static Color tint(Color accent) {
        return PAPER.interpolate(accent, 0.16);
    }

    public static DropShadow shadow() {
        return new DropShadow(BlurType.GAUSSIAN, SHADOW, 14, 0, 0, 4);
    }

    public static DropShadow hoverShadow() {
        return new DropShadow(BlurType.GAUSSIAN, HOVER_SHADOW, 18, 0, 0, 5);
    }
}
