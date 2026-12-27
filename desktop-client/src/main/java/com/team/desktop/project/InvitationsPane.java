package com.team.desktop.project;

import java.util.ArrayList;
import java.util.List;

import com.team.desktop.github.ApiException;
import com.team.desktop.github.FxAsync;
import com.team.desktop.project.ProjectModels.*;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Button;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.Spinner;
import javafx.scene.control.TextField;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/* Onglet "Invitations" (réservé aux ADMIN du projet) : email, lien partageable, suivi et annulation. */
public class InvitationsPane extends VBox {

    private final ProjectApiClient api;

    private final Label statusLabel = new Label();
    private final Label nonAdminNotice = new Label("Seuls les administrateurs du projet peuvent envoyer ou gérer les invitations.");
    private final VBox adminContent = new VBox(14);

    private final TextField emailField = new TextField();
    private final ComboBox<String> emailRoleBox = new ComboBox<>();
    private final Spinner<Integer> emailDaysSpinner = new Spinner<>(1, 90, 7);
    private final Button sendEmailBtn = new Button("Envoyer l'invitation");

    private final ComboBox<String> linkRoleBox = new ComboBox<>();
    private final Spinner<Integer> linkDaysSpinner = new Spinner<>(1, 90, 7);
    private final Button createLinkBtn = new Button("Générer un lien");
    private final HBox generatedLinkBox = new HBox(10);
    private final TextField generatedLinkField = new TextField();

    private final ComboBox<String> statusFilterBox = new ComboBox<>();
    private final VBox invitationsList = new VBox(8);

    private ProjectItem currentProject;

    public InvitationsPane(ProjectApiClient api) {
        this.api = api;
        setSpacing(14);
        setPadding(new Insets(12, 0, 4, 0));

        statusLabel.getStyleClass().add("status");
        statusLabel.setWrapText(true);
        hideNode(statusLabel);

        nonAdminNotice.getStyleClass().add("empty-label");
        nonAdminNotice.setWrapText(true);
        hideNode(nonAdminNotice);

        adminContent.getChildren().addAll(
                buildEmailInviteCard(),
                buildLinkInviteCard(),
                buildListHeader(),
                invitationsList
        );

        getChildren().addAll(statusLabel, nonAdminNotice, adminContent);
    }

    private VBox buildEmailInviteCard() {
        Label heading = new Label("Inviter par email");
        heading.getStyleClass().add("field-label");

        emailField.setPromptText("collegue@equipe.com");
        emailField.setPrefWidth(230);

        emailRoleBox.getItems().setAll(ProjectLabels.PROJECT_ROLES);
        emailRoleBox.setValue("USER");
        emailRoleBox.setConverter(roleConverter());

        emailDaysSpinner.setPrefWidth(72);
        Label daysLbl = new Label("j.");
        daysLbl.getStyleClass().add("muted");

        sendEmailBtn.getStyleClass().add("primary");
        sendEmailBtn.setOnAction(e -> handleSendEmail());

        HBox row = new HBox(10, emailField, emailRoleBox, emailDaysSpinner, daysLbl, sendEmailBtn);
        row.setAlignment(Pos.CENTER_LEFT);

        VBox card = new VBox(8, heading, row);
        card.getStyleClass().add("issue-form");
        return card;
    }

    private VBox buildLinkInviteCard() {
        Label heading = new Label("Générer un lien d'invitation partageable");
        heading.getStyleClass().add("field-label");

        linkRoleBox.getItems().setAll(ProjectLabels.PROJECT_ROLES);
        linkRoleBox.setValue("USER");
        linkRoleBox.setConverter(roleConverter());

        linkDaysSpinner.setPrefWidth(72);
        Label daysLbl = new Label("j.");
        daysLbl.getStyleClass().add("muted");

        createLinkBtn.getStyleClass().add("secondary");
        createLinkBtn.setOnAction(e -> handleCreateLink());

        HBox row = new HBox(10, linkRoleBox, linkDaysSpinner, daysLbl, createLinkBtn);
        row.setAlignment(Pos.CENTER_LEFT);

        generatedLinkField.setEditable(false);
        HBox.setHgrow(generatedLinkField, Priority.ALWAYS);
        Button copyBtn = new Button("Copier");
        copyBtn.getStyleClass().addAll("secondary", "proj-btn-sm");
        copyBtn.setOnAction(e -> copyToClipboard(generatedLinkField.getText(), "Lien d'invitation copié dans le presse-papiers."));

        generatedLinkBox.getChildren().setAll(generatedLinkField, copyBtn);
        generatedLinkBox.setAlignment(Pos.CENTER_LEFT);
        hideNode(generatedLinkBox);

        VBox card = new VBox(8, heading, row, generatedLinkBox);
        card.getStyleClass().add("issue-form");
        return card;
    }

