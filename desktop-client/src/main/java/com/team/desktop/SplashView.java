package com.team.desktop;

import java.util.ArrayList;
import java.util.List;

import com.team.desktop.ui.Assets;

import javafx.animation.Animation;
import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.KeyFrame;
import javafx.animation.KeyValue;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.ScaleTransition;
import javafx.animation.Timeline;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.effect.BlendMode;
import javafx.scene.effect.BlurType;
import javafx.scene.effect.DropShadow;
import javafx.scene.effect.GaussianBlur;
import javafx.scene.paint.Color;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Pane;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.scene.transform.Scale;
import javafx.util.Duration;

/*
 * L'écran d'ouverture, en 4 temps :
 *  1. l'illustration sort du noir avec un lent recul de caméra ;
 *  2. un reflet doré balaie les tessères ;
 *  3. "TESSERAE" apparaît lettre par lettre (net à partir du flou), un filet d'or se trace,
 *     et une dernière tessère dorée vient se poser au bout du filet ;
 *  4. le bouton "Entrer dans l'atelier" apparaît : on n'entre QUE par lui (ou la touche Entrée).
 * Un clic pendant l'introduction ne la coupe pas : il l'amène directement à sa fin.
 */
public class SplashView extends StackPane {

    private final ImageView hero = new ImageView();
    private final Pane heroLayer = new Pane(hero);
    private final Region sweep = new Region();
    private final HBox title = new HBox(14);
    private final Region rule = new Region();
    private final Scale ruleScale = new Scale(0, 1, 0, 0);
    private final Region lastPiece = new Region();
    private final Label tagline = new Label("Chaque pièce compte");
    private final Button enterButton = new Button("Entrer dans l'atelier");
    private final VBox textBlock = new VBox();
    private final List<Animation> intro = new ArrayList<>();

    private Runnable onFinished = () -> { };
    private boolean introDone;
    private boolean leaving;

    public SplashView() {
        getStyleClass().add("splash");

        /* L'illustration, en "cover" calée en haut à gauche */
        hero.setImage(Assets.image("hero.png"));
        hero.setSmooth(true);
        heroLayer.setOpacity(0);
        widthProperty().addListener((obs, old, value) -> fitCover());
        heightProperty().addListener((obs, old, value) -> fitCover());

        /* Profondeur : vignettage + ombre douce à gauche pour porter le titre clair */
        Region shade = new Region();
        shade.getStyleClass().add("splash-shade");
        shade.setMouseTransparent(true);
        Region vignette = new Region();
        vignette.getStyleClass().add("splash-vignette");
        vignette.setMouseTransparent(true);

        /* Le reflet doré qui balaie l'image */
        sweep.getStyleClass().add("splash-sweep");
        sweep.setBlendMode(BlendMode.SCREEN);
        sweep.setMouseTransparent(true);
        sweep.setManaged(false);
        sweep.setOpacity(0);
        sweep.setRotate(14);

        /* Le titre : une lettre = une tessère */
        for (char letter : "TESSERAE".toCharArray()) {
            Label piece = new Label(String.valueOf(letter));
            piece.getStyleClass().add("splash-letter");
            piece.setOpacity(0);
            /* Flou animé (16 -> 0) appliqué sur une ombre portée fixe */
            GaussianBlur blur = new GaussianBlur(16);
            blur.setInput(new DropShadow(BlurType.GAUSSIAN, Color.rgb(0, 0, 0, 0.45), 18, 0, 0, 3));
            piece.setEffect(blur);
            title.getChildren().add(piece);
        }

        /* Le filet d'or, tracé de gauche à droite, et la dernière tessère posée au bout */
        rule.getStyleClass().add("splash-rule");
        rule.getTransforms().add(ruleScale);
        lastPiece.getStyleClass().add("splash-piece");
        lastPiece.setOpacity(0);
        lastPiece.setRotate(9);
        HBox ruleLine = new HBox(10, rule, lastPiece);
        ruleLine.setAlignment(Pos.CENTER_LEFT);

        tagline.getStyleClass().add("splash-tagline");
        tagline.setOpacity(0);

        enterButton.getStyleClass().add("splash-enter");
        enterButton.setOpacity(0);
        enterButton.setDisable(true);
        enterButton.setOnAction(event -> leave());
        VBox.setMargin(enterButton, new Insets(34, 0, 0, 0));

        textBlock.getChildren().addAll(title, ruleLine, tagline, enterButton);
        textBlock.setSpacing(14);
        textBlock.setPadding(new Insets(78, 0, 0, 86));
        textBlock.setMaxSize(Region.USE_PREF_SIZE, Region.USE_PREF_SIZE);
        StackPane.setAlignment(textBlock, Pos.TOP_LEFT);

        getChildren().addAll(heroLayer, shade, vignette, sweep, textBlock);

        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(widthProperty());
        clip.heightProperty().bind(heightProperty());
        setClip(clip);

        setFocusTraversable(true);
        setOnMouseClicked(event -> {
            if (!introDone) {
                skipIntro();
            }
        });
        setOnKeyPressed(event -> {
            if (!introDone) {
                skipIntro();
            } else if (event.getCode() == KeyCode.ENTER || event.getCode() == KeyCode.SPACE) {
                leave();
            }
        });
    }

    public void setOnFinished(Runnable onFinished) {
        this.onFinished = onFinished;
    }

