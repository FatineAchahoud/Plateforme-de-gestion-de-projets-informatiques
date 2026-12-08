package com.team.diagrameditor.view;

import javafx.scene.layout.Background;
import javafx.scene.layout.BackgroundFill;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.shape.LineTo;
import javafx.scene.shape.MoveTo;
import javafx.scene.shape.Path;

import com.team.diagrameditor.model.DiagramElement;
import com.team.diagrameditor.model.ShapeType;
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

    private static final Color BACKGROUND_COLOR = Color.WHITE;
    private static final Color GRID_COLOR = Color.rgb(225, 225, 225);

    public DrawingArea() {
        setPrefSize(WIDTH, HEIGHT);
        setMinSize(WIDTH, HEIGHT);
        setMaxSize(WIDTH, HEIGHT);
        setBackground(new Background(new BackgroundFill(BACKGROUND_COLOR, null, null)));

        getChildren().add(createGrid());

        setupDrop();
    }

    /**
     * Construit tout le quadrillage dans une seule forme (Path),
     * plus léger que des centaines de lignes séparées.
     */
    private Path createGrid() {
        Path grid = new Path();

        for (double x = 0; x <= WIDTH; x += GRID_SIZE) {
            grid.getElements().addAll(new MoveTo(x, 0), new LineTo(x, HEIGHT));
        }
        for (double y = 0; y <= HEIGHT; y += GRID_SIZE) {
            grid.getElements().addAll(new MoveTo(0, y), new LineTo(WIDTH, y));
        }

        grid.setStroke(GRID_COLOR);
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

                addShape(element);
                success = true;
            }

            event.setDropCompleted(success);
            event.consume();
        });
    }

    private void addShape(DiagramElement element) {
        getChildren().add(new ShapeView(element));
    }

    private static double snapToGrid(double value) {
        return Math.round(value / GRID_SIZE) * GRID_SIZE;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
    
}