package com.team.collaboration.repository;

import com.team.collaboration.entity.ConversationParticipant;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;
import java.util.UUID;

public interface ConversationParticipantRepository
        extends JpaRepository<ConversationParticipant, UUID> {

    Slice<ConversationParticipant> findByConversation_IdAndLeftAtIsNullAndUserIdInOrderByJoinedAtAscIdAsc(
            UUID conversationId, java.util.Collection<String> userIds, Pageable pageable);

    Optional<ConversationParticipant> findByConversation_IdAndUserId(
            UUID conversationId,
            String userId
    );

    boolean existsByConversation_IdAndUserIdAndLeftAtIsNull(
            UUID conversationId,
            String userId
    );

    Slice<ConversationParticipant>
    findByConversation_IdAndLeftAtIsNullOrderByJoinedAtAscIdAsc(
            UUID conversationId,
            Pageable pageable
    );
}