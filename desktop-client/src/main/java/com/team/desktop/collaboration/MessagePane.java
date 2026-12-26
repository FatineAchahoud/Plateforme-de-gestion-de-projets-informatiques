package com.team.desktop.collaboration;

import com.team.desktop.github.ApiException;
import com.team.desktop.github.FxAsync;
import javafx.application.Platform;
import javafx.geometry.Pos;
import javafx.scene.control.*;
import javafx.scene.input.KeyCode;
import javafx.scene.layout.*;
import static com.team.desktop.collaboration.ChatModels.*;

import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.*;
import java.util.function.Consumer;

final class MessagePane extends VBox {
    private static final DateTimeFormatter TIME = DateTimeFormatter.ofPattern("dd/MM/yyyy · HH:mm")
            .withZone(ZoneId.systemDefault());
    private final ChatApi api;
    private final Consumer<ApiException> report;
    private final Label state = new Label();
    private final Button older = new Button("Messages précédents");
    private final VBox timeline = new VBox(9);
    private final ScrollPane scroll = new ScrollPane(timeline);
    private final TextArea draft = new TextArea();
    private final Button send = new Button("Envoyer");
    private static final Comparator<Message> ORDER = Comparator.comparing(Message::instant)
            .thenComparing(m -> m.id().toString());
    private final Set<UUID> messageIds = new HashSet<>();
    private final List<Message> messages = new ArrayList<>();
    private Login session;
    private Conversation room;
    private History cursor;
    private int generation;
    private boolean sending;
    private UUID acknowledged;
    private boolean marking;
    private boolean interrupted;
    private UUID lastBeforeDisconnect;

    MessagePane(ChatApi api, Consumer<ApiException> report) {
        super(8);
        this.api = api;
        this.report = report;
        older.getStyleClass().add("secondary");
        older.setOnAction(e -> load(true));
        scroll.setFitToWidth(true);
        scroll.setHbarPolicy(ScrollPane.ScrollBarPolicy.NEVER);
        scroll.getStyleClass().add("chat-history");
        VBox.setVgrow(scroll, Priority.ALWAYS);
        draft.setPromptText("Écrire un message…");
        draft.setAccessibleText("Message. Entrée pour envoyer, Maj + Entrée pour une nouvelle ligne.");
        draft.setWrapText(true);
        draft.setPrefRowCount(2);
        draft.getStyleClass().add("chat-composer");
        draft.setOnKeyPressed(e -> {
            if (e.getCode() == KeyCode.ENTER) {
                e.consume();
                if (e.isShiftDown()) draft.replaceSelection("\n");
                else submit();
            }
        });
        send.getStyleClass().add("primary");
        send.setMinWidth(Region.USE_PREF_SIZE);
        draft.setMinWidth(0);
        send.setOnAction(e -> submit());
        HBox.setHgrow(draft, Priority.ALWAYS);
        var compose = new HBox(8, draft, send);
        compose.setAlignment(Pos.CENTER);
        state.setWrapText(true);
        state.getStyleClass().add("muted");
        getChildren().addAll(older, state, scroll, compose);
        clear();
    }

    void clear() {
        generation++;
        session = null;
        room = null;
        cursor = null;
        interrupted = false;
        lastBeforeDisconnect = null;
        marking=false; acknowledged=null;
        messageIds.clear();
        messages.clear();
        timeline.getChildren().clear();
        draft.clear();
        sending = false;
        writing(false);
        show(older, false);
        status("Choisissez une conversation.");
    }

    void open(Login login, Conversation selected) {
        clear();
        session = login;
        room = selected;
        load(false);
    }

    private void load(boolean previous) {
        int current = generation;
        var selected = room;
        var login = session;
        var before = previous ? cursor : null;
        older.setDisable(true);
        status("Chargement des messages…");
        FxAsync.run(() -> api.history(login, selected.id(), before), page -> {
            if (current != generation) return;
            cursor = page;
            older.setDisable(false);
            show(older, page.hasNext());
            receive(page.items(), !previous, previous);
            writing(true);
            status(messages.isEmpty() ? "Aucun message. Commencez la conversation." : "");
        }, error -> {
            if (current != generation) return;
            if (error.getStatus() == 403 || error.getStatus() == 404) clear();
            older.setDisable(false);
            status(error.getMessage());
            report.accept(error);
        });
    }

    void markVisible() {
        if(marking || room==null || messages.isEmpty() || getScene()==null || getScene().getWindow()==null
                || !getScene().getWindow().isFocused() || !isVisible())return;
        var viewport=scroll.lookup(".viewport");
        if(viewport==null)return;
        var bounds=viewport.localToScene(viewport.getBoundsInLocal());
        for(int i=messages.size()-1;i>=0;i--){
            var row=timeline.getChildren().get(i);
            var visible=row.localToScene(row.getBoundsInLocal());
            if(visible.getMaxY()>bounds.getMaxY()+1 || visible.getMaxY()<=bounds.getMinY())continue;
            var target=messages.get(i).id();
            if(target.equals(acknowledged))return;
            int current=generation; var login=session; var id=room.id();
            marking=true;
            FxAsync.run(()->{api.markRead(login,id,target);return true;},done->{
                if(current==generation){acknowledged=target;marking=false;}
            },e->{if(current==generation){marking=false;if(e.getStatus()==403||e.getStatus()==404)clear();report.accept(e);}});
            return;
        }
    }

