package com.team.desktop.project;

import java.util.List;

import com.team.desktop.github.ApiException;
import com.team.desktop.github.FxAsync;
import com.team.desktop.project.ProjectModels.*;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Dialog;
import javafx.scene.control.Label;
import javafx.scene.control.ScrollPane;
import javafx.scene.control.Separator;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;

/*
 * Fenêtre "Mes invitations & Rejoindre un projet" :
 *  1. Coller un lien ou un token d'invitation -> prévisualiser -> rejoindre le projet.
 *  2. Consulter ses invitations par email en attente -> accepter ou refuser.
 */
public class MyInvitationsDialog extends Dialog<Boolean> {

    private final ProjectApiClient api;

    private final Label feedbackLabel = new Label();
    private final TextField tokenField = new TextField();
    private final Button previewBtn = new Button("Vérifier");
    private final VBox previewCard = new VBox(8);

    private final VBox myInvitesList = new VBox(8);
    private boolean joinedAnyProject = false;

    public MyInvitationsDialog(ProjectApiClient api) {
        this.api = api;

        setTitle("Invitations & Rejoindre un projet");
        setHeaderText(null);
        getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        getDialogPane().setPrefWidth(620);

        feedbackLabel.getStyleClass().add("status");
        feedbackLabel.setWrapText(true);
        hide(feedbackLabel);

        /* Section 1 : Rejoindre via lien/token */
        Label joinTitle = new Label("Rejoindre un projet avec un lien ou un token");
        joinTitle.getStyleClass().add("field-label");

        tokenField.setPromptText("Colle le lien d'invitation ou le token...");
        HBox.setHgrow(tokenField, Priority.ALWAYS);

        previewBtn.getStyleClass().add("primary");
        previewBtn.setOnAction(e -> handlePreview());

        HBox tokenRow = new HBox(10, tokenField, previewBtn);
        tokenRow.setAlignment(Pos.CENTER_LEFT);

        previewCard.getStyleClass().add("issue-form");
        hide(previewCard);

        /* Section 2 : Mes invitations par email */
        Label inboxTitle = new Label("Mes invitations par email en attente");
        inboxTitle.getStyleClass().add("field-label");

        ScrollPane inboxScroll = new ScrollPane(myInvitesList);
        inboxScroll.setFitToWidth(true);
        inboxScroll.setPrefHeight(210);
        inboxScroll.getStyleClass().add("list-scroll");

        VBox content = new VBox(14,
                feedbackLabel,
                joinTitle,
                tokenRow,
                previewCard,
                new Separator(),
                inboxTitle,
                inboxScroll);
        content.setPadding(new Insets(18));
        getDialogPane().setContent(content);
        getDialogPane().getStylesheets().add(getClass().getResource("/com/team/desktop/tesserae.css").toExternalForm());
        getDialogPane().getStylesheets().add(getClass().getResource("/com/team/desktop/project/projects.css").toExternalForm());
        getDialogPane().getStyleClass().add("proj-dialog");
        setResultConverter(btn -> joinedAnyProject);

        loadMyPendingInvitations();
    }

    private void handlePreview() {
        String raw = tokenField.getText().trim();
        if (raw.isEmpty()) {
            showError("Colle d'abord un lien ou un token d'invitation.");
            return;
        }
        clearFeedback();
        previewBtn.setDisable(true);

        FxAsync.run(() -> api.previewInvitation(raw),
                inv -> {
                    previewBtn.setDisable(false);
                    renderPreview(inv);
                },
                error -> {
                    previewBtn.setDisable(false);
                    hide(previewCard);
                    showError(error.getMessage());
                });
    }

    private void renderPreview(InvitationItem inv) {
        previewCard.getChildren().clear();

        Label projName = new Label("Projet : " + inv.projectName());
        projName.getStyleClass().add("row-title");

        Label details = new Label("Rôle proposé : " + ProjectLabels.roleLabel(inv.proposedRole())
                + "  ·  Type : " + ProjectLabels.invitationTypeLabel(inv.type())
                + "  ·  Expire le " + ProjectLabels.formatDate(inv.expirationDate()));
        details.getStyleClass().add("row-meta");

        Label statusBadge = new Label(ProjectLabels.invitationStatusLabel(inv.status()));
        statusBadge.getStyleClass().addAll("badge", ProjectLabels.invitationStatusClass(inv.status()));

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox top = new HBox(10, projName, spacer, statusBadge);
        top.setAlignment(Pos.CENTER_LEFT);

        previewCard.getChildren().addAll(top, details);

        if (inv.isPending()) {
            Button acceptBtn = new Button("Rejoindre ce projet");
            acceptBtn.getStyleClass().add("primary");
            acceptBtn.setOnAction(e -> handleAccept(inv.invitationToken(), true));

            HBox actions = new HBox(10, acceptBtn);
            if (!inv.isLink()) {
                Button rejectBtn = new Button("Refuser");
                rejectBtn.getStyleClass().add("danger");
                rejectBtn.setOnAction(e -> handleReject(inv.invitationToken()));
                actions.getChildren().add(rejectBtn);
            }
            previewCard.getChildren().add(actions);
        }

        show(previewCard);
    }

