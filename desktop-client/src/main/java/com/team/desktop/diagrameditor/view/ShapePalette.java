package com.team.desktop.diagrameditor.view;

import com.team.desktop.diagrameditor.model.LinkType;
import com.team.desktop.diagrameditor.model.ShapeType;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.BorderStrokeStyle;
import javafx.scene.layout.BorderWidths;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.Text;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.WritableImage;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import java.util.function.Consumer;

/**
 * Colonne de gauche : les formes et les liens qu'on peut utiliser sur le diagramme.
 * Elle défile verticalement si elle dépasse la hauteur de la fenêtre.
 */
public class ShapePalette extends ScrollPane {

    private static final double PALETTE_WIDTH = 220;

    private static final double ICON_WIDTH = 90;
    private static final double ICON_HEIGHT = 60;
    private static final double LINK_ICON_HEIGHT = 24;

    private static final double ARROW_SIZE = 10;
    private static final double TRIANGLE_LENGTH = 14;
    private static final double DIAMOND_LENGTH = 24;

    private static final double ICON_ARC = 8;
    private static final double ICON_TESSERA = 6;
    private static final double TILE_RADIUS = 12;

    public static final DataFormat SHAPE_TYPE_FORMAT = new DataFormat("application/x-diagram-shape-type");

    private static final CornerRadii TILE_RADII = new CornerRadii(TILE_RADIUS);
    private static final Background NORMAL_BACKGROUND =
            new Background(new BackgroundFill(DiagramStyle.PAPER, TILE_RADII, null));
    private static final Background ACTIVE_BACKGROUND =
            new Background(new BackgroundFill(DiagramStyle.tint(DiagramStyle.GOLD), TILE_RADII, null));
    private static final Border NORMAL_BORDER =
            new Border(new BorderStroke(DiagramStyle.GROUT, BorderStrokeStyle.SOLID, TILE_RADII, BorderWidths.DEFAULT));
    private static final Border ACTIVE_BORDER =
            new Border(new BorderStroke(DiagramStyle.GOLD, BorderStrokeStyle.SOLID, TILE_RADII, new BorderWidths(1.5)));

    private Consumer<LinkType> onLinkToolChanged = type -> { };
    private VBox activeLinkItem;
    private LinkType activeLinkType;

    public ShapePalette() {
        VBox content = new VBox(10);
        content.setPadding(new Insets(20, 16, 20, 16));
        content.setAlignment(Pos.TOP_CENTER);
        content.setBackground(new Background(new BackgroundFill(DiagramStyle.PANEL, null, null)));

        Label title = new Label("Diagramme de classes");
        title.getStyleClass().add("diagram-palette-title");

        Rectangle rule = new Rectangle(48, 2, DiagramStyle.GOLD);

        VBox header = new VBox(8, title, rule);
        header.setAlignment(Pos.CENTER);
        header.setPadding(new Insets(0, 0, 8, 0));
        content.getChildren().add(header);

        for (ShapeType type : ShapeType.values()) {
            Node icon = createShapeIcon(type);
            Node item = createItem(icon, type.getLabel());
            makeDraggable(item, icon, type);
            content.getChildren().add(item);
        }

        for (LinkType type : LinkType.values()) {
            VBox item = createItem(createLinkIcon(type), type.getLabel());
            makeLinkTool(item, type);
            content.getChildren().add(item);
        }

        setContent(content);
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        setVbarPolicy(ScrollBarPolicy.AS_NEEDED);

        setPrefWidth(PALETTE_WIDTH);
        setMinWidth(PALETTE_WIDTH);
        getStyleClass().add("diagram-palette");
        setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        setBorder(new Border(new BorderStroke(DiagramStyle.GROUT, BorderStrokeStyle.SOLID,
                null, new BorderWidths(0, 1, 0, 0))));
    }

    // ---------- Un élément de la palette : icône + nom en dessous ----------

    private VBox createItem(Node icon, String label) {
        Label name = new Label(label);

        VBox item = new VBox(8, icon, name);
        item.setAlignment(Pos.CENTER);
        item.setPadding(new Insets(12, 10, 10, 10));
        item.setMaxWidth(Double.MAX_VALUE);
        item.setCursor(Cursor.HAND);

        item.hoverProperty().addListener((observable, wasHovered, isHovered) -> applyLook(item));
        applyLook(item);

        return item;
    }

    private void applyLook(VBox item) {
        boolean active = item == activeLinkItem;
        boolean hovered = item.isHover();
        item.setBackground(active ? ACTIVE_BACKGROUND : NORMAL_BACKGROUND);
        item.setBorder(active || hovered ? ACTIVE_BORDER : NORMAL_BORDER);
        item.setEffect(hovered ? DiagramStyle.hoverShadow() : null);
    }

        public void setOnLinkToolChanged(Consumer<LinkType> listener) {
        onLinkToolChanged = listener;
    }

