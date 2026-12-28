package com.team.desktop.diagrameditor.view;

import java.util.ArrayList;
import java.util.List;

import com.team.desktop.diagrameditor.model.DiagramElement;
import com.team.desktop.diagrameditor.model.ShapeType;
import javafx.geometry.BoundingBox;
import javafx.geometry.Bounds;
import javafx.geometry.VPos;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Circle;
import javafx.scene.shape.Ellipse;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.Shape;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.text.TextAlignment;

public class ShapeView extends Group {

    private static final double HEADER_HEIGHT = 32;
    private static final double HEADER_HEIGHT_WITH_STEREOTYPE = 42;
    private static final double PACKAGE_TAB_WIDTH = 96;
    private static final double PACKAGE_TAB_HEIGHT = 24;
    private static final double PACKAGE_NAME_X = 24;
    private static final double NOTE_FOLD = 16;
    private static final double NOTE_MARGIN = 10;
    private static final double CORNER_ARC = 12;
    private static final double TESSERA_SIZE = 8;
    private static final double HANDLE_SIZE = 9;
    private static final double LINE_HEIGHT = 18;
    private static final double COMPARTMENT_PADDING = 6;
    private static final double TEXT_MARGIN = 10;
    private static final double NAME_MARGIN = 30;
    private static final double TITLE_BAND = 32;
    private static final double LIFELINE_HEAD = 40;
    private static final double ACTOR_HEAD = 76;
    private static final double ACTOR_NAME_ROW = 22;
    private static final double FRAGMENT_LABEL_HEIGHT = 22;
    private static final double HIT_WIDTH = 12;

    private static final Font STEREOTYPE_FONT = Font.font(null, FontWeight.NORMAL, FontPosture.ITALIC, 11);
    private static final Font MEMBER_FONT = Font.font("Consolas", 12);
    private static final Font SMALL_BOLD_FONT = Font.font("Georgia", FontWeight.BOLD, 12);
    private static final Font NOTE_FONT = Font.font("Georgia", FontPosture.ITALIC, 13);
    private static final Font BODY_FONT = Font.font("Georgia", 13);
    private static final Font ACTOR_FONT = Font.font("Georgia", 12);
    private static final Font TITLE_FONT = Font.font("Georgia", FontWeight.BOLD, 14);
    private static final Font LIFELINE_FONT = Font.font("Georgia", FontWeight.BOLD, 13);

    private final DiagramElement element;
    private final List<Node> decorations = new ArrayList<>();
    private boolean highlighted;
    private boolean selected;
    private boolean handlesVisible = true;

    public ShapeView(DiagramElement element) {
        this.element = element;
        setLayoutX(element.getX());
        setLayoutY(element.getY());
        setEffect(DiagramStyle.shadow());
        draw();
    }

    public DiagramElement getElement() {
        return element;
    }

    public ShapeType getType() {
        return element.getType();
    }

    public void setHighlighted(boolean highlighted) {
        this.highlighted = highlighted;
        decorate();
    }

    public void setSelected(boolean selected) {
        this.selected = selected;
        decorate();
    }

    public boolean isSelected() {
        return selected;
    }

    public void setHandlesVisible(boolean handlesVisible) {
        this.handlesVisible = handlesVisible;
        decorate();
    }

    public void refresh() {
        setLayoutX(element.getX());
        setLayoutY(element.getY());
        draw();
        decorate();
    }

    public TextZone zoneAt(double x, double y) {
        ShapeType type = element.getType();
        if (type.isClassifier()) {
            if (y < headerHeight()) {
                return TextZone.NAME;
            }
            if (!type.hasMethods() || y < attributesBottom()) {
                return TextZone.ATTRIBUTES;
            }
            return TextZone.METHODS;
        }
        return switch (type) {
            case PACKAGE -> x <= tabWidth() && y <= PACKAGE_TAB_HEIGHT ? TextZone.NAME : null;
            case NOTE, ACTION, USE_CASE, ACTOR -> TextZone.NAME;
            case SYSTEM_BOUNDARY, SWIMLANE -> y <= TITLE_BAND ? TextZone.NAME : null;
            case LIFELINE -> y <= LIFELINE_HEAD ? TextZone.NAME : null;
            case ACTOR_LIFELINE -> y <= ACTOR_HEAD ? TextZone.NAME : null;
            case FRAGMENT -> x <= fragmentLabelWidth() && y <= FRAGMENT_LABEL_HEIGHT ? TextZone.NAME : null;
            default -> null;
        };
    }

