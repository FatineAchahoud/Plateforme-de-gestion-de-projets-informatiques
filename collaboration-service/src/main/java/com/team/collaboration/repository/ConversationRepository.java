package com.team.collaboration.repository;

import com.team.collaboration.entity.Conversation;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ConversationRepository
        extends JpaRepository<Conversation, UUID> {

    Optional<Conversation> findByProjectIdAndChannelKey(
            String projectId,
            String channelKey
    );

    Slice<Conversation>
    findByProjectIdAndArchivedAtIsNullOrderByChannelKeyAsc(
            String projectId,
            Pageable pageable
    );

    @Query("""
            select c
            from Conversation c
            where c.archivedAt is null
              and exists (
                  select p.id
                  from ConversationParticipant p
                  where p.conversation = c
                    and p.userId = :userId
                    and p.leftAt is null
              )
            order by c.createdAt desc, c.id desc
            """)
    Slice<Conversation> findActiveByParticipantUserId(
            @Param("userId") String userId,
            Pageable pageable
    );

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("""
            select c
            from Conversation c
            where c.id = :conversationId
            """)
    Optional<Conversation> findByIdForUpdate(
            @Param("conversationId") UUID conversationId
    );
}