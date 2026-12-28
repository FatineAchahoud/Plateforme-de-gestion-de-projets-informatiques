package com.team.desktop.diagrameditor.view;

import java.util.function.Consumer;

import com.team.desktop.diagrameditor.model.DiagramElement;
import com.team.desktop.diagrameditor.model.DiagramKind;
import com.team.desktop.diagrameditor.model.LinkEnd;
import com.team.desktop.diagrameditor.model.LinkType;
import com.team.desktop.diagrameditor.model.ShapeType;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.SnapshotParameters;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.image.WritableImage;
import javafx.scene.input.ClipboardContent;
import javafx.scene.input.DataFormat;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Border;
import javafx.scene.layout.BorderStroke;
import javafx.scene.layout.BorderStrokeStyle;
import javafx.scene.layout.BorderWidths;
import javafx.scene.layout.CornerRadii;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Polyline;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.Text;

public class ShapePalette extends ScrollPane {

    public static final DataFormat SHAPE_TYPE_FORMAT = new DataFormat("application/x-diagram-shape-type");

    private static final double PALETTE_WIDTH = 220;
    private static final double ICON_WIDTH = 90;
    private static final double ICON_HEIGHT = 60;
    private static final double LINK_ICON_HEIGHT = 28;
    private static final double TILE_RADIUS = 12;

    private static final CornerRadii TILE_RADII = new CornerRadii(TILE_RADIUS);
    private static final Background NORMAL_BACKGROUND =
            new Background(new BackgroundFill(Color.web("#fffdf9"), TILE_RADII, null));
    private static final Background ACTIVE_BACKGROUND =
            new Background(new BackgroundFill(DiagramStyle.tint(DiagramStyle.GOLD), TILE_RADII, null));
    private static final Border NORMAL_BORDER =
            new Border(new BorderStroke(Color.web("#e9dfce"), BorderStrokeStyle.SOLID, TILE_RADII, BorderWidths.DEFAULT));
    private static final Border ACTIVE_BORDER =
            new Border(new BorderStroke(DiagramStyle.GOLD, BorderStrokeStyle.SOLID, TILE_RADII, new BorderWidths(1.5)));

    private final VBox content = new VBox(10);
    private Consumer<LinkType> onLinkToolChanged = type -> { };
    private Consumer<ShapeType> onShapeToolChanged = type -> { };
    private VBox activeLinkItem;
    private VBox activeShapeItem;
    private ShapeType activeShapeType;
    private LinkType activeLinkType;

    public ShapePalette() {
        content.setPadding(new Insets(20, 16, 20, 16));
        content.setAlignment(Pos.TOP_CENTER);
        content.setBackground(new Background(new BackgroundFill(Color.web("#f8f2e7"), null, null)));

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

        show(DiagramKind.CLASS);
    }

    public void show(DiagramKind kind) {
        activeLinkItem = null;
        activeLinkType = null;
        activeShapeItem = null;
        activeShapeType = null;
        content.getChildren().clear();

        Label title = new Label(kind.getLabel());
        title.getStyleClass().add("diagram-palette-title");
        title.setWrapText(true);
        Rectangle rule = new Rectangle(48, 2, DiagramStyle.GOLD);
        VBox header = new VBox(8, title, rule);
        header.setAlignment(Pos.CENTER);
        header.setPadding(new Insets(0, 0, 8, 0));
        content.getChildren().add(header);

        content.getChildren().add(sectionLabel("Formes"));
        for (ShapeType type : kind.getShapeTypes()) {
            Node icon = createShapeIcon(type);
            VBox item = createItem(icon, type.getLabel());
            makeDraggable(item, icon, type);
            makeShapeTool(item, type);
            content.getChildren().add(item);
        }

        content.getChildren().add(sectionLabel("Liens"));
        for (LinkType type : kind.getLinkTypes()) {
            VBox item = createItem(createLinkIcon(type), type.getLabel());
            makeLinkTool(item, type);
            content.getChildren().add(item);
        }
    }

    public void setOnLinkToolChanged(Consumer<LinkType> listener) {
        onLinkToolChanged = listener;
    }

    public void setOnShapeToolChanged(Consumer<ShapeType> listener) {
        onShapeToolChanged = listener;
    }