    public void play() {
        requestFocus();

        /* 1. Sortie du noir + lent recul de caméra (1,12 -> 1,0) */
        hero.setScaleX(1.12);
        hero.setScaleY(1.12);
        FadeTransition reveal = new FadeTransition(Duration.millis(1600), heroLayer);
        reveal.setToValue(1);
        reveal.setInterpolator(Interpolator.EASE_OUT);
        ScaleTransition dolly = new ScaleTransition(Duration.seconds(9), hero);
        dolly.setToX(1.0);
        dolly.setToY(1.0);
        dolly.setInterpolator(Interpolator.SPLINE(0.16, 1, 0.3, 1));
        add(reveal);
        add(dolly);

        /* 2. Le reflet doré balaie l'image une fois */
        Timeline glint = new Timeline(
                new KeyFrame(Duration.ZERO,
                        new KeyValue(sweep.translateXProperty(), -getWidth() * 0.6),
                        new KeyValue(sweep.opacityProperty(), 0)),
                new KeyFrame(Duration.millis(500), new KeyValue(sweep.opacityProperty(), 1)),
                new KeyFrame(Duration.millis(2600),
                        new KeyValue(sweep.translateXProperty(), getWidth() * 1.1, Interpolator.EASE_BOTH),
                        new KeyValue(sweep.opacityProperty(), 0)));
        glint.setDelay(Duration.millis(900));
        add(glint);

        /* 3. Les lettres sortent du flou, une à une */
        for (int i = 0; i < title.getChildren().size(); i++) {
            Node letter = title.getChildren().get(i);
            GaussianBlur blur = (GaussianBlur) letter.getEffect();
            letter.setTranslateY(12);
            Timeline appear = new Timeline(new KeyFrame(Duration.millis(850),
                    new KeyValue(letter.opacityProperty(), 1, Interpolator.EASE_OUT),
                    new KeyValue(letter.translateYProperty(), 0, Interpolator.EASE_OUT),
                    new KeyValue(blur.radiusProperty(), 0, Interpolator.EASE_OUT)));
            appear.setDelay(Duration.millis(900 + i * 95));
            add(appear);
        }

        /* Le filet d'or se trace, puis la dernière tessère se pose */
        Timeline drawRule = new Timeline(new KeyFrame(Duration.millis(900),
                new KeyValue(ruleScale.xProperty(), 1, Interpolator.SPLINE(0.65, 0, 0.35, 1))));
        drawRule.setDelay(Duration.millis(1900));
        add(drawRule);

        lastPiece.setTranslateY(-26);
        /* La pièce tombe, dépasse de 3 px (petit rebond), puis se cale */
        Timeline placePiece = new Timeline(
                new KeyFrame(Duration.millis(380),
                        new KeyValue(lastPiece.opacityProperty(), 1, Interpolator.EASE_OUT),
                        new KeyValue(lastPiece.translateYProperty(), 3, Interpolator.EASE_IN),
                        new KeyValue(lastPiece.rotateProperty(), 0, Interpolator.EASE_OUT)),
                new KeyFrame(Duration.millis(540),
                        new KeyValue(lastPiece.translateYProperty(), 0, Interpolator.EASE_OUT)));
        placePiece.setDelay(Duration.millis(2750));
        add(placePiece);

        FadeTransition taglineIn = new FadeTransition(Duration.millis(900), tagline);
        taglineIn.setToValue(1);
        taglineIn.setDelay(Duration.millis(2900));
        add(taglineIn);

        /* 4. Le bouton d'entrée apparaît à la fin */
        PauseTransition end = new PauseTransition(Duration.millis(3500));
        end.setOnFinished(event -> showEnterButton());
        add(end);
    }

    private void add(Animation animation) {
        intro.add(animation);
        animation.play();
    }

    /* Un clic pendant l'introduction : tout se met directement en place, sans quitter l'écran */
    private void skipIntro() {
        intro.forEach(Animation::stop);
        heroLayer.setOpacity(1);
        hero.setScaleX(1.0);
        hero.setScaleY(1.0);
        sweep.setOpacity(0);
        for (Node letter : title.getChildren()) {
            letter.setOpacity(1);
            letter.setTranslateY(0);
            ((GaussianBlur) letter.getEffect()).setRadius(0);
        }
        ruleScale.setX(1);
        lastPiece.setOpacity(1);
        lastPiece.setTranslateY(0);
        lastPiece.setRotate(0);
        tagline.setOpacity(1);
        showEnterButton();
    }

    private void showEnterButton() {
        if (introDone) {
            return;
        }
        introDone = true;
        enterButton.setDisable(false);
        FadeTransition appear = new FadeTransition(Duration.millis(700), enterButton);
        appear.setToValue(1);
        appear.play();
        enterButton.requestFocus();
    }

    /* Sortie : le texte s'efface, puis l'image se défait en tessères (voir TesseraTransition) */
    private void leave() {
        if (leaving) {
            return;
        }
        leaving = true;
        enterButton.setDisable(true);
        FadeTransition hideText = new FadeTransition(Duration.millis(380), textBlock);
        hideText.setToValue(0);
        ScaleTransition push = new ScaleTransition(Duration.millis(380), hero);
        push.setToX(1.04);
        push.setToY(1.04);
        ParallelTransition out = new ParallelTransition(hideText, push);
        out.setOnFinished(event -> onFinished.run());
        out.play();
    }

    /* Comme "cover" en CSS : l'image remplit l'écran, calée en haut à gauche (le bas à droite est rogné) */
    private void fitCover() {
        sweep.resize(getWidth() * 0.45, getHeight() * 1.6);
        sweep.relocate(0, -getHeight() * 0.3);
        Image image = hero.getImage();
        if (image == null || getWidth() <= 0 || getHeight() <= 0) {
            return;
        }
        double scale = Math.max(getWidth() / image.getWidth(), getHeight() / image.getHeight());
        hero.setFitWidth(image.getWidth() * scale);
        hero.setFitHeight(image.getHeight() * scale);
    }
}
