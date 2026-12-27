package com.team.desktop.ui;

import java.util.Random;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.RotateTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Rectangle2D;
import javafx.scene.Node;
import javafx.scene.image.ImageView;
import javafx.scene.image.WritableImage;
import javafx.scene.layout.Pane;
import javafx.util.Duration;

/*
 * La transition signature : l'écran se défait en tessères.
 * L'ouverture part du centre (comme une porte qui s'ouvre dans la mosaïque) et gagne les bords ;
 * chaque pièce tourne un peu, rétrécit, tombe et s'efface, avec un léger hasard pour faire "fait main".
 */
public final class TesseraTransition {

    private static final int COLUMNS = 36;
    private static final double SPREAD_MS = 620;     /* temps pour que la vague atteigne les coins */
    private static final double PIECE_MS = 520;      /* durée de vie d'une pièce */

    private TesseraTransition() {
    }

    public static void shatter(Pane container, Node node, Runnable onDone) {
        double width = node.getLayoutBounds().getWidth();
        double height = node.getLayoutBounds().getHeight();
        if (width <= 0 || height <= 0) {
            container.getChildren().remove(node);
            onDone.run();
            return;
        }

        WritableImage shot = node.snapshot(null, null);
        double scaleX = shot.getWidth() / width;
        double scaleY = shot.getHeight() / height;
        double size = width / COLUMNS;
        int rows = (int) Math.ceil(height / size);
        double centerX = width / 2;
        double centerY = height / 2;
        double maxDistance = Math.hypot(centerX, centerY);

        Pane shards = new Pane();
        shards.setMouseTransparent(true);
        ParallelTransition wave = new ParallelTransition();
        Random random = new Random();

        for (int row = 0; row < rows; row++) {
            for (int column = 0; column < COLUMNS; column++) {
                double x = column * size;
                double y = row * size;
                ImageView piece = new ImageView(shot);
                piece.setViewport(new Rectangle2D(x * scaleX, y * scaleY, size * scaleX, size * scaleY));
                piece.setFitWidth(size + 0.5);
                piece.setFitHeight(size + 0.5);
                piece.relocate(x, y);
                shards.getChildren().add(piece);

                Duration duration = Duration.millis(PIECE_MS);
                FadeTransition fade = new FadeTransition(duration, piece);
                fade.setToValue(0);
                fade.setInterpolator(Interpolator.EASE_IN);
                ScaleTransition shrink = new ScaleTransition(duration, piece);
                shrink.setToX(0.35);
                shrink.setToY(0.35);
                RotateTransition turn = new RotateTransition(duration, piece);
                turn.setByAngle(random.nextInt(61) - 30);
                TranslateTransition fall = new TranslateTransition(duration, piece);
                fall.setByY(18 + random.nextInt(34));
                fall.setInterpolator(Interpolator.EASE_IN);

                /* Plus la pièce est loin du centre, plus elle part tard */
                double distance = Math.hypot(x + size / 2 - centerX, y + size / 2 - centerY) / maxDistance;
                ParallelTransition pieceAnimation = new ParallelTransition(fade, shrink, turn, fall);
                pieceAnimation.setDelay(Duration.millis(distance * SPREAD_MS + random.nextInt(140)));
                wave.getChildren().add(pieceAnimation);
            }
        }

        container.getChildren().remove(node);
        container.getChildren().add(shards);
        wave.setOnFinished(event -> {
            container.getChildren().remove(shards);
            onDone.run();
        });
        wave.play();
    }
}
