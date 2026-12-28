package com.team.desktop.diagrameditor.view;

import com.team.desktop.diagrameditor.model.DiagramElement;
import com.team.desktop.diagrameditor.model.DiagramLink;
import com.team.desktop.diagrameditor.model.LinkEnd;
import com.team.desktop.diagrameditor.model.LinkType;
import com.team.desktop.diagrameditor.model.ShapeType;
import javafx.geometry.Point2D;
import javafx.geometry.VPos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.Text;
import javafx.scene.transform.Rotate;
import javafx.scene.transform.Translate;

public class LinkView extends Group {

    private static final double STROKE_WIDTH = 1.5;
    private static final double SELECTED_STROKE_WIDTH = 2.2;
    private static final double HIT_WIDTH = 12;
    private static final double ARROW_LENGTH = 12;
    private static final double ARROW_HALF = 7;
    private static final double TRIANGLE_HALF = 8;
    private static final double DIAMOND_HALF = 7;
    private static final double LOOP_SIZE = 30;
    private static final double SELF_MESSAGE_WIDTH = 40;
    private static final double SELF_MESSAGE_HEIGHT = 24;
    private static final double LABEL_OFFSET = 12;
    private static final double END_LABEL_DISTANCE = 18;

    private static final Font NAME_FONT = Font.font("Georgia", 12);
    private static final Font STEREOTYPE_FONT = Font.font("Georgia", FontPosture.ITALIC, 12);
    private static final Font END_FONT = Font.font("Consolas", 11);
    private static final Color LABEL_BACKGROUND = Color.rgb(251, 246, 236, 0.9);

    private final DiagramLink link;
    private DiagramElement source;
    private DiagramElement target;
    private boolean selected;

    public LinkView(DiagramLink link, DiagramElement source, DiagramElement target) {
        this.link = link;
        this.source = source;
        this.target = target;
        update();
    }

    public DiagramLink getLink() {
        return link;
    }

    public boolean connects(String elementId) {
        return link.getSourceId().equals(elementId) || link.getTargetId().equals(elementId);
    }

    public boolean isSelected() {
        return selected;
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
        update();
    }

    public void setType(LinkType type) {
        link.setType(type);
        update();
    }

    public void reverse() {
        if (link.isReflexive()) {
            return;
        }
        String sourceId = link.getSourceId();
        link.setSourceId(link.getTargetId());
        link.setTargetId(sourceId);

        DiagramElement oldSource = source;
        source = target;
        target = oldSource;
        update();
    }

    public void update() {
        getChildren().clear();
        if (link.getType().isMessage()) {
            if (link.isReflexive()) {
                drawSelfMessage();
            } else {
                drawMessage();
            }
        } else if (link.isReflexive()) {
            drawLoop();
        } else {
            drawStraight();
        }
    }

    private void drawStraight() {
        Point2D start = borderPoint(source, center(target));
        Point2D end = borderPoint(target, center(source));

        double angle = Math.atan2(end.getY() - start.getY(), end.getX() - start.getX());
        double back = endLength();
        Point2D direction = new Point2D(Math.cos(angle), Math.sin(angle));

        addLine(start.getX(), start.getY(),
                end.getX() - direction.getX() * back, end.getY() - direction.getY() * back);
        addEnd(end, Math.toDegrees(angle));

        Point2D normal = new Point2D(direction.getY(), -direction.getX());
        if (normal.getY() > 0 || (normal.getY() == 0 && normal.getX() < 0)) {
            normal = normal.multiply(-1);
        }
        Point2D middle = start.midpoint(end).add(normal.multiply(LABEL_OFFSET));
        addCenterLabel(middle.getX(), middle.getY());

        if (link.getType().hasEndLabels()) {
            Point2D sourceSpot = start.add(direction.multiply(END_LABEL_DISTANCE)).add(normal.multiply(LABEL_OFFSET));
            Point2D targetSpot = end.subtract(direction.multiply(END_LABEL_DISTANCE + back)).add(normal.multiply(LABEL_OFFSET));
            addLabel(link.getSourceLabel(), END_FONT, DiagramStyle.MUTED, sourceSpot.getX(), sourceSpot.getY());
            addLabel(link.getTargetLabel(), END_FONT, DiagramStyle.MUTED, targetSpot.getX(), targetSpot.getY());
        }
    }

    private void drawLoop() {
        double right = source.getX() + source.getWidth();
        double top = source.getY();

        addLine(right - LOOP_SIZE, top,
                right - LOOP_SIZE, top - LOOP_SIZE,
                right + LOOP_SIZE, top - LOOP_SIZE,
                right + LOOP_SIZE, top + LOOP_SIZE,
                right + endLength(), top + LOOP_SIZE);
        addEnd(new Point2D(right, top + LOOP_SIZE), 180);

        addCenterLabel(right, top - LOOP_SIZE - LABEL_OFFSET);
        if (link.getType().hasEndLabels()) {
            addLabel(link.getSourceLabel(), END_FONT, DiagramStyle.MUTED, right - LOOP_SIZE - 16, top - 10);
            addLabel(link.getTargetLabel(), END_FONT, DiagramStyle.MUTED, right + 16, top + LOOP_SIZE + 12);
        }
    }

    private void drawMessage() {
        double y = messageY();
        double sourceCenter = source.getX() + source.getWidth() / 2;
        double targetCenter = target.getX() + target.getWidth() / 2;
        double startX = anchorX(source, targetCenter);
        double endX = anchorX(target, sourceCenter);
        double direction = Math.signum(endX - startX);
        if (direction == 0) {
            direction = 1;
        }

        addLine(startX, y, endX - direction * endLength(), y);
        addEnd(new Point2D(endX, y), direction > 0 ? 0 : 180);
        addCenterLabel((startX + endX) / 2, y - LABEL_OFFSET);
    }

