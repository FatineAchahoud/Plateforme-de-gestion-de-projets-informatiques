package com.team.desktop.collaboration;

import com.team.desktop.github.ApiException;
import com.team.desktop.github.FxAsync;
import javafx.fxml.FXML;
import javafx.fxml.FXMLLoader;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.geometry.Insets;

import java.io.IOException;
import java.util.*;
import static com.team.desktop.collaboration.ChatModels.*;
import static com.team.desktop.collaboration.MessagePane.show;

public final class CollaborationPage extends VBox {
    private static final String PROJECTS = "Canaux de projet", GROUPS = "Groupes", DIRECT = "Privés";
    private final ChatApi api = new ChatApi();
    private final List<Conversation> available = new ArrayList<>();
    private Login session;
    private int revision;
    private boolean selectingProject;
    private boolean filtering;
    private MessagePane messages;
    private LiveChat live;
    @FXML private Label liveStatus;
    @FXML private Button notifications;
    private Map<UUID,Long> unread=Map.of();
    private NotificationPanel panel;
    private int inboxTicks;
    private boolean fetchingInbox, inboxDirty, navigating;
    private final javafx.animation.Timeline reading=new javafx.animation.Timeline();
    private final javafx.animation.PauseTransition inboxDelay=new javafx.animation.PauseTransition(javafx.util.Duration.millis(150));
    private javafx.stage.Window owner;
    private final javafx.event.EventHandler<javafx.stage.WindowEvent> shutdown = e -> logout();

    @FXML private VBox signIn, accountBox, messageHost;
    @FXML private HBox workspace;
    @FXML private Label account, loginNotice, notice, kind, roomTitle;
    @FXML private TextField email, search;
    @FXML private PasswordField password;
    @FXML private Button loginButton, generalButton, newButton, memberButton;
    @FXML private ComboBox<String> scope;
    @FXML private ComboBox<Project> projects;
    @FXML private ListView<Conversation> rooms;

