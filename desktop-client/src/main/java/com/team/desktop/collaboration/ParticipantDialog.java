package com.team.desktop.collaboration;

import com.team.desktop.github.ApiException;
import com.team.desktop.github.FxAsync;
import javafx.collections.FXCollections;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;

import java.util.*;
import java.util.function.Consumer;
import static com.team.desktop.collaboration.ChatModels.*;
import static com.team.desktop.collaboration.MessagePane.show;

final class ParticipantDialog {
    private final ChatApi api;
    private final Login login;
    private final Project project;
    private Conversation room;
    private final Consumer<ApiException> report;
    private final Dialog<Void> dialog = new Dialog<>();
    private final ListView<Member> members = new ListView<>();
    private final ComboBox<Member> candidates = new ComboBox<>();
    private final TextField knownId = new TextField();
    private final Label info = new Label();
    private final Button add = new Button("Ajouter");
    private final Button remove = new Button("Retirer");
    private final Button transfer = new Button("Transférer la gestion");
    private final VBox controls = new VBox(8);
    private boolean busy;
    private boolean changed;

    ParticipantDialog(Window owner, ChatApi api, Login login, Conversation room, Project project,
                      Consumer<ApiException> report, Runnable onChanged) {
        this.api = api;
        this.login = login;
        this.room = room;
        this.project = project;
        this.report = report;
        ChatDialogs.style(dialog, owner);
        dialog.setTitle("Participants");
        dialog.setHeaderText(room.label(login.user().id()));
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        members.setPrefHeight(210);
        members.setCellFactory(v->new ListCell<>() {
            @Override protected void updateItem(Member m,boolean empty) {
                super.updateItem(m,empty);
                setText(empty||m==null?null:m+" · "+(m.online()?"En ligne":"Hors ligne"));
            }
        });
        var poll = new javafx.animation.Timeline(new javafx.animation.KeyFrame(javafx.util.Duration.seconds(15),e->{if(!busy)refresh();}));
        poll.setCycleCount(javafx.animation.Animation.INDEFINITE);
        dialog.setOnShown(e->poll.play());
        members.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> permissions());
        candidates.setPromptText("Choisir un membre du projet");
        candidates.setMaxWidth(Double.MAX_VALUE);
        knownId.setPromptText("Identifiant connu");
        var help = new Label("Saisissez un identifiant connu. L’annuaire des comptes est indisponible.");
        help.setWrapText(true);
        controls.getChildren().addAll(project == null ? new VBox(4, help, knownId) : candidates,
                new HBox(8, add, remove), transfer);
        add.setOnAction(e -> add());
        remove.setOnAction(e -> changeSelected(false));
        transfer.setOnAction(e -> changeSelected(true));
        info.setWrapText(true);
        var content = new VBox(10, members, controls, info);
        content.setPrefWidth(360);
        dialog.getDialogPane().setContent(content);
        dialog.setOnHidden(e -> { poll.stop(); if (changed) onChanged.run(); });
    }

    void open() {
        dialog.show();
        refresh();
    }
    void close() {
        changed = false;
        dialog.setOnCloseRequest(null);
        dialog.close();
    }
    private boolean manager() {
        return room.type() == Type.GROUP && login.user().id().equals(room.groupManagerUserId())
                || project != null && project.admin() && !"general".equals(room.channelKey());
    }
    private void permissions() {
        var selected = members.getSelectionModel().getSelectedItem();
        show(controls, manager());
        controls.setDisable(busy);
        remove.setDisable(selected == null || selected.userId().equals(room.groupManagerUserId()));
        show(transfer, room.type() == Type.GROUP);
        transfer.setDisable(selected == null || selected.userId().equals(room.groupManagerUserId()));
    }
    private record Roster(List<Member> active, List<Member> available) {}

    private void refresh() {
        busy = true;
        permissions();
        info.setText("Chargement des participants…");
        FxAsync.run(() -> {
            var active = api.participants(login, room.id());
            if (project == null) return new Roster(active, List.of());
            var directory = api.projectMembers(login, project);
            var ids = new HashSet<String>();
            active.forEach(member -> ids.add(member.userId()));
            var names=new HashMap<String,String>();
            directory.forEach(m->names.put(m.userId(),m.userEmail()));
            return new Roster(active.stream().map(m->new Member(m.userId(),names.get(m.userId()),m.online())).toList(),
                    directory.stream().filter(m -> !ids.contains(m.userId())).toList());
        }, roster -> {
            if (!dialog.isShowing()) return;
            busy = false;
            members.getItems().setAll(roster.active());
            candidates.setItems(FXCollections.observableArrayList(roster.available()));
            info.setText(roster.active().size() + " participant(s)");
            permissions();
        }, this::failed);
    }
    private void add() {
        var candidate = candidates.getValue();
        String id = project == null ? knownId.getText().strip() : candidate == null ? "" : candidate.userId();
        if (!id.matches("[1-9][0-9]{0,18}")) { info.setText("Choisissez un identifiant positif."); return; }
        mutate(() -> { api.add(login, room.id(), id); return room; });
    }
    private void changeSelected(boolean handover) {
        var selected = members.getSelectionModel().getSelectedItem();
        if (selected == null) return;
        var confirm = new Alert(Alert.AlertType.CONFIRMATION);
        ChatDialogs.style(confirm, dialog.getDialogPane().getScene().getWindow());
        confirm.setHeaderText(handover ? "Confier la gestion à " + selected + " ?" : "Retirer " + selected + " ?");
        if (confirm.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK || !dialog.isShowing()) return;
        mutate(() -> {
            if (handover) return api.transfer(login, room.id(), selected.userId());
            api.remove(login, room.id(), selected.userId());
            return room;
        });
    }
    private void mutate(FxAsync.ApiCall<Conversation> action) {
        busy = true;
        permissions();
        dialog.getDialogPane().lookupButton(ButtonType.CLOSE).setDisable(true);
        dialog.setOnCloseRequest(e -> { if (busy) e.consume(); });
        FxAsync.run(action, updated -> {
            if (!dialog.isShowing()) return;
            changed = true;
            room = updated;
            knownId.clear();
            dialog.setOnCloseRequest(null);
            dialog.getDialogPane().lookupButton(ButtonType.CLOSE).setDisable(false);
            refresh();
        }, this::failed);
    }
    private void failed(ApiException error) {
        if (!dialog.isShowing()) return;
        busy = false;
        dialog.setOnCloseRequest(null);
        dialog.getDialogPane().lookupButton(ButtonType.CLOSE).setDisable(false);
        info.setText(error.getMessage());
        permissions();
        if (error.getStatus() == 401 || error.getStatus() == 403 || error.getStatus() == 404) {
            dialog.close();
            report.accept(error);
        }
    }
}