    private HBox buildListHeader() {
        Label title = new Label("Invitations du projet");
        title.getStyleClass().add("field-label");

        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);

        List<String> filterOptions = new ArrayList<>();
        filterOptions.add(null);
        filterOptions.addAll(ProjectLabels.INVITATION_STATUSES);
        statusFilterBox.getItems().setAll(filterOptions);
        statusFilterBox.setValue(null);
        statusFilterBox.setConverter(new StringConverter<>() {
            @Override
            public String toString(String s) {
                return ProjectLabels.invitationStatusLabel(s);
            }

            @Override
            public String fromString(String string) {
                return string;
            }
        });
        statusFilterBox.valueProperty().addListener((obs, oldVal, newVal) -> refreshInvitations());

        HBox bar = new HBox(10, title, spacer, statusFilterBox);
        bar.setAlignment(Pos.CENTER_LEFT);
        return bar;
    }

    public void loadProject(ProjectItem project) {
        this.currentProject = project;
        clearStatus();
        hideNode(generatedLinkBox);

        if (project == null) {
            hideNode(nonAdminNotice);
            hideNode(adminContent);
            return;
        }

        if (!project.isAdmin()) {
            showNode(nonAdminNotice);
            hideNode(adminContent);
            return;
        }

        hideNode(nonAdminNotice);
        showNode(adminContent);
        refreshInvitations();
    }

    public void refreshInvitations() {
        if (currentProject == null || !currentProject.isAdmin()) {
            return;
        }
        Long projectId = currentProject.id();
        String filter = statusFilterBox.getValue();
        invitationsList.getChildren().setAll(mutedLabel("Chargement des invitations..."));

        FxAsync.run(() -> api.listProjectInvitations(projectId, filter),
                items -> {
                    if (currentProject == null || !projectId.equals(currentProject.id())) {
                        return;
                    }
                    renderInvitations(items);
                },
                this::showError);
    }

    private void renderInvitations(List<InvitationItem> items) {
        invitationsList.getChildren().clear();
        if (items.isEmpty()) {
            invitationsList.getChildren().add(mutedLabel("Aucune invitation pour ce filtre."));
            return;
        }

        for (InvitationItem inv : items) {
            String titleText = inv.isLink()
                    ? "Lien partageable  ·  " + abbreviateToken(inv.invitationToken())
                    : inv.invitedEmail();

            Label title = new Label(titleText);
            title.getStyleClass().add("row-title");

            Label meta = new Label(ProjectLabels.invitationTypeLabel(inv.type())
                    + "  ·  Rôle : " + ProjectLabels.roleLabel(inv.proposedRole())
                    + "  ·  Expire le " + ProjectLabels.formatDate(inv.expirationDate()));
            meta.getStyleClass().add("row-meta");

            VBox info = new VBox(2, title, meta);

            Label badge = new Label(ProjectLabels.invitationStatusLabel(inv.status()));
            badge.getStyleClass().addAll("badge", ProjectLabels.invitationStatusClass(inv.status()));

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            HBox row = new HBox(10, info, spacer, badge);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("activity-row");

            if (inv.isPending()) {
                Button copyBtn = new Button("Copier lien");
                copyBtn.getStyleClass().addAll("secondary", "proj-btn-sm");
                String copyValue = inv.inviteUrl() != null && !inv.inviteUrl().isBlank()
                        ? inv.inviteUrl()
                        : inv.invitationToken();
                copyBtn.setOnAction(e -> copyToClipboard(copyValue, "Lien / token copié."));

                Button cancelBtn = new Button("Annuler");
                cancelBtn.getStyleClass().addAll("danger", "proj-btn-sm");
                cancelBtn.setOnAction(e -> handleCancel(inv));

                row.getChildren().addAll(copyBtn, cancelBtn);
            }

            invitationsList.getChildren().add(row);
        }
    }

    private void handleSendEmail() {
        if (currentProject == null) {
            return;
        }
        String email = emailField.getText().trim();
        if (email.isEmpty() || !email.contains("@")) {
            showErrorText("Saisis une adresse email valide.");
            return;
        }
        sendEmailBtn.setDisable(true);
        clearStatus();
        Long projectId = currentProject.id();

        FxAsync.run(() -> api.sendEmailInvitation(
                        projectId,
                        new EmailInvitePayload(email, emailRoleBox.getValue(), emailDaysSpinner.getValue())),
                created -> {
                    sendEmailBtn.setDisable(false);
                    emailField.clear();
                    showSuccess("Invitation envoyée à " + created.invitedEmail() + ".");
                    refreshInvitations();
                },
                error -> {
                    sendEmailBtn.setDisable(false);
                    showError(error);
                });
    }

    private void handleCreateLink() {
        if (currentProject == null) {
            return;
        }
        createLinkBtn.setDisable(true);
        clearStatus();
        Long projectId = currentProject.id();

        FxAsync.run(() -> api.createLinkInvitation(
                        projectId,
                        new LinkInvitePayload(linkRoleBox.getValue(), linkDaysSpinner.getValue())),
                created -> {
                    createLinkBtn.setDisable(false);
                    String link = created.inviteUrl() != null ? created.inviteUrl() : created.invitationToken();
                    generatedLinkField.setText(link);
                    showNode(generatedLinkBox);
                    showSuccess("Lien partageable généré (expire le " + ProjectLabels.formatDate(created.expirationDate()) + ").");
                    refreshInvitations();
                },
                error -> {
                    createLinkBtn.setDisable(false);
                    showError(error);
                });
    }

    private void handleCancel(InvitationItem inv) {
        if (currentProject == null) {
            return;
        }
        clearStatus();
        Long projectId = currentProject.id();
        FxAsync.run(() -> {
                    api.cancelInvitation(projectId, inv.id());
                    return null;
                },
                ignored -> {
                    showSuccess("Invitation annulée.");
                    refreshInvitations();
                },
                this::showError);
    }

    private void copyToClipboard(String text, String confirmation) {
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        Clipboard.getSystemClipboard().setContent(content);
        showSuccess(confirmation);
    }

    private static String abbreviateToken(String token) {
        if (token == null) {
            return "";
        }
        return token.length() > 14 ? token.substring(0, 14) + "…" : token;
    }

    private void clearStatus() {
        statusLabel.setText("");
        statusLabel.getStyleClass().remove("error");
        hideNode(statusLabel);
    }

    private void showSuccess(String msg) {
        statusLabel.getStyleClass().remove("error");
        statusLabel.setText(msg);
        showNode(statusLabel);
    }

    private void showError(ApiException err) {
        showErrorText(err.getMessage());
    }

    private void showErrorText(String msg) {
        if (!statusLabel.getStyleClass().contains("error")) {
            statusLabel.getStyleClass().add("error");
        }
        statusLabel.setText("Erreur : " + msg);
        showNode(statusLabel);
    }

    private static void showNode(javafx.scene.Node node) {
        node.setVisible(true);
        node.setManaged(true);
    }

    private static void hideNode(javafx.scene.Node node) {
        node.setVisible(false);
        node.setManaged(false);
    }

    private static Label mutedLabel(String text) {
        Label l = new Label(text);
        l.getStyleClass().add("empty-label");
        return l;
    }

    private static StringConverter<String> roleConverter() {
        return new StringConverter<>() {
            @Override
            public String toString(String role) {
                return ProjectLabels.roleLabel(role);
            }

            @Override
            public String fromString(String s) {
                return s;
            }
        };
    }
}
