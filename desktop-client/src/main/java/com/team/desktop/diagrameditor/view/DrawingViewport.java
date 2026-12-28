package com.team.desktop.diagrameditor.view;

import javafx.beans.property.ReadOnlyDoubleProperty;
import javafx.beans.property.ReadOnlyDoubleWrapper;
import javafx.geometry.Bounds;
import javafx.geometry.Point2D;
import javafx.scene.Cursor;
import javafx.scene.Group;
import javafx.scene.control.ScrollPane;
import javafx.scene.input.MouseButton;
import javafx.scene.input.MouseEvent;
import javafx.scene.input.ScrollEvent;
import javafx.scene.input.ZoomEvent;

public class DrawingViewport extends ScrollPane {

    private static final double MIN_ZOOM = 0.25;
    private static final double MAX_ZOOM = 4.0;
    private static final double ZOOM_STEP = 1.1;

    private final DrawingArea drawingArea;
    private final ReadOnlyDoubleWrapper zoom = new ReadOnlyDoubleWrapper(1.0);
    private boolean panMode;

    public DrawingViewport(DrawingArea drawingArea) {
        this.drawingArea = drawingArea;

        setContent(new Group(drawingArea));
        setStyle("-fx-background: transparent; -fx-background-color: transparent;");
        setPannable(false);

        setupPanning();
        setupZoom();
    }

    public void setPanMode(boolean panMode) {
        if (this.panMode == panMode) {
            return;
        }
        this.panMode = panMode;
        setPannable(panMode);
        drawingArea.setPanning(panMode);
        setCursor(panMode ? Cursor.OPEN_HAND : null);
    }

    public ReadOnlyDoubleProperty zoomProperty() {
        return zoom.getReadOnlyProperty();
    }

    public void zoomIn() {
        zoomAtCenter(ZOOM_STEP * ZOOM_STEP);
    }

    public void zoomOut() {
        zoomAtCenter(1 / (ZOOM_STEP * ZOOM_STEP));
    }

    public void resetZoom() {
        zoomAtCenter(1.0 / zoom.get());
    }

    public void scrollToTopLeft() {
        setHvalue(0);
        setVvalue(0);
    }

    private void zoomAtCenter(double factor) {
        Bounds bounds = localToScene(getLayoutBounds());
        zoomAt(factor, bounds.getCenterX(), bounds.getCenterY());
    }

    private void setupPanning() {
        addEventFilter(MouseEvent.MOUSE_PRESSED, event -> {
            if (panMode && event.getButton() == MouseButton.PRIMARY) {
                setCursor(Cursor.CLOSED_HAND);
            }
        });
        addEventFilter(MouseEvent.MOUSE_RELEASED, event -> setCursor(panMode ? Cursor.OPEN_HAND : null));
    }

    private void setupZoom() {
        addEventFilter(ScrollEvent.SCROLL, event -> {
            event.consume();
            if (event.getDeltaY() == 0 || event.getMultiplierY() == 0) {
                return;
            }
            double notches = event.getDeltaY() / event.getMultiplierY();
            zoomAt(Math.pow(ZOOM_STEP, notches), event.getSceneX(), event.getSceneY());
        });

        addEventFilter(ZoomEvent.ZOOM, event -> {
            event.consume();
            zoomAt(event.getZoomFactor(), event.getSceneX(), event.getSceneY());
        });
    }

    private void zoomAt(double factor, double sceneX, double sceneY) {
        double current = zoom.get();
        double newZoom = clamp(current * factor, MIN_ZOOM, MAX_ZOOM);
        if (newZoom == current) {
            return;
        }

        Point2D pointOnSheet = drawingArea.sceneToLocal(sceneX, sceneY);
        Point2D mouseInViewport = sceneToLocal(sceneX, sceneY);
        double mouseX = mouseInViewport.getX() - snappedLeftInset();
        double mouseY = mouseInViewport.getY() - snappedTopInset();

        zoom.set(newZoom);
        drawingArea.setScaleX(newZoom);
        drawingArea.setScaleY(newZoom);
        layout();

        double contentWidth = DrawingArea.WIDTH * newZoom;
        double contentHeight = DrawingArea.HEIGHT * newZoom;
        double viewportWidth = getViewportBounds().getWidth();
        double viewportHeight = getViewportBounds().getHeight();

        double scrollX = pointOnSheet.getX() * newZoom - mouseX;
        double scrollY = pointOnSheet.getY() * newZoom - mouseY;

        if (contentWidth > viewportWidth) {
            setHvalue(clamp(scrollX / (contentWidth - viewportWidth), 0, 1));
        }
        if (contentHeight > viewportHeight) {
            setVvalue(clamp(scrollY / (contentHeight - viewportHeight), 0, 1));
        }
    }

    private static double clamp(double value, double min, double max) {
        return Math.max(min, Math.min(max, value));
    }
}
