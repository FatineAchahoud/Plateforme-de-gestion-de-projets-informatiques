package com.team.desktop.project;

import java.util.List;
import java.util.Map;
import java.util.Set;

/*
 * DTO côté client JavaFX pour project-service (:8082) et la recherche d'utilisateurs auth-service (:8081).
 * Les dates restent des chaînes ISO-8601 pour rester compatibles avec l'ObjectMapper partagé d'IntegrationApi/GatewayApi.
 */
public final class ProjectModels {

    private ProjectModels() {
    }

    /* ---------- Projets ---------- */

    public record ProjectPage(
            List<ProjectItem> items,
            int pageNumber,
            int pageSize,
            long totalItems,
            int totalPages,
            boolean hasNext,
            boolean hasPrevious) {
    }

    public record ProjectItem(
            Long id,
            String name,
            String description,
            Long adminId,
            String status,
            String startDate,
            String deadline,
            boolean overdue,
            String currentUserRole,
            long memberCount,
            List<TechStackItem> techStacks,
            String createdAt,
            String updatedAt) {

        public boolean isAdmin() {
            return "ADMIN".equals(currentUserRole);
        }
    }

    public record CreateProjectPayload(
            String name,
            String description,
            String status,
            String startDate,
            String deadline,
            Set<Long> techStackIds) {
    }

    public record UpdateProjectPayload(
            String name,
            String description,
            String status,
            String startDate,
            String deadline) {
    }

    public record UpdateStatusPayload(String status) {
    }

    /* ---------- Membres & rôles par projet ---------- */

    public record MemberItem(
            Long id,
            Long projectId,
            Long userId,
            String userEmail,
            String projectRole,
            String joinedAt) {

        public boolean isAdmin() {
            return "ADMIN".equals(projectRole);
        }
    }

    public record AddMemberPayload(Long userId, String userEmail, String projectRole) {
    }

    public record UpdateRolePayload(String projectRole) {
    }

    /* ---------- Invitations ---------- */

    public record InvitationItem(
            Long id,
            Long projectId,
            String projectName,
            Long invitedBy,
            String invitedEmail,
            String invitationToken,
            String inviteUrl,
            String type,
            String proposedRole,
            String status,
            String expirationDate,
            String createdAt,
            String respondedAt) {

        public boolean isPending() {
            return "PENDING".equals(status);
        }

        public boolean isLink() {
            return "LINK".equals(type);
        }
    }

    public record EmailInvitePayload(String invitedEmail, String proposedRole, Integer expiresInDays) {
    }

    public record LinkInvitePayload(String proposedRole, Integer expiresInDays) {
    }

    public record AcceptInvitationResult(InvitationItem invitation, MemberItem membership) {
    }

    /* ---------- Stacks technologiques ---------- */

    public record TechStackItem(Long id, String name, String category) {
    }

    public record CreateTechStackPayload(String name, String category) {
    }

    public record ReplaceStacksPayload(Set<Long> techStackIds) {
    }

    /* ---------- Statistiques ---------- */

    public record ProjectStats(
            long totalProjects,
            long planningCount,
            long inProgressCount,
            long onHoldCount,
            long completedCount,
            long archivedCount,
            long overdueCount,
            long adminProjectsCount,
            long memberProjectsCount,
            Map<String, Long> techStackUsage) {
    }

    /* ---------- Profil utilisateur (auth-service /api/users) ---------- */

    public record UserProfile(Long id, String firstName, String lastName, String email, String role) {

        public String fullName() {
            String f = firstName == null ? "" : firstName.trim();
            String l = lastName == null ? "" : lastName.trim();
            String combined = (f + " " + l).trim();
            return combined.isEmpty() ? (email != null ? email : "Utilisateur #" + id) : combined;
        }
    }
}
