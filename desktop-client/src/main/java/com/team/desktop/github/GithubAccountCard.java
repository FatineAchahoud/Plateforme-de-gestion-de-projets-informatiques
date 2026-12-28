package com.team.desktop.github;

import java.util.function.Consumer;

import com.team.desktop.ui.Assets;

import javafx.animation.FadeTransition;
import javafx.animation.Interpolator;
import javafx.animation.ParallelTransition;
import javafx.animation.PauseTransition;
import javafx.animation.TranslateTransition;
import javafx.geometry.Pos;
import javafx.scene.Node;
import javafx.scene.control.Alert;
import javafx.scene.control.Button;
import javafx.scene.control.ButtonType;
import javafx.scene.control.Label;
import javafx.scene.control.MenuButton;
import javafx.scene.control.MenuItem;
import javafx.scene.control.ProgressIndicator;
import javafx.scene.input.Clipboard;
import javafx.scene.input.ClipboardContent;
import javafx.scene.layout.HBox;
import javafx.scene.layout.Priority;
import javafx.scene.layout.Region;
import javafx.scene.layout.VBox;
import javafx.util.Duration;

/*
 * Le compte GitHub : statut, connexion par device flow, déconnexion.
 * Connecté, il se réduit au petit menu en haut de la page (voir menu()) ; la carte ne sert qu'à se connecter.
 */
public class GithubAccountCard extends VBox {

    private final IntegrationApi api;
    private final Consumer<String> openUrl;
    private final Runnable onAccountChanged;

    private final Label badge = new Label();
    private final Label statusLabel = new Label();
    private final Button connectButton = new Button("Connecter GitHub");
    private final MenuButton accountMenu = new MenuButton();
    private final Button openButton = new Button("Ouvrir la page GitHub");
    private final HBox codeTiles = new HBox(6);
    private final VBox codeBox = new VBox();

    private String verificationUri;
    private int pollInterval;
    private boolean polling;

    /* onAccountChanged : prévient la page quand le compte vient d'être connecté ou déconnecté */
    public GithubAccountCard(IntegrationApi api, Consumer<String> openUrl, Runnable onAccountChanged) {
        this.api = api;
        this.openUrl = openUrl;
        this.onAccountChanged = onAccountChanged;

        Label cardTitle = new Label("Compte GitHub");
        cardTitle.getStyleClass().add("card-title");
        Region spacer = new Region();
        HBox.setHgrow(spacer, Priority.ALWAYS);
        HBox header = new HBox(14, Assets.emblem("emblem-github.png", 52), cardTitle, spacer, badge);
        header.setAlignment(Pos.CENTER_LEFT);
        badge.getStyleClass().add("badge");

        statusLabel.getStyleClass().add("status");
        statusLabel.setWrapText(true);
        connectButton.getStyleClass().add("primary");
        openButton.getStyleClass().add("secondary");
        HBox actions = new HBox(10, connectButton);

        MenuItem disconnectItem = new MenuItem("Se déconnecter de GitHub");
        disconnectItem.setOnAction(event -> confirmDisconnect());
        accountMenu.getItems().add(disconnectItem);
        accountMenu.getStyleClass().add("gh-account");
        accountMenu.setMinWidth(Region.USE_PREF_SIZE);

        /* Zone du code : visible seulement pendant la connexion */
        Label step1 = new Label("I · Ton code, déjà copié dans le presse-papiers");
        step1.getStyleClass().add("muted");
        Label step2 = new Label("II · Colle-le sur GitHub, puis clique sur Authorize");
        step2.getStyleClass().add("muted");
        codeTiles.setAlignment(Pos.CENTER_LEFT);
        ProgressIndicator spinner = new ProgressIndicator();
        spinner.setPrefSize(20, 20);
        Label waitingLabel = new Label("En attente de ton autorisation...");
        waitingLabel.getStyleClass().add("muted");
        HBox waiting = new HBox(10, spinner, waitingLabel);
        waiting.setAlignment(Pos.CENTER_LEFT);
        codeBox.getChildren().addAll(step1, codeTiles, step2, openButton, waiting);
        codeBox.getStyleClass().add("code-box");

        getChildren().addAll(header, statusLabel, actions, codeBox);
        getStyleClass().addAll("card", "gh-card");

        connectButton.setOnAction(event -> startConnection());
        openButton.setOnAction(event -> openUrl.accept(verificationUri));

        show(connectButton, false);
        show(codeBox, false);
        show(accountMenu, false);
        show(this, false);   /* rien à l'écran tant que le statut n'est pas connu */
    }

    /* Le petit menu "aliiiimc" à placer en haut de la page */
    public Node menu() {
        return accountMenu;
    }

    /* Relit le statut auprès du service */
    public void refresh() {
        polling = false;
        setInfo("Vérification de la connexion GitHub...");
        FxAsync.run(() -> api.get("/api/integration/github/status", GithubModels.Status.class),
                this::showStatus,
                this::showError);
    }

