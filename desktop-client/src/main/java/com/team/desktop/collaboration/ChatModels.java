package com.team.desktop.collaboration;

import com.team.desktop.auth.Session;

import java.time.Instant;
import java.util.List;
import java.util.UUID;

final class ChatModels {
    private ChatModels() {}

    record User(String id, String email) {}
    record Login(String token, User user) {
        Login(Session session) {
            this(session.token(), new User(session.user().id().toString(), session.user().email()));
        }
        @Override public String toString() { return "Session Collaboration"; }
    }
    enum Type { PROJECT, GROUP, DIRECT }
    record Project(String id, String name, String currentUserRole) {
        boolean admin() { return "ADMIN".equals(currentUserRole); }
        @Override public String toString() { return name; }
    }
    record Member(String userId, String userEmail, boolean online) {
        @Override public String toString() {
            return userEmail == null || userEmail.isBlank() ? "Utilisateur " + userId : userEmail + " · " + userId;
        }
    }
    record Conversation(UUID id, Type type, String title, String projectId, String channelKey,
                        String groupManagerUserId, String directUserAId, String directUserBId) {
        String label(String actorId) {
            if (type != Type.DIRECT) return title;
            return "Utilisateur " + (actorId.equals(directUserAId) ? directUserBId : directUserAId);
        }
        String category() {
            return switch (type) { case PROJECT -> "Canal"; case GROUP -> "Groupe"; case DIRECT -> "Privé"; };
        }
    }
    record Message(UUID id, UUID conversationId, String senderUserId, String content, String sentAt) {
        Instant instant() { return Instant.parse(sentAt); }
    }
    record Inbox(java.util.Map<UUID,Long> unreadMessages,long unreadNotifications) {}
    record Notice(UUID id,String type,UUID conversationId,String title,UUID messageId,String createdAt,boolean read) {}
    record Notices(List<Notice> items,boolean hasNext) {}
    record History(List<Message> items, boolean hasNext, String nextBeforeSentAt, UUID nextBeforeId) {}
}
