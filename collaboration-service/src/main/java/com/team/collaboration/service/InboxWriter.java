package com.team.collaboration.service;

import com.team.collaboration.client.TeamServices;
import com.team.collaboration.entity.Conversation;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Component;
import java.util.*;

@Component
public class InboxWriter {
    public record Change(UUID conversationId,List<String> recipients) {}
    private final JdbcClient db;
    private final ApplicationEventPublisher events;
    public InboxWriter(JdbcClient db, ApplicationEventPublisher events) { this.db=db; this.events=events; }

    void added(UUID room,String user,String actor) {
        if (user.equals(actor)) return;
        db.sql("insert into notifications(recipient_id,type,conversation_id) values (?,'PARTICIPANT_ADDED',?)")
                .params(user,room).update();
        changed(room,List.of(user));
    }
    void message(Conversation c, UUID message, String sender,List<TeamServices.Member> projectMembers) {
        var ids = projectMembers.stream().map(m -> m.userId().toString()).toList();
        String source = ConversationAccess.isGeneral(c) ? "select unnest(cast(:members as text[])) as user_id"
                : "select user_id from conversation_participants where conversation_id=:room and left_at is null"
                + (c.getProjectId()==null ? "" : " and user_id=any(cast(:members as text[]))");
        var query=db.sql("insert into notifications(recipient_id,type,conversation_id,message_id) "
                + "select user_id,'NEW_MESSAGE',:room,:msg from (" + source + ") eligible where user_id<>:sender returning recipient_id")
                .param("room",c.getId()).param("msg",message).param("sender",sender);
        if (c.getProjectId()!=null) query=query.param("members",ids.toArray(String[]::new));
        changed(c.getId(),query.query(String.class).list());
    }
    void changed(UUID room,List<String> users) {
        if (!users.isEmpty()) events.publishEvent(new Change(room,List.copyOf(users)));
    }
}