    public void clearLinkTool() {
        VBox previous = activeLinkItem;
        activeLinkItem = null;
        activeLinkType = null;
        if (previous != null) {
            applyLook(previous);
        }
        onLinkToolChanged.accept(null);
    }

    private void makeLinkTool(VBox item, LinkType type) {
        item.setOnMouseClicked(event -> {
            if (activeLinkType == type) {
                clearLinkTool();
                return;
            }
            VBox previous = activeLinkItem;
            activeLinkItem = item;
            activeLinkType = type;
            if (previous != null) {
                applyLook(previous);
            }
            applyLook(item);
            onLinkToolChanged.accept(type);
        });
    }

    //Glisser-Deposer

    private void makeDraggable(Node item, Node icon, ShapeType type) {
        item.setOnDragDetected(event -> {
            Dragboard dragboard = item.startDragAndDrop(TransferMode.COPY);

            ClipboardContent content = new ClipboardContent();
            content.put(SHAPE_TYPE_FORMAT, type.name());
            dragboard.setContent(content);

            SnapshotParameters parameters = new SnapshotParameters();
            parameters.setFill(Color.TRANSPARENT);
            WritableImage ghost = icon.snapshot(parameters, null);
            dragboard.setDragView(ghost, ghost.getWidth() / 2, ghost.getHeight() / 2);

            event.consume();
        });
    }

    // ---------- Icônes des formes ----------

    private Node createShapeIcon(ShapeType type) {
        return switch (type) {
            case CLASS -> classIcon(type, null, false, 3);
            case INTERFACE -> classIcon(type, "«interface»", false, 3);
            case ABSTRACT_CLASS -> classIcon(type, "Abstraite", true, 3);
            case ENUMERATION -> classIcon(type, "«enum»", false, 2);
            case PACKAGE -> packageIcon();
            case NOTE -> noteIcon();
        };
    }

