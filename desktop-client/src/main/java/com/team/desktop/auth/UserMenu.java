package com.team.desktop.auth;

import java.util.Locale;

import javafx.geometry.Pos;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.SeparatorMenuItem;
import javafx.scene.control.Tooltip;
import javafx.scene.layout.HBox;
import javafx.scene.shape.SVGPath;

public class UserMenu extends MenuButton {

    private final Label initials = new Label();
    private final Label name = new Label();

    public UserMenu(Session.User user, Runnable profile, Runnable password, Runnable logout) {
        getStyleClass().add("user-menu");
        initials.getStyleClass().add("menu-initials");
        name.getStyleClass().add("menu-name");
        name.setMaxWidth(290);

        HBox account = new HBox(12, initials, name);
        account.setAlignment(Pos.CENTER_LEFT);
        setGraphic(account);
        setUser(user);

        MenuItem details = item("Mon profil", "M16 7 A4 4 0 1 1 8 7 A4 4 0 1 1 16 7 M3 21 Q3 14 12 14 Q21 14 21 21 Z", profile);
        MenuItem security = item("Modifier le mot de passe", keyIcon(), password);
        MenuItem exit = item("Se déconnecter", "M10 3 H3 V21 H10 M8 12 H22 M16 6 L22 12 L16 18", logout);
        exit.getStyleClass().add("logout-item");
        getItems().addAll(details, security, new SeparatorMenuItem(), exit);
    }

    public void setUser(Session.User user) {
        String fullName = user.firstName() + " " + user.lastName();
        name.setText(fullName);
        setAccessibleText(fullName);
        setTooltip(new Tooltip(fullName));
        initials.setText(initials(user));
    }

    static String initials(Session.User user) {
        return (initial(user.firstName()) + initial(user.lastName())).toUpperCase(Locale.ROOT);
    }

    private static String initial(String name) {
        String value = name.strip();
        return value.isEmpty() ? "" : value.substring(0, value.offsetByCodePoints(0, 1));
    }

    private MenuItem item(String text, String path, Runnable action) {
        MenuItem item = new MenuItem(text, icon(path));
        item.getStyleClass().add("account-item");
        item.setOnAction(event -> action.run());
        return item;
    }

    static String keyIcon() {
        return "M10 13 A6 6 0 1 1 14 17 L11 20 H8 V23 H3 V19 Z M18 7 L19 8";
    }

    static SVGPath icon(String path) {
        SVGPath icon = new SVGPath();
        icon.setContent(path);
        icon.getStyleClass().add("account-icon");
        return icon;
    }
}
