package com.team.desktop.diagrameditor.view;

import java.util.HashMap;
import java.util.Map;

import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.Node;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;

import com.team.desktop.diagrameditor.model.DiagramElement;
import com.team.desktop.diagrameditor.model.DiagramLink;
import com.team.desktop.diagrameditor.model.LinkType;
import com.team.desktop.diagrameditor.model.ShapeType;
import javafx.scene.input.Dragboard;
import javafx.scene.input.TransferMode;

/**
 * Zone de dessin : une grande feuille quadrillée sur laquelle
 * les formes du diagramme seront posées.
 */
public class DrawingArea extends Pane {

    public static final double GRID_SIZE = 20;
    public static final double WIDTH = 5000;
    public static final double HEIGHT = 5000;

    private static final int MAJOR_GRID_EVERY = 5;

    private final Group packageLayer = new Group();
    private final Group linkLayer = new Group();
    private final Group shapeLayer = new Group();
    private final Map<String, ShapeView> shapeViews = new HashMap<>();

    private LinkType activeLinkType;
    private ShapeView linkSource;

    public DrawingArea() {
        setPrefSize(WIDTH, HEIGHT);
        setMinSize(WIDTH, HEIGHT);
        setMaxSize(WIDTH, HEIGHT);
        setBackground(new Background(new BackgroundFill(DiagramStyle.SHEET, null, null)));

        getChildren().addAll(createGrid(GRID_SIZE, DiagramStyle.GRID),
                createGrid(GRID_SIZE * MAJOR_GRID_EVERY, DiagramStyle.GRID_MAJOR),
                packageLayer, linkLayer, shapeLayer);

        setupDrop();
        setupLinkTool();
    }

    /**
     * Construit tout le quadrillage dans une seule forme (Path),
     * plus léger que des centaines de lignes séparées.
     */
    private Path createGrid(double step, Color color) {
        Path grid = new Path();

        for (double x = 0; x <= WIDTH; x += step) {
            grid.getElements().addAll(new MoveTo(x, 0), new LineTo(x, HEIGHT));
        }
        for (double y = 0; y <= HEIGHT; y += step) {
            grid.getElements().addAll(new MoveTo(0, y), new LineTo(WIDTH, y));
        }

        grid.setStroke(color);
        grid.setStrokeWidth(1);
        grid.setMouseTransparent(true);

        return grid;
    }

    private void setupDrop() {
        // Pendant le survol : on accepte uniquement les formes venant de la palette
        setOnDragOver(event -> {
            if (event.getDragboard().hasContent(ShapePalette.SHAPE_TYPE_FORMAT)) {
                event.acceptTransferModes(TransferMode.COPY);
            }
            event.consume();
        });

        // Au relâchement : on crée la forme, aimantée à la grille
        setOnDragDropped(event -> {
            Dragboard dragboard = event.getDragboard();
            boolean success = false;

            if (dragboard.hasContent(ShapePalette.SHAPE_TYPE_FORMAT)) {
                String typeName = (String) dragboard.getContent(ShapePalette.SHAPE_TYPE_FORMAT);
                ShapeType type = ShapeType.valueOf(typeName);

                DiagramElement element = new DiagramElement(type, 0, 0);
                element.setX(clamp(snapToGrid(event.getX()), 0, WIDTH - element.getWidth()));
                element.setY(clamp(snapToGrid(event.getY()), 0, HEIGHT - element.getHeight()));
                element.setPackageId(findContainingPackage(element));

                addShape(element);
                success = true;
            }

            event.setDropCompleted(success);
            event.consume();
        });
    }

    private void addShape(DiagramElement element) {
        ShapeView view = new ShapeView(element);
        shapeViews.put(element.getId(), view);
        if (element.getType() == ShapeType.PACKAGE) {
            packageLayer.getChildren().add(view);
        } else {
            shapeLayer.getChildren().add(view);
        }
    }

    private String findContainingPackage(DiagramElement element) {
        DiagramElement best = null;
        for (Node node : packageLayer.getChildren()) {
            DiagramElement candidate = ((ShapeView) node).getElement();
            if (contains(candidate, element)
                    && (best == null || area(candidate) < area(best))) {
                best = candidate;
            }
        }
        return best == null ? null : best.getId();
    }

    private static boolean contains(DiagramElement outer, DiagramElement inner) {
        return inner.getX() >= outer.getX()
                && inner.getY() >= outer.getY()
                && inner.getX() + inner.getWidth() <= outer.getX() + outer.getWidth()
                && inner.getY() + inner.getHeight() <= outer.getY() + outer.getHeight();
    }

    private static double area(DiagramElement element) {
        return element.getWidth() * element.getHeight();
    }

    public void setActiveLinkType(LinkType type) {
        activeLinkType = type;
        clearLinkSource();
        setCursor(type == null ? null : Cursor.CROSSHAIR);
    }

    private void setupLinkTool() {
        addEventHandler(MouseEvent.MOUSE_CLICKED, event -> {
            if (activeLinkType == null
                    || event.getButton() != MouseButton.PRIMARY
                    || !event.isStillSincePress()) {
                return;
            }
            handleLinkClick(findShape(event.getPickResult().getIntersectedNode()));
            event.consume();
        });
    }

    private void handleLinkClick(ShapeView clicked) {
        if (clicked == null) {
            clearLinkSource();
            return;
        }
        if (linkSource == null) {
            linkSource = clicked;
            linkSource.setHighlighted(true);
            return;
        }
        if (clicked == linkSource && !activeLinkType.allowsReflexive()) {
            return;
        }
        addLink(new DiagramLink(activeLinkType,
                linkSource.getElement().getId(), clicked.getElement().getId()));
        clearLinkSource();
    }

    private void clearLinkSource() {
        if (linkSource != null) {
            linkSource.setHighlighted(false);
            linkSource = null;
        }
    }

    private ShapeView findShape(Node node) {
        while (node != null && node != this) {
            if (node instanceof ShapeView shape) {
                return shape;
            }
            node = node.getParent();
        }
        return null;
    }

    private void addLink(DiagramLink link) {
        DiagramElement source = shapeViews.get(link.getSourceId()).getElement();
        DiagramElement target = shapeViews.get(link.getTargetId()).getElement();
        linkLayer.getChildren().add(new LinkView(link, source, target));
    }

    private static double snapToGrid(double value) {
        return Math.round(value / GRID_SIZE) * GRID_SIZE;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}