    private void drawSelfMessage() {
        double y = messageY();
        double startX = anchorX(source, Double.MAX_VALUE);
        double outerX = startX + SELF_MESSAGE_WIDTH;
        double bottom = y + SELF_MESSAGE_HEIGHT;

        addLine(startX, y, outerX, y, outerX, bottom, startX + endLength(), bottom);
        addEnd(new Point2D(startX, bottom), 180);

        Text probe = new Text(labelText());
        probe.setFont(NAME_FONT);
        addCenterLabel(outerX + 8 + probe.getLayoutBounds().getWidth() / 2, y + SELF_MESSAGE_HEIGHT / 2);
    }

    private double messageY() {
        double y = link.getY();
        if (y <= 0) {
            y = Math.max(source.getY(), target.getY()) + 80;
            link.setY(y);
        }
        return y;
    }

    private static double anchorX(DiagramElement element, double towardX) {
        double center = element.getX() + element.getWidth() / 2;
        if (element.getType() == ShapeType.ACTIVATION) {
            return towardX < center ? element.getX() : element.getX() + element.getWidth();
        }
        return center;
    }

    private void addLine(double... points) {
        Polyline hitArea = new Polyline(points);
        hitArea.setFill(null);
        hitArea.setStroke(Color.TRANSPARENT);
        hitArea.setStrokeWidth(HIT_WIDTH);

        Polyline line = new Polyline(points);
        line.setFill(null);
        line.setStroke(color());
        line.setStrokeWidth(strokeWidth());
        if (link.getType().isDashed()) {
            line.getStrokeDashArray().addAll(7.0, 5.0);
        }

        getChildren().addAll(hitArea, line);
    }

    private String labelText() {
        String stereotype = link.getType().getStereotype();
        String name = link.getName();
        if (stereotype == null) {
            return name;
        }
        return name.isBlank() ? stereotype : stereotype + " " + name;
    }

    private void addCenterLabel(double x, double y) {
        Font font = link.getType().getStereotype() != null && link.getName().isBlank() ? STEREOTYPE_FONT : NAME_FONT;
        addLabel(labelText(), font, DiagramStyle.INK, x, y);
    }

    private void addLabel(String content, Font font, Color color, double centerX, double centerY) {
        if (content == null || content.isBlank()) {
            return;
        }
        Text text = new Text(content);
        text.setFont(font);
        text.setFill(selected ? DiagramStyle.TERRACOTTA : color);
        text.setTextOrigin(VPos.CENTER);
        double width = text.getLayoutBounds().getWidth();
        double height = text.getLayoutBounds().getHeight();
        text.setX(centerX - width / 2);
        text.setY(centerY);

        Rectangle background = new Rectangle(centerX - width / 2 - 3, centerY - height / 2 - 1, width + 6, height + 2);
        background.setArcWidth(6);
        background.setArcHeight(6);
        background.setFill(LABEL_BACKGROUND);

        getChildren().addAll(background, text);
    }

    private Color color() {
        return selected ? DiagramStyle.GOLD : DiagramStyle.OUTLINE;
    }

    private double strokeWidth() {
        return selected ? SELECTED_STROKE_WIDTH : STROKE_WIDTH;
    }

    private double endLength() {
        return link.getType().getEnd().getLength();
    }

    private void addEnd(Point2D tip, double angleDegrees) {
        LinkEnd end = link.getType().getEnd();
        Node decoration = switch (end) {
            case NONE -> null;
            case OPEN_ARROW -> openArrow();
            case FILLED_ARROW -> filledArrow();
            case TRIANGLE -> triangle();
            case DIAMOND -> diamond(false);
            case FILLED_DIAMOND -> diamond(true);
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

    private Node filledArrow() {
        Polygon arrow = new Polygon(
                0, 0,
                -ARROW_LENGTH, -ARROW_HALF * 0.8,
                -ARROW_LENGTH, ARROW_HALF * 0.8);
        arrow.setFill(color());
        return outline(arrow);
    }

    private Node triangle() {
        double length = LinkEnd.TRIANGLE.getLength();
        Polygon triangle = new Polygon(
                0, 0,
                -length, -TRIANGLE_HALF,
                -length, TRIANGLE_HALF);
        triangle.setFill(DiagramStyle.PAPER);
        return outline(triangle);
    }

    private Node diamond(boolean filled) {
        double length = LinkEnd.DIAMOND.getLength();
        Polygon diamond = new Polygon(
                0, 0,
                -length / 2, -DIAMOND_HALF,
                -length, 0,
                -length / 2, DIAMOND_HALF);
        diamond.setFill(filled ? color() : DiagramStyle.PAPER);
        return outline(diamond);
    }

    private Shape outline(Shape shape) {
        shape.setStroke(color());
        shape.setStrokeWidth(strokeWidth());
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
        double halfWidth = element.getWidth() / 2;
        double halfHeight = element.getHeight() / 2;
        double scale;
        switch (element.getType()) {
            case USE_CASE, INITIAL_NODE, FINAL_NODE -> {
                double nx = dx / halfWidth;
                double ny = dy / halfHeight;
                scale = 1 / Math.sqrt(nx * nx + ny * ny);
            }
            case DECISION -> scale = 1 / (Math.abs(dx) / halfWidth + Math.abs(dy) / halfHeight);
            default -> {
                double scaleX = dx == 0 ? Double.MAX_VALUE : halfWidth / Math.abs(dx);
                double scaleY = dy == 0 ? Double.MAX_VALUE : halfHeight / Math.abs(dy);
                scale = Math.min(scaleX, scaleY);
            }
        }
        return new Point2D(center.getX() + dx * scale, center.getY() + dy * scale);
    }
}
