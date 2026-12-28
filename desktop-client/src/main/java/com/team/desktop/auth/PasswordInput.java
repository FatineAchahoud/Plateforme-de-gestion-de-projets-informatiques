package com.team.desktop.auth;

import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.PasswordField;
import javafx.scene.control.TextField;
import javafx.scene.layout.StackPane;
import javafx.scene.shape.SVGPath;

public class PasswordInput extends StackPane {

    private final PasswordField password = new PasswordField();
    private final TextField visiblePassword = new TextField();
    private final Button toggle = new Button();
    private final SVGPath eye = new SVGPath();

    public PasswordInput() {
        getStyleClass().add("password-input");
        visiblePassword.textProperty().bindBidirectional(password.textProperty());
        visiblePassword.promptTextProperty().bind(password.promptTextProperty());
        visiblePassword.setVisible(false);

        eye.getStyleClass().add("auth-icon");
        toggle.setGraphic(eye);
        toggle.getStyleClass().add("password-toggle");
        toggle.setOnAction(event -> showPassword(!visiblePassword.isVisible()));
        setAlignment(toggle, Pos.CENTER_RIGHT);
        getChildren().addAll(password, visiblePassword, toggle);
        showPassword(false);
    }

    private void showPassword(boolean visible) {
        visiblePassword.setVisible(visible);
        password.setVisible(!visible);
        toggle.setAccessibleText(visible ? "Masquer le mot de passe" : "Afficher le mot de passe");
        String path = "M1 11 Q11 -4 21 11 Q11 26 1 11 Z M14 11 A3 3 0 1 1 8 11 A3 3 0 1 1 14 11";
        eye.setContent(visible ? path + " M2 2 L20 20" : path);
    }

    public String getText() {
        return password.getText();
    }

    public void reset(String prompt) {
        password.clear();
        password.setPromptText(prompt);
        showPassword(false);
    }
}
