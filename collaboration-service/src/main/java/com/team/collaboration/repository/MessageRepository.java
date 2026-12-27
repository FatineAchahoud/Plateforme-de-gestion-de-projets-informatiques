package com.team.collaboration.repository;

import com.team.collaboration.entity.Message;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.Instant;
import java.util.UUID;

public interface MessageRepository
        extends JpaRepository<Message, UUID> {

    java.util.Optional<Message> findFirstByConversation_IdOrderBySentAtDescIdDesc(UUID conversationId);

    Slice<Message> findByConversation_IdOrderBySentAtDescIdDesc(
            UUID conversationId,
            Pageable pageable
    );

    @Query("""
            select m
            from Message m
            where m.conversation.id = :conversationId
              and (
                  m.sentAt < :beforeSentAt
                  or (
                      m.sentAt = :beforeSentAt
                      and m.id < :beforeId
                  )
              )
            order by m.sentAt desc, m.id desc
            """)
    Slice<Message> findBeforeCursor(
            @Param("conversationId") UUID conversationId,
            @Param("beforeSentAt") Instant beforeSentAt,
            @Param("beforeId") UUID beforeId,
            Pageable pageable
    );
}