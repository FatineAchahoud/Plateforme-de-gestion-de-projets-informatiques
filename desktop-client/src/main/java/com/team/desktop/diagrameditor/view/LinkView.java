package com.team.desktop.diagrameditor.view;

import com.team.desktop.diagrameditor.model.DiagramElement;
import com.team.desktop.diagrameditor.model.DiagramLink;
import javafx.geometry.Point2D;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.Shape;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Translate;

public class LinkView extends Group {

    private static final double STROKE_WIDTH = 1.5;
    private static final double ARROW_LENGTH = 12;
    private static final double ARROW_HALF = 7;
    private static final double TRIANGLE_LENGTH = 14;
    private static final double TRIANGLE_HALF = 8;
    private static final double DIAMOND_LENGTH = 24;
    private static final double DIAMOND_HALF = 7;
    private static final double LOOP_SIZE = 30;

    private final DiagramLink link;
    private final DiagramElement source;
    private final DiagramElement target;

    public LinkView(DiagramLink link, DiagramElement source, DiagramElement target) {
        this.link = link;
        this.source = source;
        this.target = target;
        update();
    }

    public DiagramLink getLink() {
        return link;
    }

    public void update() {
        getChildren().clear();
        if (link.isReflexive()) {
            drawLoop();
        } else {
            drawStraight();
        }
    }

    private void drawStraight() {
        Point2D start = borderPoint(source, center(target));
        Point2D end = borderPoint(target, center(source));

        double angle = Math.atan2(end.getY() - start.getY(), end.getX() - start.getX());
        double back = decorationLength();

        Polyline line = new Polyline(
                start.getX(), start.getY(),
                end.getX() - Math.cos(angle) * back, end.getY() - Math.sin(angle) * back);
        styleLine(line);
        getChildren().add(line);

        addDecoration(end, Math.toDegrees(angle));
    }

    private void drawLoop() {
        double right = source.getX() + source.getWidth();
        double top = source.getY();

        Polyline line = new Polyline(
                right - LOOP_SIZE, top,
                right - LOOP_SIZE, top - LOOP_SIZE,
                right + LOOP_SIZE, top - LOOP_SIZE,
                right + LOOP_SIZE, top + LOOP_SIZE,
                right + decorationLength(), top + LOOP_SIZE);
        styleLine(line);
        getChildren().add(line);

        addDecoration(new Point2D(right, top + LOOP_SIZE), 180);
    }

    private void styleLine(Polyline line) {
        line.setFill(null);
        line.setStroke(DiagramStyle.OUTLINE);
        line.setStrokeWidth(STROKE_WIDTH);
        if (isDashed()) {
            line.getStrokeDashArray().addAll(7.0, 5.0);
        }
    }

    private boolean isDashed() {
        return switch (link.getType()) {
            case IMPLEMENTATION, DEPENDENCY, NOTE_LINK -> true;
            case ASSOCIATION, INHERITANCE, AGGREGATION, COMPOSITION -> false;
        };
    }

    private double decorationLength() {
        return switch (link.getType()) {
            case ASSOCIATION, DEPENDENCY, NOTE_LINK -> 0;
            case INHERITANCE, IMPLEMENTATION -> TRIANGLE_LENGTH;
            case AGGREGATION, COMPOSITION -> DIAMOND_LENGTH;
        };
    }

    private void addDecoration(Point2D tip, double angleDegrees) {
        Node decoration = switch (link.getType()) {
            case ASSOCIATION, DEPENDENCY -> openArrow();
            case INHERITANCE, IMPLEMENTATION -> triangle();
            case AGGREGATION -> diamond(false);
            case COMPOSITION -> diamond(true);
            case NOTE_LINK -> null;
        };
        if (decoration == null) {
            return;
        }
        decoration.getTransforms().addAll(new Translate(tip.getX(), tip.getY()), new Rotate(angleDegrees));
        getChildren().add(decoration);
    }

    private Node openArrow() {
        Polyline arrow = new Polyline(
                -ARROW_LENGTH, -ARROW_HALF,
                0, 0,
                -ARROW_LENGTH, ARROW_HALF);
        arrow.setFill(null);
        return outline(arrow);
    }

    private Node triangle() {
        Polygon triangle = new Polygon(
                0, 0,
                -TRIANGLE_LENGTH, -TRIANGLE_HALF,
                -TRIANGLE_LENGTH, TRIANGLE_HALF);
        triangle.setFill(DiagramStyle.PAPER);
        return outline(triangle);
    }

    private Node diamond(boolean filled) {
        Polygon diamond = new Polygon(
                0, 0,
                -DIAMOND_LENGTH / 2, -DIAMOND_HALF,
                -DIAMOND_LENGTH, 0,
                -DIAMOND_LENGTH / 2, DIAMOND_HALF);
        diamond.setFill(filled ? DiagramStyle.INK : DiagramStyle.PAPER);
        return outline(diamond);
    }

    private Shape outline(Shape shape) {
        shape.setStroke(DiagramStyle.OUTLINE);
        shape.setStrokeWidth(STROKE_WIDTH);
        return shape;
    }

    private static Point2D center(DiagramElement element) {
        return new Point2D(element.getX() + element.getWidth() / 2, element.getY() + element.getHeight() / 2);
    }

    private static Point2D borderPoint(DiagramElement element, Point2D toward) {
        Point2D center = center(element);
        double dx = toward.getX() - center.getX();
        double dy = toward.getY() - center.getY();
        if (dx == 0 && dy == 0) {
            return center;
        }
        double scaleX = dx == 0 ? Double.MAX_VALUE : (element.getWidth() / 2) / Math.abs(dx);
        double scaleY = dy == 0 ? Double.MAX_VALUE : (element.getHeight() / 2) / Math.abs(dy);
        double scale = Math.min(scaleX, scaleY);
        return new Point2D(center.getX() + dx * scale, center.getY() + dy * scale);
    }
}