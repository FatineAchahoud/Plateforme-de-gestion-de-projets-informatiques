package com.team.collaboration.repository;

import com.team.collaboration.entity.Conversation;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Slice;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.repository.query.Param;

import java.util.Optional;
import java.util.UUID;

public interface ConversationRepository
        extends JpaRepository<Conversation, UUID> {

    Optional<Conversation> findByProjectIdAndChannelKey(
            String projectId,
            String channelKey
    );

    @Query("""
            select c
            from Conversation c
            where c.archivedAt is null and c.projectId is null
              and exists (
                  select p.id
                  from ConversationParticipant p
                  where p.conversation = c
                    and p.userId = :userId
                    and p.leftAt is null
              )
            order by c.createdAt desc, c.id desc
            """)
    Slice<Conversation> findPersonalByParticipantUserId(
            @Param("userId") String userId,
            Pageable pageable
    );

    @Query("""
            select c from Conversation c where c.projectId = :projectId and c.archivedAt is null
            and (c.channelKey = 'general' or :admin = true or exists (
                select p.id from ConversationParticipant p where p.conversation = c
                and p.userId = :userId and p.leftAt is null))
            order by c.channelKey
            """)
    Slice<Conversation> visibleChannels(String projectId, String userId, boolean admin, Pageable pageable);

    @Modifying
    @Query(value = """
            insert into public.conversations(id,type,title,project_id,channel_key,created_by_user_id,created_at)
            values (:id,'PROJECT','Général',:projectId,'general',:actor,current_timestamp)
            on conflict (project_id,channel_key) where type = 'PROJECT' do nothing
            """, nativeQuery = true)
    int insertGeneralIfMissing(UUID id, String projectId, String actor);

    @Modifying
    @Query(value = """
            insert into public.conversations(id,type,direct_user_a_id,direct_user_b_id,created_by_user_id,created_at)
            values (:id,'DIRECT',:actor,:other,:actor,current_timestamp)
            on conflict do nothing
            """, nativeQuery = true)
    int insertDirectIfMissing(UUID id, String actor, String other);

    @Query("""
            select c from Conversation c where c.type = com.team.collaboration.entity.ConversationType.DIRECT
            and ((c.directUserAId = :actor and c.directUserBId = :other)
              or (c.directUserAId = :other and c.directUserBId = :actor))
            """)
    Optional<Conversation> directPair(String actor, String other);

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