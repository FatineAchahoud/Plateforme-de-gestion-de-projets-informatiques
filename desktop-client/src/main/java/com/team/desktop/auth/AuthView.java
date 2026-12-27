package com.team.desktop.auth;

import java.util.function.Consumer;

import com.team.desktop.github.ApiException;
import com.team.desktop.github.FxAsync;
import com.team.desktop.ui.Assets;

import javafx.animation.FadeTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Hyperlink;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.image.Image;
import javafx.scene.image.ImageView;
import javafx.scene.layout.BorderPane;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;
import javafx.scene.shape.Rectangle;
import javafx.scene.shape.SVGPath;
import javafx.util.Duration;

public class AuthView extends HBox {

    private final AuthApi authApi;
    private final Consumer<Session> onSuccess;
    private final VBox form = new VBox();
    private final TextField firstName = new TextField();
    private final TextField lastName = new TextField();
    private final TextField email = new TextField();
    private final PasswordInput password = new PasswordInput();
    private final PasswordInput confirmation = new PasswordInput();
    private final Label error = new Label();
    private final Button submit = new Button();
    private boolean register;

    public AuthView(String gatewayUrl, Consumer<Session> onSuccess) {
        this.authApi = new AuthApi(gatewayUrl);
        this.onSuccess = onSuccess;

        getStylesheets().add(getClass().getResource("auth.css").toExternalForm());
        StackPane hero = buildHero();
        hero.prefWidthProperty().bind(widthProperty().multiply(0.46));

        Region frieze = new Region();
        frieze.getStyleClass().add("auth-frieze");

        form.setMaxSize(540, USE_PREF_SIZE);
        form.getStyleClass().add("auth-form");
        StackPane body = new StackPane(form);
        body.getStyleClass().add("auth-body");

        BorderPane panel = new BorderPane(body);
        panel.setTop(frieze);
        panel.getStyleClass().add("auth-panel");
        panel.prefWidthProperty().bind(widthProperty().multiply(0.54));
        getChildren().addAll(hero, panel);

        error.getStyleClass().add("auth-error");
        error.managedProperty().bind(error.textProperty().isNotEmpty());
        submit.getStyleClass().addAll("primary", "auth-submit");
        submit.setMaxWidth(Double.MAX_VALUE);
        submit.setDefaultButton(true);
        submit.setOnAction(event -> submit());
        showForm(false);
    }

    private StackPane buildHero() {
        Label title = new Label("TESSERAE");
        title.getStyleClass().add("auth-brand");
        Label tagline = new Label("Chaque pièce compte");
        tagline.getStyleClass().add("auth-tagline");

        HBox brand = new HBox(20, Assets.icon("icon-mark.png", 84), new VBox(-6, title, tagline));
        brand.getStyleClass().add("auth-signature");
        brand.setMaxHeight(USE_PREF_SIZE);

        Region shade = new Region();
        shade.getStyleClass().add("auth-shade");
        Image image = Assets.image("hero.png");
        ImageView mosaic = new ImageView(image);
        mosaic.setManaged(false);

        StackPane hero = new StackPane(mosaic, shade, brand) {
            @Override
            protected void layoutChildren() {
                super.layoutChildren();
                double scale = Math.max(getWidth() / image.getWidth(), getHeight() / image.getHeight());
                mosaic.setFitWidth(image.getWidth() * scale);
                mosaic.setFitHeight(image.getHeight() * scale);
                mosaic.relocate((getWidth() - mosaic.getFitWidth()) * 0.64, (getHeight() - mosaic.getFitHeight()) / 2);
            }
        };
        Rectangle clip = new Rectangle();
        clip.widthProperty().bind(hero.widthProperty());
        clip.heightProperty().bind(hero.heightProperty());
        hero.setClip(clip);

        hero.setAlignment(Pos.BOTTOM_LEFT);
        return hero;
    }

