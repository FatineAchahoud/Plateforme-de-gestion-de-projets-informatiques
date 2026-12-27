package com.team.desktop.diagrameditor.view;

import javafx.geometry.Point2D;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.input.ZoomEvent;

/**
 * Cadre à travers lequel on regarde la feuille de dessin.
 * Glisser : clic gauche maintenu. Zoom : molette ou pincement sur le pavé tactile.
 */
public class DrawingViewport extends ScrollPane {

    private static final double MIN_ZOOM = 0.25;
    private static final double MAX_ZOOM = 4.0;
    private static final double ZOOM_STEP = 1.1;

    private final DrawingArea drawingArea;
    private double zoom = 1.0;

    public DrawingViewport(DrawingArea drawingArea) {
        this.drawingArea = drawingArea;

        // Le Group prend en compte le zoom de la feuille pour calculer la zone à faire défiler
        setContent(new Group(drawingArea));
        setStyle("-fx-background: transparent; -fx-background-color: transparent;");

        setupPanning();
        setupZoom();
    }

    // ---------- Glisser ----------

    private void setupPanning() {
        setPannable(true);

        addEventHandler(MouseEvent.MOUSE_PRESSED, event -> {
            if (event.getButton() == MouseButton.PRIMARY) {
                setCursor(Cursor.CLOSED_HAND);
            }
        });
        addEventHandler(MouseEvent.MOUSE_RELEASED, event -> setCursor(Cursor.DEFAULT));
    }

    // ---------- Zoom ----------

    private void setupZoom() {
        // Molette, glissement à deux doigts, et pincement transmis comme "Ctrl + molette"
        addEventFilter(ScrollEvent.SCROLL, event -> {
            event.consume();

            if (event.getDeltaY() == 0 || event.getMultiplierY() == 0) {
                return;
            }
            // 1 cran de molette = 1 pas de zoom ; le pavé tactile envoie des fractions de cran
            double notches = event.getDeltaY() / event.getMultiplierY();
            zoomAt(Math.pow(ZOOM_STEP, notches), event.getSceneX(), event.getSceneY());
        });

        // Pincement transmis comme un vrai geste de zoom
        addEventFilter(ZoomEvent.ZOOM, event -> {
            event.consume();
            zoomAt(event.getZoomFactor(), event.getSceneX(), event.getSceneY());
        });
    }

    /**
     * Zoome en gardant le point situé sous la souris au même endroit à l'écran.
     */
    private void zoomAt(double factor, double sceneX, double sceneY) {
        double newZoom = clamp(zoom * factor, MIN_ZOOM, MAX_ZOOM);
        if (newZoom == zoom) {
            return;
        }

        // Point de la feuille sous la souris (indépendant du zoom)
        Point2D pointOnSheet = drawingArea.sceneToLocal(sceneX, sceneY);

        // Position de la souris dans la partie visible du cadre
        Point2D mouseInViewport = sceneToLocal(sceneX, sceneY);
        double mouseX = mouseInViewport.getX() - snappedLeftInset();
        double mouseY = mouseInViewport.getY() - snappedTopInset();

        zoom = newZoom;
        drawingArea.setScaleX(zoom);
        drawingArea.setScaleY(zoom);

        // Faire défiler pour remettre ce point de la feuille sous la souris
        double contentWidth = scaledWidth();
        double contentHeight = scaledHeight();
        double viewportWidth = getViewportBounds().getWidth();
        double viewportHeight = getViewportBounds().getHeight();

        double scrollX = pointOnSheet.getX() * zoom - mouseX;
        double scrollY = pointOnSheet.getY() * zoom - mouseY;

        if (contentWidth > viewportWidth) {
            setHvalue(clamp(scrollX / (contentWidth - viewportWidth), 0, 1));
        }
        if (contentHeight > viewportHeight) {
            setVvalue(clamp(scrollY / (contentHeight - viewportHeight), 0, 1));
        }
    }

    private double scaledWidth() {
        return DrawingArea.WIDTH * zoom;
    }

    private double scaledHeight() {
        return DrawingArea.HEIGHT * zoom;
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}