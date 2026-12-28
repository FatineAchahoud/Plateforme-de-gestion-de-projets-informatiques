package com.team.desktop.project;

import java.util.List;
import java.util.Map;
import java.util.Optional;

import com.team.desktop.github.ApiException;
import com.team.desktop.github.FxAsync;
import com.team.desktop.project.ProjectModels.*;

import javafx.geometry.Insets;
import javafx.geometry.Pos;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.ComboBox;
import javafx.scene.control.Label;
import javafx.scene.control.TextField;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.StringConverter;

/* Onglet "Équipe & rôles" : membres du projet, ajout, promotion/rétrogradation, retrait et départ. */
public class TeamMembersPane extends VBox {

    private final ProjectApiClient api;
    private final Runnable onProjectStructureChanged;

    private final Label statusLabel = new Label();
    private final VBox addMemberCard = new VBox(10);
    private final TextField userIdField = new TextField();
    private final TextField emailField = new TextField();
    private final ComboBox<String> roleBox = new ComboBox<>();
    private final Button addButton = new Button("Ajouter");

    private final VBox membersList = new VBox(8);
    private final Button leaveButton = new Button("Quitter ce projet");

    private ProjectItem currentProject;

    public TeamMembersPane(ProjectApiClient api, Runnable onProjectStructureChanged) {
        this.api = api;
        this.onProjectStructureChanged = onProjectStructureChanged;

        setSpacing(14);
        setPadding(new Insets(12, 0, 4, 0));

        statusLabel.getStyleClass().add("status");
        statusLabel.setWrapText(true);
        statusLabel.setManaged(false);
        statusLabel.setVisible(false);

        buildAddMemberForm();

        leaveButton.getStyleClass().add("danger");
        leaveButton.setOnAction(e -> confirmLeave());

        Region footerSpacer = new Region();
        HBox.setHgrow(footerSpacer, Priority.ALWAYS);
        HBox footer = new HBox(10, footerSpacer, leaveButton);
        footer.setAlignment(Pos.CENTER_RIGHT);

        getChildren().addAll(statusLabel, addMemberCard, membersList, footer);
    }

    private void buildAddMemberForm() {
        Label heading = new Label("Ajouter un membre directement");
        heading.getStyleClass().add("field-label");

        userIdField.setPromptText("ID utilisateur (ex. 2)");
        userIdField.setPrefWidth(155);

        emailField.setPromptText(api.supportsUserLookup()
                ? "ou email (recherche auto)"
                : "Email (optionnel)");
        emailField.setPrefWidth(220);

        roleBox.getItems().setAll(ProjectLabels.PROJECT_ROLES);
        roleBox.setValue("USER");
        roleBox.setConverter(roleConverter());

        addButton.getStyleClass().add("primary");
        addButton.setOnAction(e -> handleAddMember());

        HBox row = new HBox(10, userIdField, emailField, roleBox, addButton);
        row.setAlignment(Pos.CENTER_LEFT);

        addMemberCard.getChildren().addAll(heading, row);
        addMemberCard.getStyleClass().add("issue-form");
    }

    public void loadProject(ProjectItem project) {
        this.currentProject = project;
        clearStatus();
        if (project == null) {
            membersList.getChildren().clear();
            setAddFormVisible(false);
            leaveButton.setDisable(true);
            return;
        }
        setAddFormVisible(project.isAdmin());
        leaveButton.setDisable(false);
        refreshMembers();
    }

    public void refreshMembers() {
        if (currentProject == null) {
            return;
        }
        Long projectId = currentProject.id();
        membersList.getChildren().setAll(mutedLabel("Chargement des membres..."));

        FxAsync.run(() -> {
                    List<MemberItem> members = api.listMembers(projectId);
                    List<Long> ids = members.stream().map(MemberItem::userId).toList();
                    Map<Long, UserProfile> profiles = api.lookupUsersSafely(ids);
                    return new LoadedMembers(members, profiles);
                },
                loaded -> {
                    if (currentProject == null || !projectId.equals(currentProject.id())) {
                        return;
                    }
                    renderMembers(loaded.members(), loaded.profiles());
                },
                this::showError);
    }

    private void renderMembers(List<MemberItem> members, Map<Long, UserProfile> profiles) {
        membersList.getChildren().clear();
        if (members.isEmpty()) {
            membersList.getChildren().add(mutedLabel("Aucun membre enregistré."));
            return;
        }

        boolean isAdmin = currentProject != null && currentProject.isAdmin();

        for (MemberItem member : members) {
            UserProfile profile = profiles.get(member.userId());
            String displayName = profile != null
                    ? profile.fullName()
                    : "Utilisateur #" + member.userId();
            String displayEmail = member.userEmail() != null && !member.userEmail().isBlank()
                    ? member.userEmail()
                    : (profile != null && profile.email() != null ? profile.email() : "ID #" + member.userId());

            Label nameLabel = new Label(displayName);
            nameLabel.getStyleClass().add("row-title");

            Label metaLabel = new Label(displayEmail + "  ·  Rejoint le " + ProjectLabels.formatDate(member.joinedAt()));
            metaLabel.getStyleClass().add("row-meta");

            VBox info = new VBox(2, nameLabel, metaLabel);

            Label roleBadge = new Label(ProjectLabels.roleLabel(member.projectRole()));
            roleBadge.getStyleClass().addAll("badge", member.isAdmin() ? "ok" : "off");

            Region spacer = new Region();
            HBox.setHgrow(spacer, Priority.ALWAYS);

            HBox row = new HBox(10, info, spacer, roleBadge);
            row.setAlignment(Pos.CENTER_LEFT);
            row.getStyleClass().add("activity-row");

            if (isAdmin) {
                String targetRole = member.isAdmin() ? "USER" : "ADMIN";
                Button toggleRoleBtn = new Button(member.isAdmin() ? "Passer Membre" : "Passer Admin");
                toggleRoleBtn.getStyleClass().addAll("secondary", "proj-btn-sm");
                toggleRoleBtn.setOnAction(e -> changeRole(member, targetRole));

                Button removeBtn = new Button("Retirer");
                removeBtn.getStyleClass().addAll("danger", "proj-btn-sm");
                removeBtn.setOnAction(e -> confirmRemove(member, displayName));

                row.getChildren().addAll(toggleRoleBtn, removeBtn);
            }

            membersList.getChildren().add(row);
        }
    }

