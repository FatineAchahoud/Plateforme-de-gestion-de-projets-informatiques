package com.team.desktop.diagrameditor.view;

import com.team.desktop.diagrameditor.model.DiagramElement;
import javafx.geometry.VPos;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.paint.CycleMethod;
import javafx.scene.paint.LinearGradient;
import javafx.scene.paint.Stop;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Rectangle;
import javafx.scene.text.Font;
import javafx.scene.text.FontPosture;
import javafx.scene.text.FontWeight;
import javafx.scene.text.Text;

/**
 * Dessin d'une forme posée sur la feuille.
 * Il affiche un DiagramElement, qui garde les données (type, position, taille, nom).
 */
public class ShapeView extends Group {

    private static final double HEADER_HEIGHT = 32;
    private static final double HEADER_HEIGHT_WITH_STEREOTYPE = 42;
    private static final double PACKAGE_TAB_WIDTH = 96;
    private static final double PACKAGE_TAB_HEIGHT = 24;
    private static final double NOTE_FOLD = 16;
    private static final double CORNER_ARC = 12;
    private static final double TESSERA_SIZE = 8;

    private final DiagramElement element;
    private Rectangle highlight;

    public ShapeView(DiagramElement element) {
        this.element = element;
        setLayoutX(element.getX());
        setLayoutY(element.getY());
        setEffect(DiagramStyle.shadow());
        draw();
    }

    public DiagramElement getElement() {
        return element;
    }

    public void setHighlighted(boolean highlighted) {
        getChildren().remove(highlight);
        highlight = null;
        if (!highlighted) {
            return;
        }
        highlight = new Rectangle(-5, -5, element.getWidth() + 10, element.getHeight() + 10);
        highlight.setArcWidth(16);
        highlight.setArcHeight(16);
        highlight.setFill(null);
        highlight.setStroke(DiagramStyle.GOLD);
        highlight.setStrokeWidth(2.5);
        highlight.setMouseTransparent(true);
        getChildren().add(highlight);
    }

    private void draw() {
        getChildren().clear();

        switch (element.getType()) {
            case CLASS -> drawClassBox(null, false, 3);
            case INTERFACE -> drawClassBox("«interface»", false, 3);
            case ABSTRACT_CLASS -> drawClassBox(null, true, 3);
            case ENUMERATION -> drawClassBox("«enumeration»", false, 2);
            case PACKAGE -> drawPackage();
            case NOTE -> drawNote();
        }
    }

    // ---------- Classe, interface, classe abstraite, énumération ----------

    /**
     * Rectangle avec un en-tête (stéréotype facultatif + nom), puis 1 ou 2 compartiments.
     */
    private void drawClassBox(String stereotype, boolean italicName, int compartments) {
        double width = element.getWidth();
        double height = element.getHeight();
        double header = stereotype == null ? HEADER_HEIGHT : HEADER_HEIGHT_WITH_STEREOTYPE;
        Color accent = DiagramStyle.accent(element.getType());

        Rectangle box = new Rectangle(width, height);
        box.setArcWidth(CORNER_ARC);
        box.setArcHeight(CORNER_ARC);
        box.setFill(new LinearGradient(0, 0, 0, 1, true, CycleMethod.NO_CYCLE,
                new Stop(header / height, DiagramStyle.tint(accent)),
                new Stop(header / height, DiagramStyle.PAPER)));
        box.setStroke(DiagramStyle.OUTLINE);
        box.setStrokeWidth(DiagramStyle.STROKE_WIDTH);
        getChildren().add(box);

        // Séparateur sous l'en-tête
        getChildren().add(separator(header, width, DiagramStyle.OUTLINE));

        // Séparateur entre attributs et méthodes
        if (compartments == 3) {
            getChildren().add(separator(header + (height - header) / 2, width, DiagramStyle.GROUT));
        }

        getChildren().add(tessera(10, (header - TESSERA_SIZE) / 2, accent));

        FontPosture posture = italicName ? FontPosture.ITALIC : FontPosture.REGULAR;
        Font nameFont = Font.font("Georgia", FontWeight.BOLD, posture, 14);

        if (stereotype == null) {
            getChildren().add(centeredText(element.getName(), nameFont, header / 2, width));
        } else {
            Font stereotypeFont = Font.font(null, FontWeight.NORMAL, FontPosture.ITALIC, 11);
            Text stereotypeText = centeredText(stereotype, stereotypeFont, 13, width);
            stereotypeText.setFill(DiagramStyle.MUTED);
            getChildren().add(stereotypeText);
            getChildren().add(centeredText(element.getName(), nameFont, 29, width));
        }
    }

