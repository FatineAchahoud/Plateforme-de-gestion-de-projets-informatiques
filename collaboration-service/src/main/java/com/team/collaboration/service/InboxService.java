package com.team.collaboration.service;

import com.team.collaboration.client.TeamServices;
import com.team.collaboration.dto.*;
import com.team.collaboration.security.ChatActor;
import org.springframework.http.HttpStatus;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import java.time.Instant;
import java.util.*;

@Service
@Transactional
public class InboxService {
    public record Summary(Map<UUID,Long> unreadMessages,long unreadNotifications) {}
    public record Notice(UUID id,String type,UUID conversationId,String title,UUID messageId,Instant createdAt,boolean read) {}
    private static final String VISIBLE = """
        select c.id,c.title,p.last_read_message_id from conversations c
        left join conversation_participants p on p.conversation_id=c.id and p.user_id=:actor and p.left_at is null
        where c.archived_at is null and (c.project_id is null or c.project_id=any(cast(:projects as text[])))
        and (p.id is not null or (c.type='PROJECT' and c.channel_key='general'))
        """;
    private final JdbcClient db;
    private final TeamServices team;
    private final ConversationAccess access;
    private final InboxWriter writer;
    public InboxService(JdbcClient db,TeamServices team,ConversationAccess access,InboxWriter writer) {
        this.db=db; this.team=team; this.access=access; this.writer=writer;
    }
    private JdbcClient.StatementSpec visible(String sql,ChatActor actor,String[] projects) {
        return db.sql("with visible as (" + VISIBLE + ") " + sql).param("actor",actor.userId()).param("projects",projects);
    }
    @Transactional(readOnly=true)
    public Summary summary(ChatActor actor) {
        var projects=team.projectIds(actor);
        var counts=new HashMap<UUID,Long>();
        visible("""
                select v.id,count(*) from visible v left join messages anchor on anchor.id=v.last_read_message_id
                join messages m on m.conversation_id=v.id and m.sender_user_id<>:actor
                and (anchor.id is null or (m.sent_at,m.id)>(anchor.sent_at,anchor.id)) group by v.id
                """,actor,projects).query((rs,n) -> Map.entry(rs.getObject(1,UUID.class),rs.getLong(2)))
                .list().forEach(e -> counts.put(e.getKey(),e.getValue()));
        long notifications=visible("select count(*) from notifications n join visible v on v.id=n.conversation_id "
                + "where n.recipient_id=:actor and n.read_at is null",actor,projects).query(Long.class).single();
        return new Summary(counts,notifications);
    }
    @Transactional(readOnly=true)
    public SliceResponse<Notice> list(ChatActor actor,int page,int size) {
        var pageable=ChatInputs.page(page,size);
        var items=visible("""
                select n.id,n.type,n.conversation_id,v.title,n.message_id,n.created_at,(n.read_at is not null) as seen
                from notifications n join visible v on v.id=n.conversation_id where n.recipient_id=:actor
                order by n.created_at desc,n.id desc limit :limit offset :offset
                """,actor,team.projectIds(actor)).param("limit",size+1).param("offset",pageable.getOffset())
                .query((rs,i)->new Notice(rs.getObject(1,UUID.class),rs.getString(2),rs.getObject(3,UUID.class),
                        rs.getString(4),rs.getObject(5,UUID.class),rs.getTimestamp(6).toInstant(),rs.getBoolean(7))).list();
        return new SliceResponse<>(items.subList(0,Math.min(size,items.size())),items.size()>size);
    }
    public void notificationRead(ChatActor actor,UUID id) {
        var stmt=visible("update notifications n set read_at=coalesce(read_at,current_timestamp) from visible v "
                + "where n.conversation_id=v.id and n.recipient_id=:actor "
                + (id==null ? "and n.read_at is null" : "and n.id=:id"),actor,team.projectIds(actor));
        int changed=(id==null ? stmt : stmt.param("id",id)).update();
        if (id!=null && changed==0) throw new ResponseStatusException(HttpStatus.NOT_FOUND,"Notification introuvable.");
        if (changed>0) writer.changed(null,List.of(actor.userId()));
    }
    public void read(ChatActor actor,UUID room,UUID message) {
        var c=access.load(room,true);
        access.requireReader(c,actor);
        if (!db.sql("select exists(select 1 from messages where conversation_id=? and id=?)")
                .params(room,message).query(Boolean.class).single())
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST,"Ce message ne correspond pas à la conversation.");
        if (ConversationAccess.isGeneral(c)) {
            db.sql("insert into conversation_participants(id,conversation_id,user_id,joined_at) values(gen_random_uuid(),?,?,now()) "
                    + "on conflict(conversation_id,user_id) do update set left_at=null").params(room,actor.userId()).update();
        }
        int changed=db.sql("""
                update conversation_participants p set last_read_message_id=m.id from messages m
                where p.conversation_id=m.conversation_id and p.user_id=? and m.id=? and p.left_at is null
                and (p.last_read_message_id is null or (m.sent_at,m.id) >
                    (select a.sent_at,a.id from messages a where a.id=p.last_read_message_id))
                """).params(actor.userId(),message).update();
        if (changed>0) writer.changed(room,List.of(actor.userId()));
    }
    @Transactional(readOnly=true)
    public ConversationResponse room(ChatActor actor,UUID id) {
        var c=access.load(id,false); access.requireReader(c,actor); return ChatMapper.conversation(c);
    }
}
