package com.team.collaboration.service;

import com.team.collaboration.client.TeamServices;
import com.team.collaboration.dto.*;
import com.team.collaboration.entity.*;
import com.team.collaboration.repository.ConversationParticipantRepository;
import com.team.collaboration.security.ChatActor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
@Transactional
public class ParticipantService {
    private final ConversationAccess access;
    private final ConversationParticipantRepository participants;

    private final InboxWriter inbox;
    private final com.team.collaboration.realtime.LiveHub presence;
    public ParticipantService(com.team.collaboration.realtime.LiveHub presence, InboxWriter inbox, ConversationAccess access, ConversationParticipantRepository participants) {
        this.presence = presence;
        this.inbox = inbox;
        this.access = access;
        this.participants = participants;
    }

    @Transactional(readOnly = true)
    public SliceResponse<ConversationMemberResponse> list(ChatActor actor, UUID id, int page, int size) {
        var pageable = ChatInputs.page(page, size);
        var c = access.load(id, false);
        var members = access.projectMembers(c, actor);
        if (!ConversationAccess.isGeneral(c) && !ConversationAccess.isAdmin(members, actor) && !access.active(c, actor.userId())) {
            throw ConversationAccess.forbidden();
        }
        if (ConversationAccess.isGeneral(c)) {
            var ids = members.stream().map(TeamServices.Member::userId).sorted()
                    .skip(pageable.getOffset()).limit(size + 1L)
                    .map(user -> new ConversationMemberResponse(user.toString(),presence.online(user.toString()))).toList();
            return new SliceResponse<>(ids.subList(0, Math.min(size, ids.size())), ids.size() > size);
        }
        var found = c.getType() == ConversationType.PROJECT
                ? participants.findByConversation_IdAndLeftAtIsNullAndUserIdInOrderByJoinedAtAscIdAsc(id,
                    members.stream().map(m -> m.userId().toString()).toList(), pageable)
                : participants.findByConversation_IdAndLeftAtIsNullOrderByJoinedAtAscIdAsc(id, pageable);
        return new SliceResponse<>(found.map(p -> new ConversationMemberResponse(p.getUserId(),presence.online(p.getUserId()))).getContent(), found.hasNext());
    }

    public ParticipantResponse add(ChatActor actor, UUID id, String targetId) {
        var c = access.load(id, true);
        var members = access.requireManager(c, actor);
        String user = ChatInputs.externalId(targetId);
        if (c.getType() == ConversationType.PROJECT && members.stream().noneMatch(m -> m.userId().toString().equals(user))) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Cet utilisateur doit être membre du projet.");
        }
        if (!access.active(c,user)) inbox.added(id,user,actor.userId());
        return ChatMapper.participant(activate(c, user));
    }

    ConversationParticipant activate(Conversation c, String user) {
        var p = participants.findByConversation_IdAndUserId(c.getId(), user)
                .orElseGet(() -> new ConversationParticipant(c, user));
        p.rejoin();
        return participants.save(p);
    }

    public void remove(ChatActor actor, UUID id, String targetId) {
        var c = access.load(id, true);
        access.requireManager(c, actor);
        String user = ChatInputs.externalId(targetId);
        if (user.equals(c.getGroupManagerUserId())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Transférez la gestion avant le retrait.");
        }
        participants.findByConversation_IdAndUserId(id, user).filter(ConversationParticipant::isActive).ifPresent(p -> {
            p.leave();
            inbox.changed(null,java.util.List.of(user));
        });
    }

    public ConversationResponse transfer(ChatActor actor, UUID id, String targetId) {
        var c = access.load(id, true);
        access.requireManager(c, actor);
        String user = ChatInputs.externalId(targetId);
        if (c.getType() != ConversationType.GROUP || !access.active(c, user)) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Un participant actif du groupe est requis.");
        }
        c.transferGroupManagement(user);
        return ChatMapper.conversation(c);
    }
}
