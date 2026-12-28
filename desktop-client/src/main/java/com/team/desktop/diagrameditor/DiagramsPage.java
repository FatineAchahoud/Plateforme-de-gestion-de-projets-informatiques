package com.team.desktop.diagrameditor;

import com.team.desktop.diagrameditor.api.DiagramApi;

import javafx.scene.Scene;
import javafx.scene.input.KeyEvent;
import javafx.scene.layout.StackPane;

public class DiagramsPage extends StackPane {

    private final DiagramEditorView editorView;

    public DiagramsPage(DiagramApi api) {
        this.editorView = new DiagramEditorView(api);
        getChildren().setAll(editorView);

        sceneProperty().addListener((observable, oldScene, newScene) -> {
            if (newScene != null) {
                installShortcuts(newScene);
            }
        });
    }

    private void installShortcuts(Scene scene) {
        scene.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (isShowing()) {
                editorView.handleKeyPressed(event);
            }
        });
        scene.addEventFilter(KeyEvent.KEY_RELEASED, event -> {
            if (isShowing()) {
                editorView.handleKeyReleased(event);
            }
        });
    }

    private boolean isShowing() {
        return getScene() != null && getParent() != null && isVisible();
    }
}
