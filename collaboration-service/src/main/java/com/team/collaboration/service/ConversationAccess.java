package com.team.collaboration.service;

import com.team.collaboration.client.TeamServices;
import com.team.collaboration.entity.Conversation;
import com.team.collaboration.entity.ConversationType;
import com.team.collaboration.repository.ConversationParticipantRepository;
import com.team.collaboration.repository.ConversationRepository;
import com.team.collaboration.security.ChatActor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;
import org.springframework.web.server.ResponseStatusException;

import java.util.List;
import java.util.UUID;

@Component
class ConversationAccess {
    private final ConversationRepository conversations;
    private final ConversationParticipantRepository participants;
    private final TeamServices team;

    ConversationAccess(ConversationRepository conversations, ConversationParticipantRepository participants, TeamServices team) {
        this.conversations = conversations;
        this.participants = participants;
        this.team = team;
    }

    Conversation load(UUID id, boolean forUpdate) {
        var found = forUpdate ? conversations.findByIdForUpdate(id) : conversations.findById(id);
        return found.filter(c -> !c.isArchived()).orElseThrow(() ->
                new ResponseStatusException(HttpStatus.NOT_FOUND, "Conversation introuvable."));
    }

    List<TeamServices.Member> projectMembers(Conversation c, ChatActor actor) {
        return c.getType() == ConversationType.PROJECT ? team.members(c.getProjectId(), actor) : List.of();
    }

    static boolean isGeneral(Conversation c) {
        return c.getType() == ConversationType.PROJECT && "general".equals(c.getChannelKey());
    }

    static boolean isAdmin(List<TeamServices.Member> members, ChatActor actor) {
        return members.stream().anyMatch(m -> m.userId().toString().equals(actor.userId()) && "ADMIN".equals(m.projectRole()));
    }

    boolean active(Conversation c, String userId) {
        return participants.existsByConversation_IdAndUserIdAndLeftAtIsNull(c.getId(), userId);
    }

    List<TeamServices.Member> requireReader(Conversation c, ChatActor actor) {
        var members = projectMembers(c, actor);
        if (!isGeneral(c) && !active(c, actor.userId())) {
            throw forbidden();
        }
        return members;
    }

    List<TeamServices.Member> requireManager(Conversation c, ChatActor actor) {
        var members = projectMembers(c, actor);
        boolean allowed = switch (c.getType()) {
            case GROUP -> actor.userId().equals(c.getGroupManagerUserId()) && active(c, actor.userId());
            case PROJECT -> !isGeneral(c) && isAdmin(members, actor);
            case DIRECT -> false;
        };
        if (!allowed) {
            throw forbidden();
        }
        return members;
    }

    static ResponseStatusException forbidden() {
        return new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès à cette opération refusé.");
    }
}
