package com.team.diagrameditor;

import com.team.diagrameditor.view.DrawingArea;
import com.team.diagrameditor.view.DrawingViewport;
import com.team.diagrameditor.view.ShapePalette;
import javafx.application.Application;
import javafx.scene.Scene;
import javafx.scene.layout.BorderPane;
import javafx.stage.Stage;

public class DiagramEditorApplication extends Application {

    @Override
    public void start(Stage stage) {
        BorderPane root = new BorderPane();

        ShapePalette palette = new ShapePalette();
        root.setLeft(palette);

        DrawingArea drawingArea = new DrawingArea();

        DrawingViewport viewport = new DrawingViewport(drawingArea);
        root.setCenter(viewport);

        Scene scene = new Scene(root);

        stage.setTitle("Éditeur de diagrammes");
        stage.setScene(scene);
        stage.setMaximized(true);
        stage.show();
    }

    public static void main(String[] args) {
        launch(args);
    }
}