    public void clearShapeTool() {
        VBox previous = activeShapeItem;
        activeShapeItem = null;
        activeShapeType = null;
        if (previous != null) {
            applyLook(previous);
        }
        onShapeToolChanged.accept(null);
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

    private Label sectionLabel(String text) {
        Label label = new Label(text.toUpperCase());
        label.getStyleClass().add("diagram-palette-section");
        label.setMaxWidth(Double.MAX_VALUE);
        return label;
    }

    private VBox createItem(Node icon, String label) {
        Label name = new Label(label);
        name.setWrapText(true);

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
        boolean active = item == activeLinkItem || item == activeShapeItem;
        boolean hovered = item.isHover();
        item.setBackground(active ? ACTIVE_BACKGROUND : NORMAL_BACKGROUND);
        item.setBorder(active || hovered ? ACTIVE_BORDER : NORMAL_BORDER);
        item.setEffect(hovered ? DiagramStyle.hoverShadow() : null);
    }

    private void makeLinkTool(VBox item, LinkType type) {
        item.setOnMouseClicked(event -> {
            clearShapeTool();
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

    private void makeShapeTool(VBox item, ShapeType type) {
        item.setOnMouseClicked(event -> {
            if (!event.isStillSincePress()) {
                return;
            }
            clearLinkTool();
            if (activeShapeType == type) {
                clearShapeTool();
                return;
            }
            VBox previous = activeShapeItem;
            activeShapeItem = item;
            activeShapeType = type;
            if (previous != null) {
                applyLook(previous);
            }
            applyLook(item);
            onShapeToolChanged.accept(type);
        });
    }

    //Glisser-Deposer

    private void makeDraggable(Node item, Node icon, ShapeType type) {
        item.setOnDragDetected(event -> {
            Dragboard dragboard = item.startDragAndDrop(TransferMode.COPY);

            ClipboardContent clipboard = new ClipboardContent();
            clipboard.put(SHAPE_TYPE_FORMAT, type.name());
            dragboard.setContent(clipboard);

            SnapshotParameters parameters = new SnapshotParameters();
            parameters.setFill(Color.TRANSPARENT);
            WritableImage ghost = icon.snapshot(parameters, null);
            dragboard.setDragView(ghost, ghost.getWidth() / 2, ghost.getHeight() / 2);

            event.consume();
        });
    }

    private Node createShapeIcon(ShapeType type) {
        DiagramElement element = new DiagramElement(type, 0, 0);
        if (element.getHeight() > element.getWidth() * 1.6) {
            element.setHeight(element.getWidth() * 1.4);
        }
        ShapeView preview = new ShapeView(element);
        preview.setEffect(null);
        preview.setMouseTransparent(true);

        double scale = Math.min(1, Math.min(ICON_WIDTH / element.getWidth(), ICON_HEIGHT / element.getHeight()));
        preview.setScaleX(scale);
        preview.setScaleY(scale);

        StackPane frame = new StackPane(new Group(preview));
        frame.setPrefSize(ICON_WIDTH, ICON_HEIGHT);
        frame.setMinSize(ICON_WIDTH, ICON_HEIGHT);
        frame.setMaxSize(ICON_WIDTH, ICON_HEIGHT);
        return frame;
    }

    private Node createLinkIcon(LinkType type) {
        double y = LINK_ICON_HEIGHT - 8;
        LinkEnd end = type.getEnd();

        Rectangle frame = new Rectangle(ICON_WIDTH, LINK_ICON_HEIGHT);
        frame.setFill(Color.TRANSPARENT);
        Group icon = new Group(frame);

        Line line = new Line(0, y, ICON_WIDTH - end.getLength(), y);
        line.setStroke(DiagramStyle.OUTLINE);
        line.setStrokeWidth(1.5);
        if (type.isDashed()) {
            line.getStrokeDashArray().addAll(6.0, 4.0);
        }
        icon.getChildren().add(line);

        Node decoration = switch (end) {
            case NONE -> null;
            case OPEN_ARROW -> outline(new Polyline(ICON_WIDTH - 10, y - 6, ICON_WIDTH, y, ICON_WIDTH - 10, y + 6), null);
            case FILLED_ARROW -> outline(new Polygon(ICON_WIDTH, y, ICON_WIDTH - 12, y - 5, ICON_WIDTH - 12, y + 5), DiagramStyle.OUTLINE);
            case TRIANGLE -> outline(new Polygon(ICON_WIDTH, y, ICON_WIDTH - 14, y - 8, ICON_WIDTH - 14, y + 8), DiagramStyle.PAPER);
            case DIAMOND -> outline(diamond(y), DiagramStyle.PAPER);
            case FILLED_DIAMOND -> outline(diamond(y), DiagramStyle.INK);
        };
        if (decoration != null) {
            icon.getChildren().add(decoration);
        }

        if (type.getStereotype() != null) {
            Text stereotype = new Text(type.getStereotype());
            stereotype.setFont(Font.font("Georgia", FontPosture.ITALIC, 10));
            stereotype.setFill(DiagramStyle.MUTED);
            stereotype.setX((ICON_WIDTH - stereotype.getLayoutBounds().getWidth()) / 2);
            stereotype.setY(y - 6);
            icon.getChildren().add(stereotype);
        }
        return icon;
    }

    private static Polygon diamond(double y) {
        return new Polygon(ICON_WIDTH - 24, y, ICON_WIDTH - 12, y - 7, ICON_WIDTH, y, ICON_WIDTH - 12, y + 7);
    }

    private static Node outline(javafx.scene.shape.Shape shape, Color fill) {
        shape.setFill(fill);
        shape.setStroke(DiagramStyle.OUTLINE);
        shape.setStrokeWidth(1.5);
        return shape;
    }
}
