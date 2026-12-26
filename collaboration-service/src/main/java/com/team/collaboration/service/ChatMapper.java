package com.team.collaboration.service;

import com.team.collaboration.dto.*;
import com.team.collaboration.entity.*;

final class ChatMapper {
    private ChatMapper() {}

    static ConversationResponse conversation(Conversation c) {
        return new ConversationResponse(c.getId(), c.getType(), c.getTitle(), c.getProjectId(), c.getChannelKey(),
                c.getCreatedByUserId(), c.getCreatedAt(), c.getArchivedAt(), c.getGroupManagerUserId(),
                c.getDirectUserAId(), c.getDirectUserBId());
    }

    static ParticipantResponse participant(ConversationParticipant p) {
        return new ParticipantResponse(p.getId(), p.getConversation().getId(), p.getUserId(), p.getJoinedAt(), p.getLeftAt());
    }

    static MessageResponse message(Message m) {
        return new MessageResponse(m.getId(), m.getConversation().getId(), m.getSenderUserId(), m.getContent(), m.getSentAt());
    }
}
