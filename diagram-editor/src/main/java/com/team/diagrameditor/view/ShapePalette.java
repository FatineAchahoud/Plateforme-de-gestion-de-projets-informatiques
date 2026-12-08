package com.team.diagrameditor.view;

import com.team.diagrameditor.model.LinkType;
import com.team.diagrameditor.model.ShapeType;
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
import javafx.scene.shape.Line;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;
import javafx.scene.SnapshotParameters;
import javafx.scene.image.WritableImage;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;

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

    private static final Color PALETTE_BACKGROUND = Color.rgb(245, 245, 245);
    private static final Color PALETTE_BORDER = Color.rgb(210, 210, 210);
    private static final Color ITEM_HOVER = Color.rgb(225, 235, 250);
    private static final Color SHAPE_FILL = Color.WHITE;
    private static final Color SHAPE_STROKE = Color.rgb(60, 60, 60);

    public static final DataFormat SHAPE_TYPE_FORMAT = new DataFormat("application/x-diagram-shape-type");

    public ShapePalette() {
        VBox content = new VBox(8);
        content.setPadding(new Insets(12));
        content.setAlignment(Pos.TOP_CENTER);
        content.setBackground(new Background(new BackgroundFill(PALETTE_BACKGROUND, null, null)));

        Label title = new Label("Diagramme de classes");
        title.setFont(Font.font(null, FontWeight.BOLD, 14));
        title.setPadding(new Insets(0, 0, 6, 0));
        content.getChildren().add(title);

        for (ShapeType type : ShapeType.values()) {
            Node icon = createShapeIcon(type);
            Node item = createItem(icon, type.getLabel());
            makeDraggable(item, icon, type);
            content.getChildren().add(item);
        }
        for (LinkType type : LinkType.values()) {
            content.getChildren().add(createItem(createLinkIcon(type), type.getLabel()));
        }

        setContent(content);
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);
        setVbarPolicy(ScrollBarPolicy.AS_NEEDED);

        setPrefWidth(PALETTE_WIDTH);
        setMinWidth(PALETTE_WIDTH);
        setStyle("-fx-background: #f5f5f5; -fx-background-color: transparent;");
        setBackground(new Background(new BackgroundFill(PALETTE_BACKGROUND, null, null)));
        setBorder(new Border(new BorderStroke(PALETTE_BORDER, BorderStrokeStyle.SOLID,
                null, new BorderWidths(0, 1, 0, 0))));
    }

    // ---------- Un élément de la palette : icône + nom en dessous ----------

    private Node createItem(Node icon, String label) {
        Label name = new Label(label);

        VBox item = new VBox(6, icon, name);
        item.setAlignment(Pos.CENTER);
        item.setPadding(new Insets(10));
        item.setMaxWidth(Double.MAX_VALUE);
        item.setCursor(Cursor.HAND);

        Background normal = Background.EMPTY;
        Background hover = new Background(new BackgroundFill(ITEM_HOVER, new CornerRadii(6), null));
        item.setOnMouseEntered(event -> item.setBackground(hover));
        item.setOnMouseExited(event -> item.setBackground(normal));

        return item;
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
            case CLASS -> classIcon(null, false, 3);
            case INTERFACE -> classIcon("«interface»", false, 3);
            case ABSTRACT_CLASS -> classIcon("Abstraite", true, 3);
            case ENUMERATION -> classIcon("«enum»", false, 2);
            case PACKAGE -> packageIcon();
            case NOTE -> noteIcon();
        };
    }

    /**
     * Rectangle découpé en compartiments, avec un texte facultatif dans le premier.
     */
    private Node classIcon(String headerText, boolean italic, int compartments) {
        Group icon = new Group();

        Rectangle box = new Rectangle(ICON_WIDTH, ICON_HEIGHT);
        box.setFill(SHAPE_FILL);
        box.setStroke(SHAPE_STROKE);
        icon.getChildren().add(box);

        double compartmentHeight = ICON_HEIGHT / compartments;
        for (int i = 1; i < compartments; i++) {
            double y = compartmentHeight * i;
            Line separator = new Line(0, y, ICON_WIDTH, y);
            separator.setStroke(SHAPE_STROKE);
            icon.getChildren().add(separator);
        }

        if (headerText != null) {
            Text text = new Text(headerText);
            text.setFont(Font.font(null, italic ? FontPosture.ITALIC : FontPosture.REGULAR, 9));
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

        Rectangle tab = new Rectangle(0, 0, tabWidth, tabHeight);
        tab.setFill(SHAPE_FILL);
        tab.setStroke(SHAPE_STROKE);

        Rectangle body = new Rectangle(0, tabHeight, ICON_WIDTH, ICON_HEIGHT - tabHeight);
        body.setFill(SHAPE_FILL);
        body.setStroke(SHAPE_STROKE);

        return new Group(tab, body);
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
        paper.setFill(SHAPE_FILL);
        paper.setStroke(SHAPE_STROKE);

        Polyline corner = new Polyline(
                ICON_WIDTH - fold, 0,
                ICON_WIDTH - fold, fold,
                ICON_WIDTH, fold);
        corner.setStroke(SHAPE_STROKE);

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
        line.setStroke(SHAPE_STROKE);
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
        arrow.setStroke(SHAPE_STROKE);
        return arrow;
    }

    /** Triangle vide (héritage, implémentation). */
    private Node triangle() {
        double y = LINK_ICON_HEIGHT / 2;
        Polygon triangle = new Polygon(
                ICON_WIDTH - TRIANGLE_LENGTH, y - 8,
                ICON_WIDTH, y,
                ICON_WIDTH - TRIANGLE_LENGTH, y + 8);
        triangle.setFill(SHAPE_FILL);
        triangle.setStroke(SHAPE_STROKE);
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
        diamond.setFill(filled ? SHAPE_STROKE : SHAPE_FILL);
        diamond.setStroke(SHAPE_STROKE);
        return diamond;
    }
}