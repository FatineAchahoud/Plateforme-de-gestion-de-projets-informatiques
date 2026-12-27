package com.team.collaboration.service;

import com.team.collaboration.client.TeamServices;
import com.team.collaboration.dto.*;
import com.team.collaboration.entity.Conversation;
import com.team.collaboration.entity.ConversationParticipant;
import com.team.collaboration.repository.ConversationParticipantRepository;
import com.team.collaboration.repository.ConversationRepository;
import com.team.collaboration.security.ChatActor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

import java.util.UUID;

@Service
@Transactional
public class ConversationService {
    private final ConversationRepository conversations;
    private final ConversationParticipantRepository participants;
    private final TeamServices team;

    private final InboxWriter inbox;
    public ConversationService(InboxWriter inbox, ConversationRepository conversations, ConversationParticipantRepository participants,
                               TeamServices team) {
        this.conversations = conversations;
        this.participants = participants;
        this.team = team;
        this.inbox = inbox;
    }

    @Transactional(readOnly = true)
    public SliceResponse<ConversationResponse> personal(ChatActor actor, int page, int size) {
        var found = conversations.findPersonalByParticipantUserId(actor.userId(), ChatInputs.page(page, size));
        return new SliceResponse<>(found.map(ChatMapper::conversation).getContent(), found.hasNext());
    }

    @Transactional(readOnly = true)
    public SliceResponse<ConversationResponse> channels(ChatActor actor, String projectId, int page, int size) {
        var pageable = ChatInputs.page(page, size);
        var members = team.members(ChatInputs.externalId(projectId), actor);
        var found = conversations.visibleChannels(projectId, actor.userId(), ConversationAccess.isAdmin(members, actor), pageable);
        return new SliceResponse<>(found.map(ChatMapper::conversation).getContent(), found.hasNext());
    }

    public ConversationResponse general(ChatActor actor, String projectId) {
        team.members(ChatInputs.externalId(projectId), actor);
        conversations.insertGeneralIfMissing(UUID.randomUUID(), projectId, actor.userId());
        return available(conversations.findByProjectIdAndChannelKey(projectId, "general").orElseThrow());
    }

    public ConversationResponse createChannel(ChatActor actor, CreateProjectConversationRequest request) {
        var members = team.members(ChatInputs.externalId(request.projectId()), actor);
        if (!ConversationAccess.isAdmin(members, actor)) {
            throw ConversationAccess.forbidden();
        }
        if ("general".equals(request.channelKey())) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Utilisez la route dédiée au canal général.");
        }
        var c = conversations.saveAndFlush(Conversation.createProject(request.projectId(),
                request.channelKey(), request.title(), actor.userId()));
        participants.save(new ConversationParticipant(c, actor.userId()));
        return ChatMapper.conversation(c);
    }

    public ConversationResponse createGroup(ChatActor actor, String title) {
        var c = conversations.save(Conversation.createGroup(title, actor.userId()));
        participants.save(new ConversationParticipant(c, actor.userId()));
        return ChatMapper.conversation(c);
    }

    public ConversationResponse direct(ChatActor actor, String otherUserId) {
        String other = ChatInputs.externalId(otherUserId);
        if (other.equals(actor.userId())) {
            throw new ResponseStatusException(HttpStatus.BAD_REQUEST, "Deux utilisateurs distincts sont requis.");
        }
        int inserted = conversations.insertDirectIfMissing(UUID.randomUUID(), actor.userId(), other);
        var c = conversations.directPair(actor.userId(), other).orElseThrow();
        if (inserted == 1) {
            inbox.added(c.getId(),other,actor.userId());
            participants.save(new ConversationParticipant(c, actor.userId()));
            participants.save(new ConversationParticipant(c, other));
        }
        return available(c);
    }

    private ConversationResponse available(Conversation c) {
        if (c.isArchived()) {
            throw new ResponseStatusException(HttpStatus.CONFLICT, "Conversation archivée.");
        }
        return ChatMapper.conversation(c);
    }
}
