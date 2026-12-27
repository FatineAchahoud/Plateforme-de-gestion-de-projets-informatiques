package com.team.collaboration.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import jakarta.persistence.UniqueConstraint;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(
        name = "conversation_participants",
        schema = "public",
        uniqueConstraints = @UniqueConstraint(
                name = "uq_participant_user",
                columnNames = {"conversation_id", "user_id"}
        )
)
public class ConversationParticipant {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(
            name = "conversation_id",
            nullable = false,
            updatable = false
    )
    private Conversation conversation;

    @Column(
            name = "user_id",
            nullable = false,
            columnDefinition = "text",
            updatable = false
    )
    private String userId;

    @Column(name = "joined_at", nullable = false)
    private Instant joinedAt;

    @Column(name = "left_at")
    private Instant leftAt;

    @Column(name="last_read_message_id")
    private UUID lastReadMessageId;

    protected ConversationParticipant() {
        // Constructeur requis par JPA.
    }

    public ConversationParticipant(
            Conversation conversation,
            String userId
    ) {
        this.conversation = Objects.requireNonNull(conversation);
        this.userId = Objects.requireNonNull(userId);
        this.joinedAt = Instant.now();
    }

    public boolean isActive() {
        return leftAt == null;
    }

    public void leave() {
        if (leftAt == null) {
            leftAt = Instant.now();
        }
    }

    public void rejoin() {
        if (leftAt != null) {
            joinedAt = Instant.now();
            leftAt = null;
        }
    }

    public UUID getId() { return id; }

    public Conversation getConversation() { return conversation; }

    public String getUserId() { return userId; }

    public Instant getJoinedAt() { return joinedAt; }

    public Instant getLeftAt() { return leftAt; }
}