    private void showStatus(GithubModels.Status status) {
        show(codeBox, false);
        connectButton.setDisable(false);
        setBadge(status.connected());
        accountMenu.setText(status.githubLogin());
        show(accountMenu, status.connected());
        show(this, !status.connected());
        if (!status.connected()) {
            setInfo("Connecte ton compte GitHub pour lier un dépôt à tes projets.");
            show(connectButton, true);
        }
    }

    private void startConnection() {
        connectButton.setDisable(true);
        FxAsync.run(() -> api.post("/api/integration/github/device/start", null, GithubModels.DeviceStart.class),
                start -> {
                    verificationUri = start.verificationUri();
                    pollInterval = Math.max(start.interval(), 5);
                    copyToClipboard(start.userCode());

                    setInfo("Connexion en cours...");
                    show(connectButton, false);
                    show(codeBox, true);
                    showCode(start.userCode());
                    openUrl.accept(verificationUri);   /* ouvre directement github.com/login/device */

                    polling = true;
                    schedulePoll();
                },
                error -> {
                    connectButton.setDisable(false);
                    showError(error);
                });
    }

    /* Une tessère par caractère, posées l'une après l'autre */
    private void showCode(String code) {
        codeTiles.getChildren().clear();
        for (int i = 0; i < code.length(); i++) {
            char character = code.charAt(i);
            Label piece = new Label(String.valueOf(character));
            piece.getStyleClass().add(character == '-' ? "code-sep" : "code-tile");
            piece.setOpacity(0);
            piece.setTranslateY(-16);
            codeTiles.getChildren().add(piece);

            TranslateTransition drop = new TranslateTransition(Duration.millis(260), piece);
            drop.setToY(0);
            drop.setInterpolator(Interpolator.EASE_OUT);
            FadeTransition appear = new FadeTransition(Duration.millis(260), piece);
            appear.setToValue(1);
            ParallelTransition place = new ParallelTransition(drop, appear);
            place.setDelay(Duration.millis(i * 70));
            place.play();
        }
    }

    /* Attend l'intervalle demandé par GitHub, puis demande l'état : jamais deux poll en même temps */
    private void schedulePoll() {
        PauseTransition pause = new PauseTransition(Duration.seconds(pollInterval));
        pause.setOnFinished(event -> poll());
        pause.play();
    }

    private void poll() {
        if (!polling) {
            return;
        }
        FxAsync.run(() -> api.post("/api/integration/github/device/poll", null, GithubModels.DevicePoll.class),
                result -> handlePoll(result.status()),
                error -> {
                    polling = false;
                    showError(error);
                });
    }

    private void handlePoll(String status) {
        if (!polling) {
            return;
        }
        switch (status) {
            case "PENDING" -> schedulePoll();
            case "SLOW_DOWN" -> {
                pollInterval += 5;
                schedulePoll();
            }
            case "AUTHORIZED" -> {
                refresh();
                onAccountChanged.run();
            }
            case "DENIED" -> stopWithMessage("Connexion refusée sur GitHub.");
            default -> stopWithMessage("Le code a expiré. Clique sur « Connecter GitHub » pour recommencer.");
        }
    }

    private void stopWithMessage(String message) {
        polling = false;
        show(codeBox, false);
        show(connectButton, true);
        connectButton.setDisable(false);
        setInfo(message);
    }

    private void confirmDisconnect() {
        Alert confirm = new Alert(Alert.AlertType.CONFIRMATION,
                "Supprimer la connexion GitHub de ce compte ?", ButtonType.OK, ButtonType.CANCEL);
        confirm.setHeaderText(null);
        confirm.showAndWait()
                .filter(button -> button == ButtonType.OK)
                .ifPresent(button -> FxAsync.run(() -> {
                            api.delete("/api/integration/github/account");
                            return null;
                        },
                        ignored -> {
                            refresh();
                            onAccountChanged.run();
                        },
                        this::showError));
    }

    private void setBadge(boolean connected) {
        badge.setText(connected ? "Connecté" : "Non connecté");
        badge.getStyleClass().removeAll("ok", "off");
        badge.getStyleClass().add(connected ? "ok" : "off");
    }

    private void copyToClipboard(String text) {
        ClipboardContent content = new ClipboardContent();
        content.putString(text);
        Clipboard.getSystemClipboard().setContent(content);
    }

    private void setInfo(String message) {
        statusLabel.getStyleClass().remove("error");
        statusLabel.setText(message);
    }

    private void showError(ApiException error) {
        show(this, true);
        if (!statusLabel.getStyleClass().contains("error")) {
            statusLabel.getStyleClass().add("error");
        }
        statusLabel.setText("Erreur : " + error.getMessage());
        show(connectButton, true);
        connectButton.setDisable(false);
    }

    /* Cache un élément ET libère sa place dans la mise en page */
    static void show(Node node, boolean visible) {
        node.setVisible(visible);
        node.setManaged(visible);
    }
}
