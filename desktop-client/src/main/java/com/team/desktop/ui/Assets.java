package com.team.desktop.ui;

import java.io.InputStream;
import java.net.URL;

import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.shape.Circle;
import javafx.scene.text.Font;

/* Accès aux images et aux polices de l'identité Tesserae (dossier resources/com/team/desktop) */
public final class Assets {

    private static final String IMAGES = "/com/team/desktop/images/";
    private static final String FONTS = "/com/team/desktop/fonts/";
    private static final String[] FONT_FILES = {
            "Cinzel-Regular.ttf",
            "Cinzel-SemiBold.ttf",
            "CormorantGaramond-Regular.ttf",
            "CormorantGaramond-Italic.ttf",
            "CormorantGaramond-SemiBold.ttf"
    };

    private Assets() {
    }

    /* Image en taille réelle (null si le fichier manque : l'interface reste utilisable) */
    public static Image image(String name) {
        URL url = Assets.class.getResource(IMAGES + name);
        return url == null ? null : new Image(url.toExternalForm());
    }

    /* Image réduite au chargement : économise la mémoire pour les petits affichages */
    public static Image image(String name, double size) {
        URL url = Assets.class.getResource(IMAGES + name);
        return url == null ? null : new Image(url.toExternalForm(), size, size, true, true);
    }

    /* Un médaillon rond : l'image est découpée en cercle pour cacher ses bords */
    public static ImageView emblem(String name, double size) {
        ImageView view = new ImageView(image(name, size * 2));   /* x2 : net sur les écrans haute densité */
        view.setFitWidth(size);
        view.setFitHeight(size);
        view.setPreserveRatio(true);
        view.setSmooth(true);
        view.setClip(new Circle(size / 2, size / 2, size * 0.47));
        return view;
    }

    /* Une petite image carrée (l'icône de l'application, par exemple) */
    public static ImageView icon(String name, double size) {
        ImageView view = new ImageView(image(name, size * 2));
        view.setFitWidth(size);
        view.setFitHeight(size);
        view.setPreserveRatio(true);
        view.setSmooth(true);
        return view;
    }

    /* Charge Cinzel et Cormorant Garamond s'ils sont présents ; renvoie true si Cinzel est disponible */
    public static boolean loadFonts() {
        boolean cinzel = false;
        for (String file : FONT_FILES) {
            try (InputStream stream = Assets.class.getResourceAsStream(FONTS + file)) {
                if (stream != null && Font.loadFont(stream, 14) != null && file.startsWith("Cinzel")) {
                    cinzel = true;
                }
            } catch (Exception ignored) {
                // police absente ou illisible : on garde la police de secours (Georgia)
            }
        }
        return cinzel;
    }
}
