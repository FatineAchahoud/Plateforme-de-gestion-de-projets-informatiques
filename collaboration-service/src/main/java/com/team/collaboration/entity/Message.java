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

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "messages", schema = "public")
public class Message {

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
            name = "sender_user_id",
            nullable = false,
            columnDefinition = "text",
            updatable = false
    )
    private String senderUserId;

    @Column(name = "content", nullable = false, columnDefinition = "text")
    private String content;

    @Column(name = "sent_at", nullable = false, updatable = false)
    private Instant sentAt;

    protected Message() {
        // Constructeur requis par JPA.
    }

    public Message(
            Conversation conversation,
            String senderUserId,
            String content
    ) {
        this.conversation = Objects.requireNonNull(conversation);
        this.senderUserId = Objects.requireNonNull(senderUserId);
        this.content = Objects.requireNonNull(content);
        this.sentAt = Instant.now().truncatedTo(java.time.temporal.ChronoUnit.MICROS);
    }

    public void orderAfter(Instant previous) {
        if (!sentAt.isAfter(previous)) sentAt = previous.plus(1, java.time.temporal.ChronoUnit.MICROS);
    }

    public UUID getId() { return id; }

    public Conversation getConversation() { return conversation; }

    public String getSenderUserId() { return senderUserId; }

    public String getContent() { return content; }

    public Instant getSentAt() { return sentAt; }
}