package com.team.desktop;

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;

import com.team.desktop.ui.Assets;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.effect.ColorAdjust;
import javafx.scene.image.ImageView;
import javafx.scene.layout.FlowPane;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.scene.text.TextAlignment;
import javafx.util.Duration;

/* L'accueil ("L'atelier") : les outils de l'application, chacun avec son médaillon */
public class HomeView extends ScrollPane {

    private final List<Node> tiles = new ArrayList<>();

    public HomeView(List<AppModule> modules, Consumer<String> navigate) {
        Label title = new Label("L'atelier");
        title.getStyleClass().add("page-title");

        /* La promesse faite à l'utilisateur : chaque tâche accomplie est une tessère, le projet fini est la mosaïque */
        Label subtitle = new Label("Chaque tâche accomplie est une tessère posée. "
                + "Ensemble, votre équipe compose la mosaïque de votre projet.");
        subtitle.getStyleClass().add("page-subtitle");
        subtitle.setWrapText(true);

        Region frieze = new Region();
        frieze.getStyleClass().add("frieze");
        VBox.setMargin(frieze, new Insets(14, -44, 8, -44));   /* marges négatives : la frise va d'un bord à l'autre */

        FlowPane grid = new FlowPane(22, 22);
        for (AppModule module : modules) {
            Node tile = tile(module, navigate);
            tiles.add(tile);
            grid.getChildren().add(tile);
        }
        VBox.setMargin(grid, new Insets(16, 0, 0, 0));

        VBox page = new VBox(6, title, subtitle, frieze, grid);
        page.getStyleClass().add("content");

        setContent(page);
        setFitToWidth(true);
        getStyleClass().add("page-scroll");
    }

    /* Les tuiles se posent une à une, comme des tessères */
    public void playEntrance() {
        for (int i = 0; i < tiles.size(); i++) {
            Node tile = tiles.get(i);
            tile.setOpacity(0);
            tile.setTranslateY(16);
            FadeTransition appear = new FadeTransition(Duration.millis(300), tile);
            appear.setToValue(1);
            TranslateTransition settle = new TranslateTransition(Duration.millis(300), tile);
            settle.setToY(0);
            settle.setInterpolator(Interpolator.EASE_OUT);
            ParallelTransition place = new ParallelTransition(appear, settle);
            place.setDelay(Duration.millis(i * 60));
            place.play();
        }
    }

    private VBox tile(AppModule module, Consumer<String> navigate) {
        Label name = new Label(module.name());
        name.getStyleClass().add("tile-name");

        Label description = new Label(module.description());
        description.getStyleClass().add("muted");
        description.setWrapText(true);
        description.setTextAlignment(TextAlignment.CENTER);

        Label badge = new Label(module.available() ? "Disponible" : "Bientôt");
        badge.getStyleClass().addAll("badge", module.available() ? "ok" : "off");

        ImageView emblem = Assets.emblem(module.emblem(), 104);
        if (!module.available()) {
            emblem.setEffect(new ColorAdjust(0, -0.75, 0.08, -0.15));   /* médaillon "éteint" : désaturé */
            emblem.setOpacity(0.7);
        }

        VBox tile = new VBox(10, emblem, name, description, badge);
        tile.getStyleClass().add("module-tile");
        tile.setAlignment(Pos.TOP_CENTER);
        tile.setPrefWidth(220);

        if (module.available()) {
            tile.setOnMouseClicked(event -> navigate.accept(module.id()));
        } else {
            tile.getStyleClass().add("soon");
        }
        return tile;
    }
}