    public Bounds zoneBounds(TextZone zone) {
        double width = element.getWidth();
        double height = element.getHeight();
        ShapeType type = element.getType();

        if (type.isClassifier()) {
            double header = headerHeight();
            return switch (zone) {
                case NAME -> stereotype() == null
                        ? new BoundingBox(22, 4, width - 44, header - 8)
                        : new BoundingBox(22, 19, width - 44, header - 21);
                case ATTRIBUTES -> new BoundingBox(3, header + 2, width - 6,
                        (type.hasMethods() ? attributesBottom() : height) - header - 4);
                case METHODS -> new BoundingBox(3, attributesBottom() + 2, width - 6,
                        height - attributesBottom() - 4);
            };
        }

        return switch (type) {
            case PACKAGE -> new BoundingBox(PACKAGE_NAME_X - 4, 2, tabWidth() - PACKAGE_NAME_X + 2, PACKAGE_TAB_HEIGHT - 4);
            case NOTE -> new BoundingBox(4, 4, width - NOTE_FOLD - 4, height - 8);
            case ACTION -> new BoundingBox(6, 6, width - 12, height - 12);
            case USE_CASE -> new BoundingBox(width * 0.15, height * 0.2, width * 0.7, height * 0.6);
            case ACTOR -> new BoundingBox(0, height - ACTOR_NAME_ROW, width, ACTOR_NAME_ROW);
            case SYSTEM_BOUNDARY, SWIMLANE -> new BoundingBox(20, 4, width - 40, TITLE_BAND - 8);
            case LIFELINE -> new BoundingBox(4, 6, width - 8, LIFELINE_HEAD - 12);
            case ACTOR_LIFELINE -> new BoundingBox(0, ACTOR_HEAD - ACTOR_NAME_ROW, width, ACTOR_NAME_ROW - 2);
            case FRAGMENT -> new BoundingBox(2, 2, Math.max(fragmentLabelWidth(), 80), FRAGMENT_LABEL_HEIGHT - 2);
            default -> new BoundingBox(0, 0, width, height);
        };
    }

    public Font fontOf(TextZone zone) {
        if (zone != TextZone.NAME) {
            return MEMBER_FONT;
        }
        return nameFontOf(element.getType());
    }

    public boolean centersText() {
        ShapeType type = element.getType();
        return type != ShapeType.PACKAGE && type != ShapeType.FRAGMENT && type != ShapeType.NOTE;
    }

    public String getText(TextZone zone) {
        return switch (zone) {
            case NAME -> element.getName();
            case ATTRIBUTES -> String.join("\n", element.getAttributes());
            case METHODS -> String.join("\n", element.getMethods());
        };
    }

    public void applyText(TextZone zone, String text) {
        switch (zone) {
            case NAME -> {
                String value = element.getType().hasMultiLineName()
                        ? text.strip()
                        : text.replace('\n', ' ').strip();
                element.setName(value.isEmpty() ? element.getType().getDefaultName() : value);
            }
            case ATTRIBUTES -> element.setAttributes(splitLines(text));
            case METHODS -> element.setMethods(splitLines(text));
        }
    }