    void disconnected() {
        if (interrupted) return;
        interrupted = true;
        lastBeforeDisconnect = messages.isEmpty() ? null : messages.getLast().id();
    }

    void catchUp() {
        if (room == null) return;
        var login = session;
        var id = room.id();
        int current = generation;
        boolean recovering = interrupted;
        UUID anchor = recovering ? lastBeforeDisconnect : (messages.isEmpty() ? null : messages.getLast().id());
        FxAsync.run(() -> {
            var missing = new ArrayList<Message>();
            History page = null;
            do {
                page = api.history(login,id,page);
                missing.addAll(page.items());
            } while ((recovering || anchor != null) && page.hasNext() && page.items().stream().noneMatch(m -> m.id().equals(anchor)));
            return missing;
        }, items -> {
            if (current != generation) return;
            interrupted = false;
            receive(items,false,false);
            if (!messages.isEmpty()) status("");
        }, error -> {
            if (current != generation) return;
            if (error.getStatus() == 403 || error.getStatus() == 404) clear();
            report.accept(error);
        });
    }

    private void submit() {
        if (draft.isDisabled() || sending || room == null) return;
        String content = draft.getText();
        if (content.isBlank()) return;
        if (content.codePointCount(0, content.length()) > 4000) {
            status("Le message dépasse 4 000 caractères.");
            return;
        }
        int current = generation;
        var selected = room;
        var login = session;
        sending = true;
        send.setDisable(true);
        draft.setEditable(false);
        status("Envoi…");
        FxAsync.run(() -> api.send(login, selected.id(), content), message -> {
            if (current != generation) return;
            sending = false;
            writing(true);
            draft.clear();
            receive(List.of(message), true, false);
            status("");
            draft.requestFocus();
        }, error -> {
            if (current != generation) return;
            sending = false;
            writing(true);
            if (error.getStatus() == 403 || error.getStatus() == 404) clear();
            status(error.getMessage());
            report.accept(error);
        });
    }

    // Common entry for REST pages, successful sends and future real-time events.
    void receive(Collection<Message> incoming, boolean follow, boolean prepend) {
        if (!Platform.isFxApplicationThread()) throw new IllegalStateException("JavaFX Application Thread requis");
        if (room == null) return;
        double oldHeight = timeline.getHeight();
        double viewport = scroll.getViewportBounds().getHeight();
        double offset = scroll.getVvalue() * Math.max(0, oldHeight - viewport);
        boolean atEnd = oldHeight <= viewport || scroll.getVvalue() > .97;
        boolean changed = false;
        for (var message : incoming) {
            if (!room.id().equals(message.conversationId()) || !messageIds.add(message.id())) continue;
            int index = -Collections.binarySearch(messages, message, ORDER) - 1;
            messages.add(index, message);
            timeline.getChildren().add(index, bubble(message));
            changed = true;
        }
        if (!changed) return;
        if (!messages.isEmpty()) status("");
        int current = generation;
        Platform.runLater(() -> {
            if (current != generation) return;
            scroll.applyCss();
            scroll.layout();
            double range = timeline.getHeight() - scroll.getViewportBounds().getHeight();
            if (prepend && range > 0) scroll.setVvalue((offset + timeline.getHeight() - oldHeight) / range);
            else if (follow || atEnd) scroll.setVvalue(1);
        });
    }

    private HBox bubble(Message message) {
        boolean mine = session.user().id().equals(message.senderUserId());
        var author = new Label(mine ? "Vous" : "Utilisateur " + message.senderUserId());
        author.getStyleClass().add("chat-author");
        var text = new Label(message.content());
        text.setWrapText(true);
        text.setMinWidth(0);
        text.setMinHeight(Region.USE_PREF_SIZE);
        text.maxWidthProperty().bind(javafx.beans.binding.Bindings.max(1,
                timeline.widthProperty().multiply(.82).subtract(26)));
        text.getStyleClass().add("chat-text");
        var time = new Label(TIME.format(message.instant()));
        time.getStyleClass().add("chat-meta");
        var box = new VBox(3, author, text, time);
        box.getStyleClass().add("chat-bubble");
        if (mine) box.getStyleClass().add("mine");
        box.maxWidthProperty().bind(timeline.widthProperty().multiply(.82));
        var row = new HBox(box);
        row.setAlignment(mine ? Pos.CENTER_RIGHT : Pos.CENTER_LEFT);
        return row;
    }

    private void writing(boolean enabled) {
        draft.setDisable(!enabled);
        draft.setEditable(enabled);
        send.setDisable(!enabled || sending);
    }
    private void status(String text) {
        state.setText(text);
        show(state, !text.isEmpty());
    }
    static void show(javafx.scene.Node node, boolean visible) {
        node.setManaged(visible);
        node.setVisible(visible);
    }
}
