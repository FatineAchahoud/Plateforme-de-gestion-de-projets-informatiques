package com.team.desktop.diagrameditor.view;

import java.util.function.Consumer;

import com.team.desktop.diagrameditor.model.ShapeType;
import javafx.geometry.Bounds;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.TextArea;
import javafx.scene.control.TextField;
import javafx.scene.control.TextInputControl;
import javafx.scene.input.KeyCode;
import javafx.scene.input.KeyEvent;
import javafx.scene.input.MouseEvent;
import javafx.scene.layout.Pane;
import javafx.scene.paint.Color;
import javafx.scene.text.Font;

public class TextEditor {

    private static final int EXTRA_COLUMNS = 3;

    private final Pane layer;
    private final Consumer<ShapeView> onChanged;

    private ShapeView shape;
    private TextZone zone;
    private TextInputControl field;

    public TextEditor(Pane layer, Consumer<ShapeView> onChanged) {
        this.layer = layer;
        this.onChanged = onChanged;
    }

    public boolean isEditing() {
        return field != null;
    }

    public boolean owns(Node node) {
        while (node != null) {
            if (node == field) {
                return true;
            }
            node = node.getParent();
        }
        return false;
    }

    public void start(ShapeView shape, TextZone zone) {
        commit();
        this.shape = shape;
        this.zone = zone;

        ShapeType type = shape.getElement().getType();
        TextInputControl input = zone.isMultiLine(type) ? createArea() : createField(shape.centersText());
        input.getStyleClass().add("diagram-text-editor");
        input.setStyle(style(shape.fontOf(zone)));
        input.setText(shape.getText(zone));

        Bounds bounds = shape.zoneBounds(zone);
        input.setMinSize(bounds.getWidth(), bounds.getHeight());
        input.relocate(shape.getLayoutX() + bounds.getMinX(), shape.getLayoutY() + bounds.getMinY());

        input.addEventFilter(KeyEvent.KEY_PRESSED, event -> {
            if (event.getCode() == KeyCode.ESCAPE) {
                cancel();
                event.consume();
            }
        });
        input.addEventHandler(MouseEvent.ANY, MouseEvent::consume);
        input.focusedProperty().addListener((observable, wasFocused, focused) -> {
            if (!focused && input == field) {
                commit();
            }
        });
        input.textProperty().addListener((observable, oldText, newText) -> fit());

        field = input;
        fit();
        layer.getChildren().add(input);
        input.applyCss();
        input.requestFocus();
        input.selectAll();
    }

    public void commit() {
        if (field == null) {
            return;
        }
        String text = field.getText();
        ShapeView target = shape;
        TextZone targetZone = zone;
        close();
        target.applyText(targetZone, text);
        onChanged.accept(target);
    }

    public void cancel() {
        close();
    }

    private void close() {
        TextInputControl input = field;
        field = null;
        shape = null;
        zone = null;
        layer.getChildren().remove(input);
    }

    private TextArea createArea() {
        TextArea area = new TextArea();
        area.setWrapText(false);
        return area;
    }

    private TextField createField(boolean centered) {
        TextField textField = new TextField();
        if (centered) {
            textField.setAlignment(Pos.CENTER);
        }
        textField.setOnAction(event -> commit());
        return textField;
    }

    private void fit() {
        String[] lines = field.getText().split("\n", -1);
        int longest = 1;
        for (String line : lines) {
            longest = Math.max(longest, line.length());
        }

        if (field instanceof TextArea area) {
            area.setPrefRowCount(lines.length);
            area.setPrefColumnCount(longest + EXTRA_COLUMNS);
        } else if (field instanceof TextField textField) {
            textField.setPrefColumnCount(longest + EXTRA_COLUMNS);
        }
    }

    private static String style(Font font) {
        String fontStyle = font.getStyle().toLowerCase();
        return "-fx-font-family: '" + font.getFamily() + "';"
                + "-fx-font-size: " + font.getSize() + "px;"
                + "-fx-font-weight: " + (fontStyle.contains("bold") ? "bold" : "normal") + ";"
                + "-fx-font-style: " + (fontStyle.contains("italic") ? "italic" : "normal") + ";"
                + "-fx-text-fill: " + css(DiagramStyle.INK) + ";"
                + "-fx-control-inner-background: " + css(DiagramStyle.PAPER) + ";"
                + "-fx-background-color: " + css(DiagramStyle.GOLD) + ", " + css(DiagramStyle.PAPER) + ";"
                + "-fx-background-insets: 0, 1.5;"
                + "-fx-background-radius: 5, 4;"
                + "-fx-border-color: transparent;"
                + "-fx-highlight-fill: " + css(DiagramStyle.PAPER.interpolate(DiagramStyle.GOLD, 0.45)) + ";"
                + "-fx-highlight-text-fill: " + css(DiagramStyle.INK) + ";"
                + "-fx-padding: 2 6;"
                + "-fx-focus-color: transparent;"
                + "-fx-faint-focus-color: transparent;";
    }

    private static String css(Color color) {
        return String.format("#%02x%02x%02x",
                Math.round(color.getRed() * 255),
                Math.round(color.getGreen() * 255),
                Math.round(color.getBlue() * 255));
    }
}