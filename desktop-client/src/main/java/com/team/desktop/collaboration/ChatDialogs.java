package com.team.desktop.collaboration;

import javafx.scene.control.Dialog;
import javafx.stage.Window;

final class ChatDialogs {
    private ChatDialogs() {}

    static void style(Dialog<?> dialog, Window owner) {
        dialog.initOwner(owner);
        var pane = dialog.getDialogPane();
        pane.getStylesheets().addAll(owner.getScene().getStylesheets());
        pane.getStylesheets().add(ChatDialogs.class.getResource("chat.css").toExternalForm());
        pane.getStyleClass().add("chat-dialog");
    }
}
