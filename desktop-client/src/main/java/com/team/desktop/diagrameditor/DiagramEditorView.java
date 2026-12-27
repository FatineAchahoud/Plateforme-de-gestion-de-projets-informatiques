package com.team.desktop.diagrameditor;

import com.team.desktop.diagrameditor.view.DrawingArea;
import com.team.desktop.diagrameditor.view.DrawingViewport;
import com.team.desktop.diagrameditor.view.ShapePalette;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.BorderPane;

public class DiagramEditorView extends BorderPane {

    public DiagramEditorView() {
        getStyleClass().add("diagram-editor");
        getStylesheets().add(getClass().getResource("/com/team/desktop/diagrameditor/diagram-editor.css").toExternalForm());

        ShapePalette palette = new ShapePalette();
        DrawingArea drawingArea = new DrawingArea();
        palette.setOnLinkToolChanged(drawingArea::setActiveLinkType);

        setLeft(palette);
        setCenter(new DrawingViewport(drawingArea));

        sceneProperty().addListener((observable, oldScene, newScene) -> {
            if (newScene != null) {
                newScene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
                    if (event.getCode() == KeyCode.ESCAPE && isVisible()) {
                        palette.clearLinkTool();
                    }
                });
            }
        });
    }
}