    public double requiredWidth() {
        ShapeType type = element.getType();
        if (type.isClassifier()) {
            double width = textWidth(element.getName(), nameFontOf(type)) + 2 * NAME_MARGIN;
            if (stereotype() != null) {
                width = Math.max(width, textWidth(stereotype(), STEREOTYPE_FONT) + 2 * NAME_MARGIN);
            }
            for (String line : element.getAttributes()) {
                width = Math.max(width, textWidth(line, MEMBER_FONT) + 2 * TEXT_MARGIN);
            }
            for (String line : element.getMethods()) {
                width = Math.max(width, textWidth(line, MEMBER_FONT) + 2 * TEXT_MARGIN);
            }
            return width;
        }
        double nameWidth = textWidth(element.getName(), nameFontOf(type));
        return switch (type) {
            case PACKAGE -> tabWidth();
            case NOTE -> NOTE_MARGIN + nameWidth + NOTE_FOLD + 4;
            case ACTOR -> nameWidth + 8;
            case USE_CASE -> (nameWidth + 20) * 1.42;
            case ACTION -> nameWidth + 28;
            case SYSTEM_BOUNDARY, SWIMLANE -> nameWidth + 40;
            case LIFELINE -> nameWidth + 24;
            case ACTOR_LIFELINE -> nameWidth + 8;
            case FRAGMENT -> fragmentLabelWidth() + 20;
            default -> 0;
        };
    }

    public double requiredHeight() {
        ShapeType type = element.getType();
        if (type.isClassifier()) {
            return attributesBottom() + (type.hasMethods() ? compartmentHeight(element.getMethods()) : 0);
        }
        double nameHeight = textHeight(element.getName(), nameFontOf(type));
        return switch (type) {
            case PACKAGE -> PACKAGE_TAB_HEIGHT * 2;
            case NOTE -> nameHeight + 2 * NOTE_MARGIN;
            case USE_CASE -> (nameHeight + 10) * 1.42;
            case ACTION -> nameHeight + 20;
            case SYSTEM_BOUNDARY, SWIMLANE -> TITLE_BAND * 2;
            case LIFELINE -> LIFELINE_HEAD + 40;
            case ACTOR_LIFELINE -> ACTOR_HEAD + 40;
            case FRAGMENT -> FRAGMENT_LABEL_HEIGHT * 2;
            default -> 0;
        };
    }

    private void decorate() {
        getChildren().removeAll(decorations);
        decorations.clear();
        if (!highlighted && !selected) {
            return;
        }

        Rectangle outline = new Rectangle(-5, -5, element.getWidth() + 10, element.getHeight() + 10);
        outline.setArcWidth(16);
        outline.setArcHeight(16);
        outline.setFill(null);
        outline.setStroke(DiagramStyle.GOLD);
        outline.setStrokeWidth(2.5);
        outline.setMouseTransparent(true);
        decorations.add(outline);

        if (selected && handlesVisible) {
            for (ResizeHandle handle : ResizeHandle.values()) {
                decorations.add(createHandle(handle));
            }
        }
        getChildren().addAll(decorations);
    }

    private Rectangle createHandle(ResizeHandle handle) {
        double centerX = element.getWidth() * handle.getRelativeX();
        double centerY = element.getHeight() * handle.getRelativeY();

        Rectangle square = new Rectangle(centerX - HANDLE_SIZE / 2, centerY - HANDLE_SIZE / 2, HANDLE_SIZE, HANDLE_SIZE);
        square.setArcWidth(3);
        square.setArcHeight(3);
        square.setFill(DiagramStyle.PAPER);
        square.setStroke(DiagramStyle.GOLD);
        square.setStrokeWidth(1.5);
        square.setCursor(handle.getCursor());
        square.setUserData(handle);
        return square;
    }

    private void draw() {
        getChildren().clear();

        switch (element.getType()) {
            case CLASS, INTERFACE, ABSTRACT_CLASS, ENUMERATION -> drawClassBox();
            case PACKAGE -> drawPackage();
            case NOTE -> drawNote();
            case ACTOR -> drawActor();
            case USE_CASE -> drawUseCase();
            case SYSTEM_BOUNDARY -> drawTitledFrame(false);
            case SWIMLANE -> drawTitledFrame(true);
            case INITIAL_NODE -> drawInitialNode();
            case FINAL_NODE -> drawFinalNode();
            case ACTION -> drawAction();
            case DECISION -> drawDecision();
            case FORK -> drawFork();
            case LIFELINE -> drawLifeline();
            case ACTOR_LIFELINE -> drawActorLifeline();
            case ACTIVATION -> drawActivation();
            case FRAGMENT -> drawFragment();
        }
    }

