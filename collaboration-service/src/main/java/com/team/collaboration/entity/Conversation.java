package com.team.collaboration.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

import java.time.Instant;
import java.util.Objects;
import java.util.UUID;

@Entity
@Table(name = "conversations", schema = "public")
public class Conversation {

    @Id
    @GeneratedValue(strategy = GenerationType.UUID)
    @Column(name = "id", nullable = false, updatable = false)
    private UUID id;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 16, updatable = false)
    private ConversationType type;

    @Column(name = "title", length = 120)
    private String title;

    @Column(name = "project_id", columnDefinition = "text", updatable = false)
    private String projectId;

    @Column(name = "channel_key", length = 64, updatable = false)
    private String channelKey;

    @Column(
            name = "direct_user_a_id",
            columnDefinition = "text",
            updatable = false
    )
    private String directUserAId;

    @Column(
            name = "direct_user_b_id",
            columnDefinition = "text",
            updatable = false
    )
    private String directUserBId;

    @Column(
            name = "created_by_user_id",
            nullable = false,
            columnDefinition = "text",
            updatable = false
    )
    private String createdByUserId;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "archived_at")
    private Instant archivedAt;

    @Column(name = "group_manager_user_id", columnDefinition = "text")
    private String groupManagerUserId;

    public String getGroupManagerUserId() { return groupManagerUserId; }

    public void transferGroupManagement(String userId) {
        if (type != ConversationType.GROUP) {
            throw new IllegalStateException("Seul un GROUP possède un gestionnaire.");
        }
        groupManagerUserId = Objects.requireNonNull(userId);
    }

    protected Conversation() {
        // Constructeur requis par JPA.
    }

    private Conversation(
            ConversationType type,
            String title,
            String projectId,
            String channelKey,
            String directUserAId,
            String directUserBId,
            String createdByUserId
    ) {
        this.type = Objects.requireNonNull(type);
        this.title = title;
        this.projectId = projectId;
        this.channelKey = channelKey;
        this.directUserAId = directUserAId;
        this.directUserBId = directUserBId;
        this.createdByUserId = Objects.requireNonNull(createdByUserId);
        this.groupManagerUserId = type == ConversationType.GROUP ? createdByUserId : null;
        this.createdAt = Instant.now();
    }

    public static Conversation createProject(
            String projectId,
            String channelKey,
            String title,
            String createdByUserId
    ) {
        return new Conversation(
                ConversationType.PROJECT,
                Objects.requireNonNull(title),
                Objects.requireNonNull(projectId),
                Objects.requireNonNull(channelKey),
                null,
                null,
                createdByUserId
        );
    }

    public static Conversation createGroup(
            String title,
            String createdByUserId
    ) {
        return new Conversation(
                ConversationType.GROUP,
                Objects.requireNonNull(title),
                null,
                null,
                null,
                null,
                createdByUserId
        );
    }

    public static Conversation createDirect(
            String userAId,
            String userBId,
            String createdByUserId
    ) {
        Objects.requireNonNull(userAId);
        Objects.requireNonNull(userBId);
        Objects.requireNonNull(createdByUserId);

        if (userAId.equals(userBId)) {
            throw new IllegalArgumentException(
                    "Une conversation DIRECT exige deux utilisateurs distincts."
            );
        }

        if (!createdByUserId.equals(userAId)
                && !createdByUserId.equals(userBId)) {
            throw new IllegalArgumentException(
                    "Le créateur doit appartenir à la paire DIRECT."
            );
        }

        return new Conversation(
                ConversationType.DIRECT,
                null,
                null,
                null,
                userAId,
                userBId,
                createdByUserId
        );
    }

    public void archive() {
        if (archivedAt == null) {
            archivedAt = Instant.now();
        }
    }

    public boolean isArchived() {
        return archivedAt != null;
    }

    public UUID getId() { return id; }

    public ConversationType getType() { return type; }

    public String getTitle() { return title; }

    public String getProjectId() { return projectId; }

    public String getChannelKey() { return channelKey; }

    public String getDirectUserAId() { return directUserAId; }

    public String getDirectUserBId() { return directUserBId; }

    public String getCreatedByUserId() { return createdByUserId; }

    public Instant getCreatedAt() { return createdAt; }

    public Instant getArchivedAt() { return archivedAt; }
}