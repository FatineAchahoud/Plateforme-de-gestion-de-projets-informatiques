package com.team.diagrameditor.view;

import com.team.diagrameditor.model.DiagramElement;
import javafx.geometry.VPos;
import javafx.scene.Group;
import javafx.scene.paint.Color;
import javafx.scene.shape.Line;
import javafx.scene.shape.Polygon;
import javafx.scene.shape.Polyline;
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

    private static final double HEADER_HEIGHT = 30;
    private static final double HEADER_HEIGHT_WITH_STEREOTYPE = 40;
    private static final double PACKAGE_TAB_WIDTH = 80;
    private static final double PACKAGE_TAB_HEIGHT = 20;
    private static final double NOTE_FOLD = 16;

    private static final Color SHAPE_FILL = Color.WHITE;
    private static final Color NOTE_FILL = Color.rgb(255, 250, 205);
    private static final Color SHAPE_STROKE = Color.rgb(60, 60, 60);

    private final DiagramElement element;

    public ShapeView(DiagramElement element) {
        this.element = element;
        setLayoutX(element.getX());
        setLayoutY(element.getY());
        draw();
    }

    public DiagramElement getElement() {
        return element;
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

        Rectangle box = new Rectangle(width, height);
        box.setFill(SHAPE_FILL);
        box.setStroke(SHAPE_STROKE);
        getChildren().add(box);

        // Séparateur sous l'en-tête
        getChildren().add(separator(header, width));

        // Séparateur entre attributs et méthodes
        if (compartments == 3) {
            getChildren().add(separator(header + (height - header) / 2, width));
        }

        FontPosture posture = italicName ? FontPosture.ITALIC : FontPosture.REGULAR;
        Font nameFont = Font.font(null, FontWeight.BOLD, posture, 13);

        if (stereotype == null) {
            getChildren().add(centeredText(element.getName(), nameFont, header / 2, width));
        } else {
            Font stereotypeFont = Font.font(null, FontWeight.NORMAL, FontPosture.REGULAR, 11);
            getChildren().add(centeredText(stereotype, stereotypeFont, 12, width));
            getChildren().add(centeredText(element.getName(), nameFont, 28, width));
        }
    }

    // ---------- Package ----------

    /**
     * Onglet contenant le nom, au-dessus d'un grand rectangle.
     */
    private void drawPackage() {
        double width = element.getWidth();
        double height = element.getHeight();

        Rectangle tab = new Rectangle(0, 0, PACKAGE_TAB_WIDTH, PACKAGE_TAB_HEIGHT);
        tab.setFill(SHAPE_FILL);
        tab.setStroke(SHAPE_STROKE);

        Rectangle body = new Rectangle(0, PACKAGE_TAB_HEIGHT, width, height - PACKAGE_TAB_HEIGHT);
        body.setFill(SHAPE_FILL);
        body.setStroke(SHAPE_STROKE);

        Text name = new Text(element.getName());
        name.setFont(Font.font(null, FontWeight.BOLD, 12));
        name.setTextOrigin(VPos.CENTER);
        name.setX(6);
        name.setY(PACKAGE_TAB_HEIGHT / 2);

        getChildren().addAll(body, tab, name);
    }

    // ---------- Note ----------

    /**
     * Feuille jaune pâle au coin supérieur droit plié, avec le texte en haut à gauche.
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
        paper.setFill(NOTE_FILL);
        paper.setStroke(SHAPE_STROKE);

        Polyline corner = new Polyline(
                width - NOTE_FOLD, 0,
                width - NOTE_FOLD, NOTE_FOLD,
                width, NOTE_FOLD);
        corner.setStroke(SHAPE_STROKE);

        Text text = new Text(element.getName());
        text.setFont(Font.font(null, 12));
        text.setTextOrigin(VPos.TOP);
        text.setX(8);
        text.setY(8);

        getChildren().addAll(paper, corner, text);
    }

    // ---------- Outils de dessin ----------

    private Line separator(double y, double width) {
        Line line = new Line(0, y, width, y);
        line.setStroke(SHAPE_STROKE);
        return line;
    }

    /**
     * Texte centré horizontalement, dont le milieu vertical est à centerY.
     */
    private Text centeredText(String content, Font font, double centerY, double width) {
        Text text = new Text(content);
        text.setFont(font);
        text.setTextOrigin(VPos.CENTER);
        text.setX((width - text.getLayoutBounds().getWidth()) / 2);
        text.setY(centerY);
        return text;
    }
}