    public CollaborationPage() {
        var loader = new FXMLLoader(getClass().getResource("chat.fxml"));
        loader.setRoot(this);
        loader.setController(this);
        try { loader.load(); }
        catch (IOException ex) { throw new IllegalStateException("Impossible de charger la vue Collaboration.", ex); }
    }
    @FXML private void initialize() {
        getStylesheets().add(getClass().getResource("chat.css").toExternalForm());
        messages = new MessagePane(api, this::problem);
        reading.getKeyFrames().add(new javafx.animation.KeyFrame(javafx.util.Duration.seconds(1),e->messages.markVisible()));
        reading.getKeyFrames().add(new javafx.animation.KeyFrame(javafx.util.Duration.seconds(1),e->{
            if(++inboxTicks%30==0 && getScene()!=null)scheduleInbox();
        }));
        reading.setCycleCount(javafx.animation.Animation.INDEFINITE);
        inboxDelay.setOnFinished(e->fetchInbox());
        live = new LiveChat(new LiveChat.View() {
            public void status(String text) { liveStatus.setText(text); }
            public void inbox() { scheduleInbox(); }
            public void disconnected() { messages.disconnected(); }
            public void subscribed() { messages.catchUp(); }
            public void message(Message message) { messages.receive(List.of(message), false, false); }
            public void denied(boolean expired) {
                messages.clear();
                problem(new ApiException(expired ? 401 : 403, expired ? "Session expirée." : "Accès à la conversation retiré."));
            }
        });
        VBox.setVgrow(messages, Priority.ALWAYS);
        messageHost.getChildren().add(messages);
        scope.getItems().setAll(PROJECTS, GROUPS, DIRECT);
        scope.setValue(PROJECTS);
        scope.setOnAction(e -> { if(!navigating){search.clear(); refresh();} });
        projects.setOnAction(e -> { if (!selectingProject && session != null) loadRooms(null); });
        search.textProperty().addListener((o, a, b) -> filter(selectedId()));
        rooms.getSelectionModel().selectedItemProperty().addListener((o,a,b) -> {
            if (!filtering) selected(b);
        });
        rooms.setCellFactory(view -> new ListCell<>() {
            @Override protected void updateItem(Conversation item, boolean empty) {
                super.updateItem(item, empty);
                if (empty || item == null || session == null) { setGraphic(null); return; }
                long count=unread.getOrDefault(item.id(),0L);
                var name = new Label(item.label(session.user().id())+(count==0?"":"  ·  "+count));
                name.getStyleClass().add("chat-room-name");
                String detail = item.type() == Type.PROJECT ? "#" + item.channelKey() : item.category();
                var sub = new Label(detail);
                sub.getStyleClass().add("chat-meta");
                setGraphic(new VBox(2, name, sub));
            }
        });
        parentProperty().addListener((o, old, next) -> {
            if (next == null) {
                revision++;
                loginButton.setDisable(false);
                loginNotice.setText("");
                clearRooms();
            } else if (session != null && next != null) refresh();
        });
        logout();
    }
    @FXML private void login() {
        if (loginButton.isDisabled()) return;
        String mail = email.getText().strip(), secret = password.getText();
        if (mail.isEmpty() || secret.isEmpty()) { loginNotice.setText("Saisissez votre e-mail et votre mot de passe."); return; }
        password.clear();
        int request = ++revision;
        loginButton.setDisable(true);
        loginNotice.setText("Connexion…");
        FxAsync.run(() -> api.login(mail, secret), logged -> {
            if (request != revision) return;
            session = logged;
            reading.play();
            owner = getScene() == null ? null : getScene().getWindow();
            if (owner != null) owner.addEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, shutdown);
            live.select(logged, null);
            account.setText("Compte chat · " + logged.user().email());
            show(signIn, false);
            show(workspace, true);
            show(accountBox, true);
            loginButton.setDisable(false);
            refresh();
        }, error -> {
            if (request != revision) return;
            loginButton.setDisable(false);
            loginNotice.setText(error.getMessage());
        });
    }
    @FXML private void logout() {
        revision++;
        if (owner != null) owner.removeEventHandler(javafx.stage.WindowEvent.WINDOW_HIDDEN, shutdown);
        owner = null;
        live.close();
        reading.stop(); inboxDelay.stop(); unread=Map.of();
        if(panel!=null){panel.close();panel=null;}
        fetchingInbox=false;inboxDirty=false;notifications.setText("Notifications");
        session = null;
        clearRooms();
        projects.getItems().clear();
        projects.setValue(null);
        search.clear();
        password.clear();
        email.clear();
        loginNotice.setText("");
        loginButton.setDisable(false);
        account.setText("");
        note("");
        show(accountBox, false);
        show(workspace, false);
        show(signIn, true);
    }
    @FXML private void refresh() {
        scheduleInbox();
        UUID preferred = selectedId();
        if (session == null) return;
        if (!PROJECTS.equals(scope.getValue())) { loadRooms(preferred); return; }
        var previous = projects.getValue();
        int request = ++revision;
        var login = session;
        clearRooms();
        actions();
        newButton.setDisable(true);
        generalButton.setDisable(true);
        note("Chargement des projets…");
        FxAsync.run(() -> api.projects(login), found -> {
            if (revision != request) return;
            selectingProject = true;
            projects.getItems().setAll(found);
            projects.setValue(found.stream().filter(p -> previous != null && p.id().equals(previous.id()))
                    .findFirst().orElse(found.isEmpty() ? null : found.getFirst()));
            selectingProject = false;
            loadRooms(preferred);
        }, error -> {
            if (revision == request) {
                selectingProject = true;
                projects.getItems().clear();
                projects.setValue(null);
                selectingProject = false;
                actions();
                problem(error);
            }
        });
    }
    private void loadRooms(UUID preferred) {
        int request = ++revision;
        var login = session;
        var project = projects.getValue();
        String tab = scope.getValue();
        clearRooms();
        actions();
        if (login == null) return;
        if (PROJECTS.equals(tab) && project == null) { note("Aucun projet accessible."); return; }
        note("Chargement des conversations…");
        FxAsync.run(() -> PROJECTS.equals(tab) ? api.channels(login, project) : api.personal(login), found -> {
            if (revision != request) return;
            available.addAll(found.stream().filter(c -> PROJECTS.equals(tab)
                    || (GROUPS.equals(tab) ? c.type() == Type.GROUP : c.type() == Type.DIRECT)).toList());
            filter(preferred);
            note("");
        }, error -> { if (revision == request) problem(error); });
    }
    private void clearRooms() {
        available.clear();
        rooms.getItems().clear();
        selected(null);
    }
    private UUID selectedId() {
        var item = rooms.getSelectionModel().getSelectedItem();
        return item == null ? null : item.id();
    }
    private void filter(UUID preferred) {
        if (session == null) return;
        String query = search.getText().strip().toLowerCase(Locale.ROOT);
        var filtered = available.stream().filter(c -> (c.label(session.user().id()) + " " +
                Objects.toString(c.channelKey(), "")).toLowerCase(Locale.ROOT).contains(query)).toList();
        UUID before = selectedId();
        filtering = true;
        rooms.getItems().setAll(filtered);
        rooms.setPlaceholder(new Label(query.isEmpty() ? "Aucune conversation" : "Aucun résultat"));
        var match = filtered.stream().filter(c -> c.id().equals(preferred)).findFirst();
        if (match.isPresent()) rooms.getSelectionModel().select(match.get());
        else if (!filtered.isEmpty()) rooms.getSelectionModel().selectFirst();
        filtering = false;
        if (!Objects.equals(before, selectedId())) selected(rooms.getSelectionModel().getSelectedItem());
    }
    private void selected(Conversation c) {
        live.select(session, c == null ? null : c.id());
        memberButton.setDisable(c == null);
        if (c == null || session == null) {
            kind.setText("");
            roomTitle.setText("Messagerie");
            messages.clear();
            return;
        }
        kind.setText(c.type() == Type.PROJECT ? "Canal de projet · #" + c.channelKey() : c.category());
        roomTitle.setText(c.label(session.user().id()));
        messages.open(session, c);
    }
    private void actions() {
        boolean onProject = PROJECTS.equals(scope.getValue());
        var project = projects.getValue();
        show(projects, onProject);
        show(generalButton, onProject && project != null);
        generalButton.setDisable(false);
        show(newButton, !onProject || project != null && project.admin());
        newButton.setDisable(false);
        newButton.setText(onProject ? "Créer un canal" : GROUPS.equals(scope.getValue()) ? "Créer un groupe" : "Ouvrir un privé");
    }
    @FXML private void general() {
        var login = session;
        var project = projects.getValue();
        if (project != null) mutate(() -> api.general(login, project));
    }
    @FXML private void create() {
        var login = session;
        String tab = scope.getValue();
        boolean direct = DIRECT.equals(tab), channel = PROJECTS.equals(tab);
        var project = projects.getValue();
        var dialog = new Dialog<ButtonType>();
        ChatDialogs.style(dialog, getScene().getWindow());
        dialog.setTitle(newButton.getText());
        dialog.setHeaderText(channel ? project.name() : direct ? "Conversation privée" : "Nouveau groupe");
        var field = new TextField();
        var key = new TextField();
        var form = new VBox(8, new Label(direct ? "Identifiant du destinataire" : "Titre"), field);
        if (channel) form.getChildren().addAll(new Label("Clé du canal"), key);
        if (direct) {
            var help = new Label("Utilisez un identifiant connu. L’annuaire des comptes est indisponible.");
            help.setWrapText(true);
            form.getChildren().add(help);
        }
        key.setPromptText("ex. suivi-projet");
        form.setPrefWidth(320);
        form.setPadding(new Insets(8));
        dialog.getDialogPane().setContent(form);
        dialog.getDialogPane().getButtonTypes().addAll(ButtonType.CANCEL, ButtonType.OK);
        var ok = dialog.getDialogPane().lookupButton(ButtonType.OK);
        ok.disableProperty().bind(javafx.beans.binding.Bindings.createBooleanBinding(() -> {
            String value = field.getText().strip();
            return value.isEmpty() || value.codePointCount(0, value.length()) > 120
                    || direct && (!value.matches("[1-9][0-9]{0,18}") || value.equals(login.user().id()))
                    || channel && (!key.getText().matches("[a-z0-9][a-z0-9-]{0,63}") || key.getText().equals("general"));
        }, field.textProperty(), key.textProperty()));
        if (dialog.showAndWait().orElse(ButtonType.CANCEL) != ButtonType.OK) return;
        String value = field.getText().strip(), channelKey = key.getText();
        if (direct) mutate(() -> api.direct(login, value));
        else if (channel) mutate(() -> api.channel(login, project, channelKey, value));
        else mutate(() -> api.group(login, value));
    }
    private void mutate(FxAsync.ApiCall<Conversation> operation) {
        int request = ++revision;
        newButton.setDisable(true);
        generalButton.setDisable(true);
        note("Ouverture de la conversation…");
        FxAsync.run(operation, c -> {
            if (revision != request) return;
            search.clear();
            loadRooms(c.id());
        }, error -> { if (revision == request) { actions(); problem(error); } });
    }
    @FXML private void members() {
        var c = rooms.getSelectionModel().getSelectedItem();
        if (c == null || session == null) return;
        new ParticipantDialog(getScene().getWindow(), api, session, c, c.type() == Type.PROJECT ? projects.getValue() : null,
                this::problem, () -> loadRooms(c.id())).open();
    }
    private void problem(ApiException error) {
        if (error.getStatus() == 401) {
            logout();
            loginNotice.setText(error.getMessage());
        } else note(error.getMessage());
    }
    private void scheduleInbox(){
        if(session==null)return;
        if(fetchingInbox){inboxDirty=true;return;}
        if(inboxDelay.getStatus()!=javafx.animation.Animation.Status.RUNNING)inboxDelay.playFromStart();
    }
    private void fetchInbox(){
        if(session==null || fetchingInbox)return;
        var login=session; fetchingInbox=true;
        FxAsync.run(()->api.inbox(login),summary->{
            if(login!=session)return;
            unread=summary.unreadMessages();rooms.refresh();
            notifications.setText("Notifications · "+summary.unreadNotifications());
            if(panel!=null)panel.refresh();
            finishInbox();
        },e->{
            if(login!=session)return;
            unread=Map.of();rooms.refresh();notifications.setText("Notifications");
            finishInbox();problem(e);
        });
    }
    private void finishInbox(){
        fetchingInbox=false;
        if(inboxDirty){inboxDirty=false;scheduleInbox();}
    }
    @FXML private void notifications(){
        panel=new NotificationPanel(getScene().getWindow(),api,session,this::navigate,this::scheduleInbox,this::problem);
        panel.show();
    }
    private void navigate(Conversation c){
        var login=session;
        if(c.type()!=Type.PROJECT){openNotice(c,null);return;}
        FxAsync.run(()->api.projects(login),items->{
            if(session!=login)return;
            var match=items.stream().filter(p->p.id().equals(c.projectId())).findFirst();
            if(match.isEmpty()){note("Accès au projet retiré.");return;}
            selectingProject=true;projects.getItems().setAll(items);selectingProject=false;
            openNotice(c,match.get());
        },e->{if(session==login)problem(e);});
    }
    private void openNotice(Conversation c,Project project){
        navigating=true; selectingProject=true;
        scope.setValue(switch(c.type()){case PROJECT->PROJECTS;case GROUP->GROUPS;case DIRECT->DIRECT;});
        if(project!=null)projects.setValue(project);
        search.clear(); navigating=false;selectingProject=false;
        loadRooms(c.id());
    }
    private void note(String message) {
        notice.setText(message);
        show(notice, !message.isEmpty());
    }
}