    // ---------- Package ----------

    /**
     * Onglet contenant le nom, au-dessus d'un grand rectangle.
     */
    private void drawPackage() {
        double width = element.getWidth();
        double height = element.getHeight();
        Color accent = DiagramStyle.accent(element.getType());

        Rectangle tab = new Rectangle(0, 0, PACKAGE_TAB_WIDTH, PACKAGE_TAB_HEIGHT);
        tab.setArcWidth(6);
        tab.setArcHeight(6);
        tab.setFill(DiagramStyle.tint(accent));
        tab.setStroke(DiagramStyle.OUTLINE);
        tab.setStrokeWidth(DiagramStyle.STROKE_WIDTH);

        Rectangle body = new Rectangle(0, PACKAGE_TAB_HEIGHT, width, height - PACKAGE_TAB_HEIGHT);
        body.setArcWidth(CORNER_ARC);
        body.setArcHeight(CORNER_ARC);
        body.setFill(null);
        body.setStroke(DiagramStyle.OUTLINE);
        body.setStrokeWidth(DiagramStyle.STROKE_WIDTH);

        Text name = new Text(element.getName());
        name.setFont(Font.font("Georgia", FontWeight.BOLD, 12));
        name.setFill(DiagramStyle.INK);
        name.setTextOrigin(VPos.CENTER);
        name.setX(24);
        name.setY(PACKAGE_TAB_HEIGHT / 2);

        getChildren().addAll(body, tab, tessera(9, (PACKAGE_TAB_HEIGHT - TESSERA_SIZE) / 2, accent), name);
    }

    // ---------- Note ----------

    /**
     * Feuille parchemin au coin supérieur droit plié, avec le texte en haut à gauche.
     */
    private void drawNote() {
        double width = element.getWidth();
        double height = element.getHeight();

        Polygon paper = new Polygon(
                0, 0,
                width - NOTE_FOLD, 0,
                width, NOTE_FOLD,
                width, height,
                0, height);
        paper.setFill(DiagramStyle.NOTE);
        paper.setStroke(DiagramStyle.OUTLINE);
        paper.setStrokeWidth(DiagramStyle.STROKE_WIDTH);

        Polygon corner = new Polygon(
                width - NOTE_FOLD, 0,
                width - NOTE_FOLD, NOTE_FOLD,
                width, NOTE_FOLD);
        corner.setFill(DiagramStyle.NOTE_FOLD);
        corner.setStroke(DiagramStyle.OUTLINE);
        corner.setStrokeWidth(DiagramStyle.STROKE_WIDTH);

        Text text = new Text(element.getName());
        text.setFont(Font.font("Georgia", FontPosture.ITALIC, 13));
        text.setFill(DiagramStyle.INK);
        text.setTextOrigin(VPos.TOP);
        text.setX(10);
        text.setY(10);

        getChildren().addAll(paper, corner, text);
    }

    // ---------- Outils de dessin ----------

    private Line separator(double y, double width, Color color) {
        Line line = new Line(0, y, width, y);
        line.setStroke(color);
        return line;
    }

    private Rectangle tessera(double x, double y, Color color) {
        Rectangle tessera = new Rectangle(x, y, TESSERA_SIZE, TESSERA_SIZE);
        tessera.setArcWidth(3);
        tessera.setArcHeight(3);
        tessera.setFill(color);
        return tessera;
    }

    /**
     * Texte centré horizontalement, dont le milieu vertical est à centerY.
     */
    private Text centeredText(String content, Font font, double centerY, double width) {
        Text text = new Text(content);
        text.setFont(font);
        text.setFill(DiagramStyle.INK);
        text.setTextOrigin(VPos.CENTER);
        text.setX((width - text.getLayoutBounds().getWidth()) / 2);
        text.setY(centerY);
        return text;
    }
}
