package com.team.collaboration.entity;

import jakarta.persistence.*;
import java.time.Instant;
import java.util.UUID;

@Entity
@Table(name="notifications",schema="public")
public class Notification {
    @Id private UUID id;
    @Column(name="recipient_id",nullable=false,columnDefinition="text") private String recipientId;
    @Column(nullable=false,length=24) private String type;
    @Column(name="conversation_id",nullable=false) private UUID conversationId;
    @Column(name="message_id") private UUID messageId;
    @Column(name="created_at",nullable=false) private Instant createdAt;
    @Column(name="read_at") private Instant readAt;
    protected Notification() {}
}
