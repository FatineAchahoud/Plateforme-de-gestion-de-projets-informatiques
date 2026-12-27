package com.team.desktop.auth;

import java.util.function.Consumer;

import com.team.desktop.github.FxAsync;
import com.team.desktop.ui.Assets;

import javafx.css.PseudoClass;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Button;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.StackPane;
import javafx.scene.layout.VBox;

public class ProfileView extends ScrollPane {

    private final ProfileApi api;
    private final Consumer<Session.User> onUpdate;
    private final VBox card = new VBox(20);
    private final Label message = new Label();
    private final Label initials = new Label();
    private final Label name = new Label();
    private final Label role = new Label();
    private final Label email = new Label();
    private final TextField firstName = new TextField();
    private final TextField lastName = new TextField();
    private final Button save = new Button("Enregistrer les modifications");
    private final Button cancel = new Button("Annuler");
    private Session.User user;

    public ProfileView(ProfileApi api, Consumer<Session.User> onUpdate, Runnable profile,
                       Runnable password, boolean changePassword) {
        this.api = api;
        this.onUpdate = onUpdate;
        getStyleClass().addAll("page-scroll", "profile-page");
        getStylesheets().add(getClass().getResource("auth.css").toExternalForm());
        setFitToWidth(true);
        setHbarPolicy(ScrollBarPolicy.NEVER);

        Label title = new Label(changePassword ? "Modifier le mot de passe" : "Mon profil");
        title.getStyleClass().add("page-title");
        Region frieze = new Region();
        frieze.getStyleClass().add("frieze");
        card.getStyleClass().addAll("card", "profile-card");
        card.setMaxWidth(920);

        message.setWrapText(true);
        message.getStyleClass().add("profile-message");
        message.managedProperty().bind(message.textProperty().isNotEmpty());
        save.getStyleClass().add("primary");
        cancel.getStyleClass().add("secondary");

        VBox page = new VBox(title, frieze, new StackPane(card));
        heightProperty().addListener((observable, oldHeight, height) ->
                page.pseudoClassStateChanged(PseudoClass.getPseudoClass("compact"), height.doubleValue() < 640));
        page.getStyleClass().add("profile-content");
        setContent(page);

        if (changePassword) {
            buildPasswordForm(profile);
        } else {
            load(password);
        }
    }

    private void buildProfile(Runnable password) {
        initials.getStyleClass().add("profile-initials");
        StackPane portrait = new StackPane(Assets.emblem("emblem-dashboard.png", 144), initials);
        name.getStyleClass().add("profile-name");
        role.getStyleClass().add("profile-role");
        email.getStyleClass().add("profile-email");
        email.setGraphic(UserMenu.icon("M3 9 H17 V21 H3 Z M6 9 V6 A4 4 0 0 1 14 6 V9 M10 14 V16"));
        VBox details = new VBox(7, name, role, email);
        details.setAlignment(Pos.CENTER_LEFT);
        details.setMinWidth(0);
        HBox.setHgrow(details, Priority.ALWAYS);
        HBox header = new HBox(26, portrait, details);
        header.setAlignment(Pos.CENTER_LEFT);

        firstName.setId("firstName");
        lastName.setId("lastName");
        HBox names = new HBox(22, field("Prénom", firstName), field("Nom", lastName));
        cancel.setOnAction(event -> display(user));
        save.setOnAction(event -> saveProfile());

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        Label text = new Label("Modifier le mot de passe");
        HBox row = new HBox(16, UserMenu.icon(UserMenu.keyIcon()), text, spacer,
                UserMenu.icon("M2 12 H20 M13 5 L20 12 L13 19"));
        row.setAlignment(Pos.CENTER_LEFT);
        Button link = new Button("", row);
        link.setAccessibleText(text.getText());
        link.getStyleClass().add("profile-password");
        link.setMaxWidth(Double.MAX_VALUE);
        row.prefWidthProperty().bind(link.widthProperty().subtract(20));
        link.setOnAction(event -> password.run());

        card.getChildren().addAll(header, new Separator(), names, actions(), new Separator(), link);
    }