    /**
     * Rectangle découpé en compartiments, avec un texte facultatif dans le premier.
     */
    private Node classIcon(ShapeType type, String headerText, boolean italic, int compartments) {
        Group icon = new Group();
        Color accent = DiagramStyle.accent(type);

        double compartmentHeight = ICON_HEIGHT / compartments;
        double split = compartmentHeight / ICON_HEIGHT;

        Rectangle box = new Rectangle(ICON_WIDTH, ICON_HEIGHT);
        box.setArcWidth(ICON_ARC);
        box.setArcHeight(ICON_ARC);
        box.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(split, DiagramStyle.tint(accent)), new Stop(split, DiagramStyle.PAPER)));
        box.setStroke(DiagramStyle.OUTLINE);
        box.setStrokeWidth(DiagramStyle.STROKE_WIDTH);
        icon.getChildren().add(box);

        for (int i = 1; i < compartments; i++) {
            double y = compartmentHeight * i;
            Line separator = new Line(0, y, ICON_WIDTH, y);
            separator.setStroke(i == 1 ? DiagramStyle.OUTLINE : DiagramStyle.GROUT);
            icon.getChildren().add(separator);
        }

        icon.getChildren().add(tessera(6, (compartmentHeight - ICON_TESSERA) / 2, accent));

        if (headerText != null) {
            Text text = new Text(headerText);
            text.setFont(Font.font(null, italic ? FontPosture.ITALIC : FontPosture.REGULAR, 9));
            text.setFill(DiagramStyle.MUTED);
            double textWidth = text.getLayoutBounds().getWidth();
            double textHeight = text.getLayoutBounds().getHeight();
            text.setX((ICON_WIDTH - textWidth) / 2);
            text.setY((compartmentHeight + textHeight) / 2 - 2);
            icon.getChildren().add(text);
        }

        return icon;
    }

    /**
     * Dossier : un petit onglet au-dessus d'un grand rectangle.
     */
    private Node packageIcon() {
        double tabWidth = 36;
        double tabHeight = 12;
        Color accent = DiagramStyle.accent(ShapeType.PACKAGE);

        Rectangle tab = new Rectangle(0, 0, tabWidth, tabHeight);
        tab.setFill(DiagramStyle.tint(accent));
        tab.setStroke(DiagramStyle.OUTLINE);
        tab.setStrokeWidth(DiagramStyle.STROKE_WIDTH);

        Rectangle body = new Rectangle(0, tabHeight, ICON_WIDTH, ICON_HEIGHT - tabHeight);
        body.setArcWidth(ICON_ARC);
        body.setArcHeight(ICON_ARC);
        body.setFill(DiagramStyle.PAPER);
        body.setStroke(DiagramStyle.OUTLINE);
        body.setStrokeWidth(DiagramStyle.STROKE_WIDTH);

        return new Group(body, tab, tessera(5, (tabHeight - ICON_TESSERA) / 2, accent));
    }

    /**
     * Rectangle au coin supérieur droit plié.
     */
    private Node noteIcon() {
        double fold = 14;

        Polygon paper = new Polygon(
                0, 0,
                ICON_WIDTH - fold, 0,
                ICON_WIDTH, fold,
                ICON_WIDTH, ICON_HEIGHT,
                0, ICON_HEIGHT);
        paper.setFill(DiagramStyle.NOTE);
        paper.setStroke(DiagramStyle.OUTLINE);
        paper.setStrokeWidth(DiagramStyle.STROKE_WIDTH);

        Polygon corner = new Polygon(
                ICON_WIDTH - fold, 0,
                ICON_WIDTH - fold, fold,
                ICON_WIDTH, fold);
        corner.setFill(DiagramStyle.NOTE_FOLD);
        corner.setStroke(DiagramStyle.OUTLINE);
        corner.setStrokeWidth(DiagramStyle.STROKE_WIDTH);

        return new Group(paper, corner);
    }

    // ---------- Icônes des liens ----------

    private Node createLinkIcon(LinkType type) {
        return switch (type) {
            case ASSOCIATION -> linkIcon(false, openArrow(), ICON_WIDTH);
            case INHERITANCE -> linkIcon(false, triangle(), ICON_WIDTH - TRIANGLE_LENGTH);
            case IMPLEMENTATION -> linkIcon(true, triangle(), ICON_WIDTH - TRIANGLE_LENGTH);
            case DEPENDENCY -> linkIcon(true, openArrow(), ICON_WIDTH);
            case AGGREGATION -> linkIcon(false, diamond(false), ICON_WIDTH - DIAMOND_LENGTH);
            case COMPOSITION -> linkIcon(false, diamond(true), ICON_WIDTH - DIAMOND_LENGTH);
            case NOTE_LINK -> linkIcon(true, null, ICON_WIDTH);
        };
    }

    /**
     * Trait horizontal (plein ou pointillé) avec une extrémité facultative à droite.
     * Le trait s'arrête là où commence l'extrémité, pour ne pas la traverser.
     */
    private Node linkIcon(boolean dashed, Node end, double lineEnd) {
        double y = LINK_ICON_HEIGHT / 2;

        Line line = new Line(0, y, lineEnd, y);
        line.setStroke(DiagramStyle.OUTLINE);
        line.setStrokeWidth(1.5);
        if (dashed) {
            line.getStrokeDashArray().addAll(6.0, 4.0);
        }

        // Rectangle invisible : toutes les icônes de liens ont la même taille
        Rectangle frame = new Rectangle(ICON_WIDTH, LINK_ICON_HEIGHT);
        frame.setFill(Color.TRANSPARENT);

        Group icon = new Group(frame, line);
        if (end != null) {
            icon.getChildren().add(end);
        }
        return icon;
    }

    /** Flèche simple ouverte (association, dépendance). */
    private Node openArrow() {
        double y = LINK_ICON_HEIGHT / 2;
        Polyline arrow = new Polyline(
                ICON_WIDTH - ARROW_SIZE, y - ARROW_SIZE * 0.6,
                ICON_WIDTH, y,
                ICON_WIDTH - ARROW_SIZE, y + ARROW_SIZE * 0.6);
        arrow.setStroke(DiagramStyle.OUTLINE);
        arrow.setStrokeWidth(1.5);
        return arrow;
    }

    /** Triangle vide (héritage, implémentation). */
    private Node triangle() {
        double y = LINK_ICON_HEIGHT / 2;
        Polygon triangle = new Polygon(
                ICON_WIDTH - TRIANGLE_LENGTH, y - 8,
                ICON_WIDTH, y,
                ICON_WIDTH - TRIANGLE_LENGTH, y + 8);
        triangle.setFill(DiagramStyle.PAPER);
        triangle.setStroke(DiagramStyle.OUTLINE);
        triangle.setStrokeWidth(1.5);
        return triangle;
    }

    /** Losange vide (agrégation) ou plein (composition). */
    private Node diamond(boolean filled) {
        double y = LINK_ICON_HEIGHT / 2;
        double half = DIAMOND_LENGTH / 2;
        Polygon diamond = new Polygon(
                ICON_WIDTH - DIAMOND_LENGTH, y,
                ICON_WIDTH - half, y - 7,
                ICON_WIDTH, y,
                ICON_WIDTH - half, y + 7);
        diamond.setFill(filled ? DiagramStyle.INK : DiagramStyle.PAPER);
        diamond.setStroke(DiagramStyle.OUTLINE);
        diamond.setStrokeWidth(1.5);
        return diamond;
    }

    private Rectangle tessera(double x, double y, Color color) {
        Rectangle tessera = new Rectangle(x, y, ICON_TESSERA, ICON_TESSERA);
        tessera.setArcWidth(2);
        tessera.setArcHeight(2);
        tessera.setFill(color);
        return tessera;
    }
}