    private void loadMyPendingInvitations() {
        myInvitesList.getChildren().setAll(muted("Chargement de tes invitations..."));

        FxAsync.run(api::listMyInvitations,
                this::renderInbox,
                error -> {
                    myInvitesList.getChildren().clear();
                    if (error.getStatus() == 400) {
                        myInvitesList.getChildren().add(muted(
                                "Connecte-toi avec ton email (écran de connexion / Gateway) pour voir tes invitations par email. "
                                        + "Tu peux toutefois rejoindre un projet ci-dessus avec un lien d'invitation."));
                    } else {
                        myInvitesList.getChildren().add(muted("Impossible de charger les invitations : " + error.getMessage()));
                    }
                });
    }

    private void renderInbox(List<InvitationItem> items) {
        myInvitesList.getChildren().clear();
        if (items.isEmpty()) {
            myInvitesList.getChildren().add(muted("Aucune invitation en attente pour ton adresse email."));
            return;
        }
        for (InvitationItem inv : items) {
            Label name = new Label(inv.projectName());
            name.getStyleClass().add("row-title");
            Label meta = new Label("Rôle : " + ProjectLabels.roleLabel(inv.proposedRole())
                    + "  ·  Expire le " + ProjectLabels.formatDate(inv.expirationDate()));
            meta.getStyleClass().add("row-meta");

            VBox info = new VBox(2, name, meta);
            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            Button acceptBtn = new Button("Accepter");
            acceptBtn.getStyleClass().addAll("primary", "proj-btn-sm");
            acceptBtn.setOnAction(e -> handleAccept(inv.invitationToken(), false));

            Button rejectBtn = new Button("Refuser");
            rejectBtn.getStyleClass().addAll("danger", "proj-btn-sm");
            rejectBtn.setOnAction(e -> handleReject(inv.invitationToken()));

            HBox row = new HBox(10, info, spacer, acceptBtn, rejectBtn);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("activity-row");
            myInvitesList.getChildren().add(row);
        }
    }

    private void handleAccept(String token, boolean fromPreview) {
        clearFeedback();
        FxAsync.run(() -> api.acceptInvitation(token),
                result -> {
                    joinedAnyProject = true;
                    showSuccess("Tu as rejoint le projet « " + result.invitation().projectName()
                            + " » (" + ProjectLabels.roleLabel(result.membership().projectRole()) + ") !");
                    if (fromPreview) {
                        tokenField.clear();
                        hide(previewCard);
                    }
                    loadMyPendingInvitations();
                },
                error -> showError(error.getMessage()));
    }

    private void handleReject(String token) {
        clearFeedback();
        FxAsync.run(() -> api.rejectInvitation(token),
                rejected -> {
                    showSuccess("Invitation pour « " + rejected.projectName() + " » refusée.");
                    hide(previewCard);
                    loadMyPendingInvitations();
                },
                error -> showError(error.getMessage()));
    }

    private void clearFeedback() {
        feedbackLabel.setText("");
        feedbackLabel.getStyleClass().remove("error");
        hide(feedbackLabel);
    }

    private void showSuccess(String msg) {
        feedbackLabel.getStyleClass().remove("error");
        feedbackLabel.setText(msg);
        show(feedbackLabel);
    }

    private void showError(String msg) {
        if (!feedbackLabel.getStyleClass().contains("error")) {
            feedbackLabel.getStyleClass().add("error");
        }
        feedbackLabel.setText("Erreur : " + msg);
        show(feedbackLabel);
    }

    private static Label muted(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("empty-label");
        l.setWrapText(true);
        return l;
    }

    private static void show(javafx.scene.Node node) {
        node.setVisible(true);
        node.setManaged(true);
    }

    private static void hide(javafx.scene.Node node) {
        node.setVisible(false);
        node.setManaged(false);
    }
}
