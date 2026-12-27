package com.team.desktop.collaboration;

import com.team.desktop.github.*;
import javafx.scene.control.*;
import javafx.scene.layout.*;
import javafx.stage.Window;
import java.util.function.Consumer;
import static com.team.desktop.collaboration.ChatModels.*;

final class NotificationPanel {
    private final Dialog<Void> dialog=new Dialog<>();
    private final ListView<Notice> list=new ListView<>();
    private final Button prev=new Button("Précédent"), next=new Button("Suivant"), read=new Button("Marquer lue"),
            all=new Button("Tout marquer lu"), open=new Button("Ouvrir");
    private final Label status=new Label();
    private final ChatApi api;
    private final Login session;
    private final Consumer<ApiException> failure;
    private final Runnable updated;
    private int page,revision;
    NotificationPanel(Window owner,ChatApi api,Login session,Consumer<Conversation> navigate,
                      Runnable updated,Consumer<ApiException> failure) {
        this.api=api; this.session=session; this.updated=updated; this.failure=failure;
        ChatDialogs.style(dialog,owner);
        dialog.setTitle("Notifications");
        dialog.getDialogPane().getButtonTypes().add(ButtonType.CLOSE);
        list.setPlaceholder(new Label("Aucune notification"));
        list.setCellFactory(v->new ListCell<>() {
            @Override protected void updateItem(Notice n,boolean empty) {
                super.updateItem(n,empty);
                setText(empty || n==null ? null : (n.read()?"":"● ") +
                        ("NEW_MESSAGE".equals(n.type())?"Nouveau message":"Invitation à la conversation")
                        + " · " + (n.title()==null?"Conversation privée":n.title()));
            }
        });
        prev.setOnAction(e->{page--;refresh();}); next.setOnAction(e->{page++;refresh();});
        read.setOnAction(e->{var n=list.getSelectionModel().getSelectedItem(); if(n!=null) mark(n);});
        all.setOnAction(e->mark(null));
        open.setOnAction(e->{
            var n=list.getSelectionModel().getSelectedItem(); if(n==null)return;
            FxAsync.run(()->api.room(session,n.conversationId()),c->{if(dialog.isShowing()){dialog.close();navigate.accept(c);}},this::error);
        });
        dialog.getDialogPane().setContent(new VBox(8,list,new HBox(6,prev,next),new HBox(6,open,read,all),status));
    }
    void show() { dialog.show();refresh(); }
    void refresh() {
        if(!dialog.isShowing())return;
        int index=page,version=++revision;
        prev.setDisable(true);next.setDisable(true);
        FxAsync.run(()->api.notifications(session,index),found->{
            if(version!=revision || !dialog.isShowing())return;
            var selected=list.getSelectionModel().getSelectedItem();
            list.getItems().setAll(found.items());
            if(selected!=null) found.items().stream().filter(n->n.id().equals(selected.id())).findFirst().ifPresent(list.getSelectionModel()::select);
            prev.setDisable(page==0);next.setDisable(!found.hasNext());status.setText("Page "+(page+1));
        },e->{if(version==revision)error(e);});
    }
    private void mark(Notice n) {
        FxAsync.run(()->{api.readNotice(session,n==null?null:n.id()); return true;},done->{refresh();updated.run();},this::error);
    }
    void close() {dialog.close();}
    private void error(ApiException e) {
        if(!dialog.isShowing())return;
        list.getItems().clear(); status.setText(e.getMessage());prev.setDisable(page==0);
        if(e.getStatus()==401){dialog.close();failure.accept(e);}
    }
}
