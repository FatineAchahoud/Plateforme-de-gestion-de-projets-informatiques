package com.team.desktop.github;

import static com.team.desktop.github.GithubAccountCard.show;

import java.util.prefs.Preferences;

import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/*
 * Le petit guide de la page GitHub : à quoi elle sert, en trois étapes.
 * Ouvert la première fois ; ensuite on retient le choix de l'utilisateur (sur son ordinateur).
 */
public class GithubGuide extends VBox {

    private static final String HIDDEN_KEY = "github.guide.hidden";

    private final Preferences preferences = Preferences.userNodeForPackage(GithubGuide.class);
    private final Button toggleButton = new Button();

    public GithubGuide() {
        Label title = new Label("Comment ça marche ?");
        title.getStyleClass().add("gh-heading");
        Label intro = new Label("Une tâche dit quoi faire, GitHub garde le code. "
                + "En les reliant, toute l'équipe voit où en est le travail sans quitter Tesserae.");
        intro.getStyleClass().add("muted");
        intro.setWrapText(true);

        HBox steps = new HBox(14,
                step("1", "Lie le dépôt", "Choisis ton projet, puis son dépôt GitHub. "
                        + "Ses issues, commits et branches s'affichent ici."),
                step("2", "Relie une tâche à une issue", "L'issue est la fiche de la tâche côté GitHub\u00A0: "
                        + "on y discute et on y suit le code."),
                step("3", "Termine avec un commit", "Écris «\u00A0Fixes #3\u00A0» dans son message. Une fois sur la branche "
                        + "principale, il s'affiche sous la tâche et GitHub ferme l'issue 3."));

        getChildren().addAll(new VBox(4, title, intro), steps);
        getStyleClass().addAll("card", "gh-card");

        toggleButton.getStyleClass().addAll("secondary", "gh-small");
        toggleButton.setMinWidth(Region.USE_PREF_SIZE);
        toggleButton.setOnAction(event -> {
            boolean open = !isVisible();
            preferences.putBoolean(HIDDEN_KEY, !open);
            setOpen(open);
        });
        setOpen(!preferences.getBoolean(HIDDEN_KEY, false));
    }

    /* Le bouton "Guide" à placer en haut de la page */
    public Node toggle() {
        return toggleButton;
    }

    private void setOpen(boolean open) {
        show(this, open);
        toggleButton.setText(open ? "Masquer le guide" : "Guide");
    }

    private static Node step(String number, String title, String text) {
        Label numberLabel = new Label(number);
        numberLabel.getStyleClass().add("gh-step-number");
        Label titleLabel = new Label(title);
        titleLabel.getStyleClass().add("field-label");
        titleLabel.setWrapText(true);
        HBox head = new HBox(10, numberLabel, titleLabel);
        head.setAlignment(Pos.CENTER_LEFT);
        Label textLabel = new Label(text);
        textLabel.getStyleClass().add("gh-step-text");
        textLabel.setWrapText(true);
        textLabel.setMinHeight(Region.USE_PREF_SIZE);

        VBox step = new VBox(8, head, textLabel);
        step.getStyleClass().add("gh-step");
        step.setPrefWidth(0);   /* trois colonnes de même largeur */
        HBox.setHgrow(step, Priority.ALWAYS);
        return step;
    }
}