    private VBox field(String title, Node input) {
        Label label = new Label(title);
        label.setLabelFor(input);
        label.getStyleClass().add("profile-label");
        VBox field = new VBox(6, label, input);
        field.setMinWidth(0);
        HBox.setHgrow(field, Priority.ALWAYS);
        return field;
    }

    private VBox actions() {
        HBox buttons = new HBox(14, cancel, save);
        buttons.setAlignment(Pos.CENTER_RIGHT);
        return new VBox(10, message, buttons);
    }

    private void load(Runnable password) {
        message.getStyleClass().remove("profile-error");
        message.setText("Chargement du profil…");
        card.getChildren().setAll(message);

        FxAsync.run(api::getProfile, result -> {
            if (getScene() != null) {
                card.getChildren().clear();
                buildProfile(password);
                display(result);
            }
        }, error -> {
            Button retry = new Button("Réessayer");
            retry.getStyleClass().add("secondary");
            retry.setOnAction(event -> load(password));
            card.getChildren().add(retry);
            feedback("Impossible de charger le profil.", true);
        });
    }
    private void display(Session.User result) {
        user = result;
        card.setDisable(false);
        message.setText("");
        name.setText(user.firstName() + " " + user.lastName());
        name.setTooltip(new Tooltip(name.getText()));
        initials.setText(UserMenu.initials(user));
        role.setText("ADMIN".equals(user.role()) ? "Administrateur" : "Utilisateur");
        email.setText(user.email());
        email.setTooltip(new Tooltip(user.email()));
        firstName.setText(user.firstName());
        lastName.setText(user.lastName());
        onUpdate.accept(user);
    }

    private void saveProfile() {
        String first = firstName.getText().strip();
        String last = lastName.getText().strip();
        if (first.isBlank() || last.isBlank()) {
            feedback("Le prénom et le nom sont obligatoires.", true);
            return;
        }
        card.setDisable(true);
        message.setText("Enregistrement…");
        FxAsync.run(() -> api.updateProfile(first, last), result -> {
            display(result);
            feedback("Modifications enregistrées.", false);
        }, error -> feedback("Impossible de mettre à jour le profil. Veuillez réessayer.", true));
    }

    private void buildPasswordForm(Runnable profile) {
        PasswordInput current = new PasswordInput();
        PasswordInput next = new PasswordInput();
        PasswordInput confirm = new PasswordInput();
        next.reset("8 caractères minimum");
        card.setMaxWidth(640);
        card.getChildren().addAll(field("Mot de passe actuel", current),
                field("Nouveau mot de passe", next), field("Confirmer le mot de passe", confirm), actions());

        cancel.setText("Retour au profil");
        cancel.setOnAction(event -> profile.run());
        save.setText("Modifier le mot de passe");
        save.setOnAction(event -> {
            String oldPassword = current.getText();
            String newPassword = next.getText();
            if (oldPassword.isBlank() || newPassword.isBlank() || newPassword.length() < 8) {
                feedback("Saisissez le mot de passe actuel et un nouveau de 8 caractères minimum.", true);
                return;
            }
            if (!newPassword.equals(confirm.getText())) {
                feedback("Les mots de passe ne correspondent pas.", true);
                return;
            }

            card.setDisable(true);
            message.setText("Enregistrement…");
            FxAsync.run(() -> {
                api.changePassword(oldPassword, newPassword);
                return null;
            }, result -> {
                current.reset("");
                next.reset("8 caractères minimum");
                confirm.reset("");
                feedback("Mot de passe modifié.", false);
            }, error -> feedback(error.getStatus() == 400 ? "Mot de passe actuel incorrect."
                    : "Impossible de modifier le mot de passe. Veuillez réessayer.", true));
        });
    }

    private void feedback(String text, boolean error) {
        card.setDisable(false);
        message.getStyleClass().remove("profile-error");
        if (error) {
            message.getStyleClass().add("profile-error");
        }
        message.setText(text);
    }
}