    private void showForm(boolean register) {
        this.register = register;
        error.setText("");
        password.reset(register ? "8 caractères minimum" : "");
        confirmation.reset("");
        form.setSpacing(register ? 14 : 28);
        form.getStyleClass().remove("registration");
        form.getChildren().clear();

        Label title = new Label(register ? "Inscription" : "Connexion");
        title.getStyleClass().add("auth-title");

        if (register) {
            form.getStyleClass().add("registration");
            VBox first = field("Prénom", firstName);
            VBox last = field("Nom", lastName);
            HBox.setHgrow(first, Priority.ALWAYS);
            HBox.setHgrow(last, Priority.ALWAYS);
            form.getChildren().addAll(title, new HBox(16, first, last));
        } else {
            Label subtitle = new Label("Retrouvez votre espace de travail.");
            subtitle.getStyleClass().add("auth-subtitle");
            form.getChildren().add(new VBox(0, title, subtitle));
        }

        form.getChildren().addAll(field("Adresse e-mail", emailInput()), field("Mot de passe", password));
        if (register) {
            form.getChildren().add(field("Confirmer le mot de passe", confirmation));
        }

        submit.setText(register ? "Créer mon compte" : "Se connecter");
        Label question = new Label(register ? "Déjà un compte ?" : "Pas encore de compte ?");
        Hyperlink link = new Hyperlink(register ? "Se connecter" : "Créer un compte");
        link.setOnAction(event -> {
            showForm(!register);
            (this.register ? firstName : email).requestFocus();
        });

        HBox footer = new HBox(6, question, link);
        footer.getStyleClass().add("auth-footer");
        form.getChildren().addAll(new VBox(8, error, submit), footer);

        FadeTransition fade = new FadeTransition(Duration.millis(200), form);
        fade.setFromValue(0);
        fade.setToValue(1);
        fade.play();
    }

    private VBox field(String text, Node input) {
        Label label = new Label(text);
        label.getStyleClass().add("auth-label");
        label.setLabelFor(input);
        return new VBox(5, label, input);
    }

    private StackPane emailInput() {
        email.setPromptText("nom@exemple.com");
        SVGPath envelope = new SVGPath();
        envelope.setContent("M1 2 H23 V18 H1 Z M1 2 L12 11 L23 2");
        envelope.getStyleClass().add("auth-icon");
        envelope.setMouseTransparent(true);
        envelope.setTranslateX(16);
        StackPane input = new StackPane(email, envelope);
        input.getStyleClass().add("email-input");
        input.setAlignment(Pos.CENTER_LEFT);
        return input;
    }

    public void showSessionExpired() {
        error.setText("Votre session a expiré. Veuillez vous reconnecter.");
    }

    public void focusEmail() {
        email.requestFocus();
    }

    private void submit() {
        String address = email.getText().trim();
        String secret = password.getText();
        String first = firstName.getText().trim();
        String last = lastName.getText().trim();

        if (address.isBlank() || secret.isBlank() || register && (first.isBlank() || last.isBlank())) {
            error.setText("Veuillez remplir tous les champs.");
            return;
        }
        if (!address.matches("[^@\\s]+@[^@\\s]+")) {
            error.setText("Adresse e-mail invalide.");
            return;
        }
        if (register && secret.length() < 8) {
            error.setText("Le mot de passe doit contenir au moins 8 caractères.");
            return;
        }
        if (register && !secret.equals(confirmation.getText())) {
            error.setText("Les mots de passe ne correspondent pas.");
            return;
        }

        error.setText("");
        form.setDisable(true);
        submit.setText(register ? "Création en cours…" : "Connexion en cours…");
        FxAsync.run(() -> register ? authApi.register(first, last, address, secret)
                        : authApi.login(address, secret),
                onSuccess, this::showError);
    }

    private void showError(ApiException exception) {
        form.setDisable(false);
        submit.setText(register ? "Créer mon compte" : "Se connecter");
        error.setText(switch (exception.getStatus()) {
            case 400 -> "Vérifiez les informations saisies.";
            case 401 -> "Adresse e-mail ou mot de passe incorrect.";
            case 409 -> "Cette adresse e-mail est déjà utilisée.";
            default -> "Service indisponible. Veuillez réessayer plus tard.";
        });
    }
}