    private void drawClassBox() {
        double width = element.getWidth();
        double height = element.getHeight();
        double header = headerHeight();
        String stereotype = stereotype();
        Color accent = DiagramStyle.accent(element.getType());

        Rectangle box = new Rectangle(width, height);
        box.setArcWidth(CORNER_ARC);
        box.setArcHeight(CORNER_ARC);
        box.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(header / height, DiagramStyle.tint(accent)),
                new Stop(header / height, DiagramStyle.PAPER)));
        outline(box);
        getChildren().add(box);

        getChildren().add(separator(header, width, DiagramStyle.OUTLINE));
        getChildren().add(tessera(10, (header - TESSERA_SIZE) / 2, accent));

        Font nameFont = nameFontOf(element.getType());
        if (stereotype == null) {
            getChildren().add(centeredText(element.getName(), nameFont, header / 2, width));
        } else {
            Text stereotypeText = centeredText(stereotype, STEREOTYPE_FONT, 13, width);
            stereotypeText.setFill(DiagramStyle.MUTED);
            getChildren().add(stereotypeText);
            getChildren().add(centeredText(element.getName(), nameFont, 29, width));
        }

        addMembers(element.getAttributes(), header);
        if (element.getType().hasMethods()) {
            double attributesBottom = attributesBottom();
            getChildren().add(separator(attributesBottom, width, DiagramStyle.GROUT));
            addMembers(element.getMethods(), attributesBottom);
        }
    }

    private void addMembers(List<String> lines, double top) {
        for (int i = 0; i < lines.size(); i++) {
            Text text = new Text(lines.get(i));
            text.setFont(MEMBER_FONT);
            text.setFill(DiagramStyle.INK);
            text.setTextOrigin(VPos.TOP);
            text.setX(TEXT_MARGIN);
            text.setY(top + COMPARTMENT_PADDING + i * LINE_HEIGHT + 2);
            getChildren().add(text);
        }
    }

    private void drawPackage() {
        double width = element.getWidth();
        double height = element.getHeight();
        Color accent = DiagramStyle.accent(element.getType());

        Rectangle tab = new Rectangle(0, 0, tabWidth(), PACKAGE_TAB_HEIGHT);
        tab.setArcWidth(6);
        tab.setArcHeight(6);
        tab.setFill(DiagramStyle.tint(accent));
        outline(tab);

        Rectangle body = new Rectangle(0, PACKAGE_TAB_HEIGHT, width, height - PACKAGE_TAB_HEIGHT);
        body.setArcWidth(CORNER_ARC);
        body.setArcHeight(CORNER_ARC);
        body.setFill(null);
        outline(body);

        Text name = new Text(element.getName());
        name.setFont(SMALL_BOLD_FONT);
        name.setFill(DiagramStyle.INK);
        name.setTextOrigin(VPos.CENTER);
        name.setX(PACKAGE_NAME_X);
        name.setY(PACKAGE_TAB_HEIGHT / 2);

        getChildren().addAll(body, tab, tessera(9, (PACKAGE_TAB_HEIGHT - TESSERA_SIZE) / 2, accent), name);
    }

    private void drawNote() {
        double width = element.getWidth();
        double height = element.getHeight();

        Polygon paper = new Polygon(
                0, 0,
                width - NOTE_FOLD, 0,
                width, NOTE_FOLD,
                width, height,
                0, height);
        paper.setFill(DiagramStyle.NOTE);
        outline(paper);

        Polygon corner = new Polygon(
                width - NOTE_FOLD, 0,
                width - NOTE_FOLD, NOTE_FOLD,
                width, NOTE_FOLD);
        corner.setFill(DiagramStyle.NOTE_FOLD);
        outline(corner);

        Text text = new Text(element.getName());
        text.setFont(NOTE_FONT);
        text.setFill(DiagramStyle.INK);
        text.setTextOrigin(VPos.TOP);
        text.setX(NOTE_MARGIN);
        text.setY(NOTE_MARGIN);

        getChildren().addAll(paper, corner, text);
    }

    private void drawActor() {
        double width = element.getWidth();
        double height = element.getHeight();
        getChildren().add(hitArea(width, height));
        addStickFigure(width / 2, 2, height - ACTOR_NAME_ROW - 4);
        getChildren().add(centeredText(element.getName(), ACTOR_FONT, height - ACTOR_NAME_ROW / 2, width));
    }

    private void addStickFigure(double centerX, double top, double figureHeight) {
        double radius = figureHeight * 0.14;
        double headCenterY = top + radius;
        double neck = top + 2 * radius;
        double hips = top + figureHeight * 0.64;
        double arms = top + figureHeight * 0.38;
        double spread = figureHeight * 0.26;
        double bottom = top + figureHeight;

        Circle head = new Circle(centerX, headCenterY, radius);
        head.setFill(DiagramStyle.tint(DiagramStyle.accent(ShapeType.ACTOR)));
        outline(head);

        getChildren().addAll(head,
                stroke(new Line(centerX, neck, centerX, hips)),
                stroke(new Line(centerX - spread, arms, centerX + spread, arms)),
                stroke(new Line(centerX, hips, centerX - spread * 0.85, bottom)),
                stroke(new Line(centerX, hips, centerX + spread * 0.85, bottom)));
    }

    private void drawUseCase() {
        double width = element.getWidth();
        double height = element.getHeight();

        Ellipse ellipse = new Ellipse(width / 2, height / 2, width / 2, height / 2);
        ellipse.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, DiagramStyle.tint(DiagramStyle.accent(ShapeType.USE_CASE))),
                new Stop(1, DiagramStyle.PAPER)));
        outline(ellipse);

        getChildren().addAll(ellipse, centeredBlock(element.getName(), BODY_FONT, width / 2, height / 2));
    }

    private void drawTitledFrame(boolean filledHeader) {
        double width = element.getWidth();
        double height = element.getHeight();
        Color accent = DiagramStyle.accent(element.getType());

        Rectangle band = new Rectangle(0, 0, width, TITLE_BAND);
        band.setFill(filledHeader ? DiagramStyle.tint(accent) : Color.TRANSPARENT);
        band.setStroke(filledHeader ? DiagramStyle.OUTLINE : null);
        band.setStrokeWidth(DiagramStyle.STROKE_WIDTH);

        Rectangle body = new Rectangle(0, 0, width, height);
        body.setArcWidth(filledHeader ? 0 : CORNER_ARC);
        body.setArcHeight(filledHeader ? 0 : CORNER_ARC);
        body.setFill(null);
        outline(body);

        getChildren().addAll(band, body, centeredText(element.getName(), TITLE_FONT, TITLE_BAND / 2, width));
        if (!filledHeader) {
            getChildren().add(tessera(12, (TITLE_BAND - TESSERA_SIZE) / 2, accent));
        }
    }

    private void drawInitialNode() {
        double radius = Math.min(element.getWidth(), element.getHeight()) / 2;
        Circle dot = new Circle(element.getWidth() / 2, element.getHeight() / 2, radius);
        dot.setFill(DiagramStyle.INK);
        getChildren().add(dot);
    }

    private void drawFinalNode() {
        double radius = Math.min(element.getWidth(), element.getHeight()) / 2;
        Circle ring = new Circle(element.getWidth() / 2, element.getHeight() / 2, radius);
        ring.setFill(DiagramStyle.PAPER);
        ring.setStroke(DiagramStyle.INK);
        ring.setStrokeWidth(1.6);
        Circle dot = new Circle(element.getWidth() / 2, element.getHeight() / 2, radius * 0.58);
        dot.setFill(DiagramStyle.INK);
        getChildren().addAll(ring, dot);
    }

    private void drawAction() {
        double width = element.getWidth();
        double height = element.getHeight();

        Rectangle box = new Rectangle(width, height);
        box.setArcWidth(Math.min(28, height));
        box.setArcHeight(Math.min(28, height));
        box.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, DiagramStyle.tint(DiagramStyle.accent(ShapeType.ACTION))),
                new Stop(1, DiagramStyle.PAPER)));
        outline(box);

        getChildren().addAll(box, centeredBlock(element.getName(), BODY_FONT, width / 2, height / 2));
    }

    private void drawDecision() {
        double width = element.getWidth();
        double height = element.getHeight();
        Polygon diamond = new Polygon(
                width / 2, 0,
                width, height / 2,
                width / 2, height,
                0, height / 2);
        diamond.setFill(DiagramStyle.tint(DiagramStyle.accent(ShapeType.DECISION)));
        outline(diamond);
        getChildren().add(diamond);
    }

    private void drawFork() {
        Rectangle bar = new Rectangle(element.getWidth(), element.getHeight());
        bar.setArcWidth(4);
        bar.setArcHeight(4);
        bar.setFill(DiagramStyle.INK);
        getChildren().add(bar);
    }

    private void drawLifeline() {
        double width = element.getWidth();
        Color accent = DiagramStyle.accent(element.getType());

        addLifelineStem(LIFELINE_HEAD);

        Rectangle head = new Rectangle(0, 0, width, LIFELINE_HEAD);
        head.setArcWidth(8);
        head.setArcHeight(8);
        head.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(0, DiagramStyle.tint(accent)), new Stop(1, DiagramStyle.PAPER)));
        outline(head);

        getChildren().addAll(head, centeredText(element.getName(), LIFELINE_FONT, LIFELINE_HEAD / 2, width));
    }

    private void drawActorLifeline() {
        double width = element.getWidth();
        addLifelineStem(ACTOR_HEAD);
        getChildren().add(hitArea(width, ACTOR_HEAD));
        addStickFigure(width / 2, 2, ACTOR_HEAD - ACTOR_NAME_ROW - 6);
        getChildren().add(centeredText(element.getName(), ACTOR_FONT, ACTOR_HEAD - ACTOR_NAME_ROW / 2, width));
    }

    private void addLifelineStem(double top) {
        double centerX = element.getWidth() / 2;
        double bottom = element.getHeight();

        Line hit = new Line(centerX, top, centerX, bottom);
        hit.setStroke(Color.TRANSPARENT);
        hit.setStrokeWidth(HIT_WIDTH);

        Line stem = new Line(centerX, top, centerX, bottom);
        stem.setStroke(DiagramStyle.OUTLINE);
        stem.setStrokeWidth(DiagramStyle.STROKE_WIDTH);
        stem.getStrokeDashArray().addAll(6.0, 5.0);

        getChildren().addAll(hit, stem);
    }

    private void drawActivation() {
        Rectangle bar = new Rectangle(element.getWidth(), element.getHeight());
        bar.setFill(DiagramStyle.tint(DiagramStyle.accent(ShapeType.ACTIVATION)));
        outline(bar);
        getChildren().add(bar);
    }

    private void drawFragment() {
        double width = element.getWidth();
        double height = element.getHeight();
        double labelWidth = fragmentLabelWidth();

        Rectangle body = new Rectangle(0, 0, width, height);
        body.setFill(null);
        outline(body);

        Polygon label = new Polygon(
                0, 0,
                labelWidth, 0,
                labelWidth, FRAGMENT_LABEL_HEIGHT - 8,
                labelWidth - 8, FRAGMENT_LABEL_HEIGHT,
                0, FRAGMENT_LABEL_HEIGHT);
        label.setFill(DiagramStyle.tint(DiagramStyle.accent(ShapeType.FRAGMENT)));
        outline(label);

        Text name = new Text(element.getName());
        name.setFont(SMALL_BOLD_FONT);
        name.setFill(DiagramStyle.INK);
        name.setTextOrigin(VPos.CENTER);
        name.setX(8);
        name.setY(FRAGMENT_LABEL_HEIGHT / 2);

        getChildren().addAll(body, label, name);
    }

    private static Font nameFontOf(ShapeType type) {
        return switch (type) {
            case CLASS, INTERFACE, ENUMERATION -> Font.font("Georgia", FontWeight.BOLD, FontPosture.REGULAR, 14);
            case ABSTRACT_CLASS -> Font.font("Georgia", FontWeight.BOLD, FontPosture.ITALIC, 14);
            case PACKAGE, FRAGMENT -> SMALL_BOLD_FONT;
            case NOTE -> NOTE_FONT;
            case ACTOR, ACTOR_LIFELINE -> ACTOR_FONT;
            case SYSTEM_BOUNDARY, SWIMLANE -> TITLE_FONT;
            case LIFELINE -> LIFELINE_FONT;
            default -> BODY_FONT;
        };
    }

    private String stereotype() {
        return switch (element.getType()) {
            case INTERFACE -> "«interface»";
            case ENUMERATION -> "«enumeration»";
            default -> null;
        };
    }

    private double headerHeight() {
        return stereotype() == null ? HEADER_HEIGHT : HEADER_HEIGHT_WITH_STEREOTYPE;
    }

    private double attributesBottom() {
        return headerHeight() + compartmentHeight(element.getAttributes());
    }

    private static double compartmentHeight(List<String> lines) {
        return 2 * COMPARTMENT_PADDING + Math.max(1, lines.size()) * LINE_HEIGHT;
    }

    private double tabWidth() {
        return Math.max(PACKAGE_TAB_WIDTH, PACKAGE_NAME_X + textWidth(element.getName(), SMALL_BOLD_FONT) + 12);
    }

    private double fragmentLabelWidth() {
        return Math.max(56, textWidth(element.getName(), SMALL_BOLD_FONT) + 24);
    }

    private static List<String> splitLines(String text) {
        return text.lines().map(String::strip).filter(line -> !line.isEmpty()).toList();
    }

    private static double textWidth(String content, Font font) {
        Text text = new Text(content == null ? "" : content);
        text.setFont(font);
        return text.getLayoutBounds().getWidth();
    }

    private static double textHeight(String content, Font font) {
        Text text = new Text(content == null || content.isEmpty() ? " " : content);
        text.setFont(font);
        return text.getLayoutBounds().getHeight();
    }

    private static Rectangle hitArea(double width, double height) {
        Rectangle area = new Rectangle(width, height);
        area.setFill(Color.TRANSPARENT);
        return area;
    }

    private static <T extends Shape> T outline(T shape) {
        shape.setStroke(DiagramStyle.OUTLINE);
        shape.setStrokeWidth(DiagramStyle.STROKE_WIDTH);
        return shape;
    }

    private static Line stroke(Line line) {
        line.setStroke(DiagramStyle.OUTLINE);
        line.setStrokeWidth(1.6);
        return line;
    }

    private Line separator(double y, double width, Color color) {
        Line line = new Line(0, y, width, y);
        line.setStroke(color);
        return line;
    }

    private Rectangle tessera(double x, double y, Color color) {
        Rectangle tessera = new Rectangle(x, y, TESSERA_SIZE, TESSERA_SIZE);
        tessera.setArcWidth(3);
        tessera.setArcHeight(3);
        tessera.setFill(color);
        return tessera;
    }

    private Text centeredText(String content, Font font, double centerY, double width) {
        Text text = new Text(content);
        text.setFont(font);
        text.setFill(DiagramStyle.INK);
        text.setTextOrigin(VPos.CENTER);
        text.setX((width - text.getLayoutBounds().getWidth()) / 2);
        text.setY(centerY);
        return text;
    }

    private Text centeredBlock(String content, Font font, double centerX, double centerY) {
        Text text = new Text(content);
        text.setFont(font);
        text.setFill(DiagramStyle.INK);
        text.setTextOrigin(VPos.TOP);
        text.setTextAlignment(TextAlignment.CENTER);
        double blockWidth = Math.ceil(text.getLayoutBounds().getWidth()) + 1;
        text.setWrappingWidth(blockWidth);
        double blockHeight = text.getLayoutBounds().getHeight();
        text.setX(centerX - blockWidth / 2);
        text.setY(centerY - blockHeight / 2);
        return text;
    }
}