    private void handleAddMember() {
        if (currentProject == null) {
            return;
        }
        String rawId = userIdField.getText().trim();
        String rawEmail = emailField.getText().trim();
        String role = roleBox.getValue();

        if (rawId.isEmpty() && rawEmail.isEmpty()) {
            showErrorText("Indique un ID utilisateur (ou un email si connecté via la Gateway).");
            return;
        }

        addButton.setDisable(true);
        clearStatus();
        Long projectId = currentProject.id();

        FxAsync.run(() -> {
                    Long resolvedId;
                    String resolvedEmail = rawEmail.isEmpty() ? null : rawEmail;

                    if (!rawId.isEmpty()) {
                        try {
                            resolvedId = Long.parseLong(rawId);
                        } catch (NumberFormatException ex) {
                            throw new ApiException(400, "L'ID utilisateur doit être un nombre entier positif.");
                        }
                    } else {
                        Optional<UserProfile> found = api.lookupUserByEmail(rawEmail);
                        if (found.isEmpty()) {
                            throw new ApiException(404,
                                    "Aucun utilisateur trouvé pour cet email (saisis directement son ID si auth-service n'est pas connecté).");
                        }
                        resolvedId = found.get().id();
                        resolvedEmail = found.get().email();
                    }
                    return api.addMember(projectId, new AddMemberPayload(resolvedId, resolvedEmail, role));
                },
                added -> {
                    addButton.setDisable(false);
                    userIdField.clear();
                    emailField.clear();
                    showSuccess("Membre #" + added.userId() + " ajouté en tant que " + ProjectLabels.roleLabel(added.projectRole()) + ".");
                    refreshMembers();
                    onProjectStructureChanged.run();
                },
                error -> {
                    addButton.setDisable(false);
                    showError(error);
                });
    }

    private void changeRole(MemberItem member, String newRole) {
        if (currentProject == null) {
            return;
        }
        clearStatus();
        Long projectId = currentProject.id();

        FxAsync.run(() -> api.updateMemberRole(projectId, member.userId(), newRole),
                updated -> {
                    showSuccess("Rôle mis à jour : " + ProjectLabels.roleLabel(updated.projectRole()) + ".");
                    refreshMembers();
                    onProjectStructureChanged.run();
                },
                this::showError);
    }

    private void confirmRemove(MemberItem member, String displayName) {
        if (currentProject == null) {
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Retirer " + displayName + " du projet « " + currentProject.name() + " » ?",
                ButtonType.OK, ButtonType.CANCEL);
        confirm.setHeaderText(null);
        confirm.showAndWait()
                .filter(btn -> btn == ButtonType.OK)
                .ifPresent(btn -> {
                    clearStatus();
                    Long projectId = currentProject.id();
                    FxAsync.run(() -> {
                                api.removeMember(projectId, member.userId());
                                return null;
                            },
                            ignored -> {
                                showSuccess("Membre retiré du projet.");
                                refreshMembers();
                                onProjectStructureChanged.run();
                            },
                            this::showError);
                });
    }

    private void confirmLeave() {
        if (currentProject == null) {
            return;
        }
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Quitter le projet « " + currentProject.name() + " » ?\n"
                        + "Si tu es le seul administrateur, tu devras d'abord promouvoir un autre membre ou supprimer le projet.",
                ButtonType.OK, ButtonType.CANCEL);
        confirm.setHeaderText(null);
        confirm.showAndWait()
                .filter(btn -> btn == ButtonType.OK)
                .ifPresent(btn -> {
                    clearStatus();
                    Long projectId = currentProject.id();
                    FxAsync.run(() -> {
                                api.leaveProject(projectId);
                                return null;
                            },
                            ignored -> onProjectStructureChanged.run(),
                            this::showError);
                });
    }

    private void setAddFormVisible(boolean visible) {
        addMemberCard.setManaged(visible);
        addMemberCard.setVisible(visible);
    }

    private void clearStatus() {
        statusLabel.setText("");
        statusLabel.setManaged(false);
        statusLabel.setVisible(false);
        statusLabel.getStyleClass().remove("error");
    }

    private void showSuccess(String message) {
        statusLabel.getStyleClass().remove("error");
        statusLabel.setText(message);
        statusLabel.setManaged(true);
        statusLabel.setVisible(true);
    }

    private void showError(ApiException error) {
        showErrorText(error.getMessage());
    }

    private void showErrorText(String message) {
        if (!statusLabel.getStyleClass().contains("error")) {
            statusLabel.getStyleClass().add("error");
        }
        statusLabel.setText("Erreur : " + message);
        statusLabel.setManaged(true);
        statusLabel.setVisible(true);
    }

    private static Label mutedLabel(String text) {
        Label label = new Label(text);
        label.getStyleClass().add("empty-label");
        return label;
    }

    private static StringConverter<String> roleConverter() {
        return new StringConverter<>() {
            @Override
            public String toString(String role) {
                return ProjectLabels.roleLabel(role);
            }

            @Override
            public String fromString(String string) {
                return string;
            }
        };
    }

    private record LoadedMembers(List<MemberItem> members, Map<Long, UserProfile> profiles) {
    }
}
