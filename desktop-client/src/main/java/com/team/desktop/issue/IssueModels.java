package com.team.desktop.issue;

import java.util.Map;

/*
 * Les JSON échangés avec issue-service (port 8085), côté client.
 * Les dates restent des String : le Jackson du client n'a pas le module java.time (voir IntegrationApi).
 */
public final class IssueModels {

    private IssueModels() {
    }

    /* Un problème. Les can... sont calculés par le serveur pour l'utilisateur courant. */
    public record Issue(
            Long id,
            Long projectId,
            Long reporterId,
            Long assigneeId,
            String title,
            String description,
            String category,
            String priority,
            String status,
            String createdAt,
            String updatedAt,
            String resolvedAt,
            boolean canEdit,
            boolean canChangePriority,
            boolean canAssign,
            boolean canChangeStatus,
            boolean canDelete) {
    }

    /* Une ligne de GET /api/issues/{id}/history */
    public record HistoryEntry(Long id, Long issueId, String field, String oldValue, String newValue,
                               Long changedBy, String changedAt) {
    }

    /* GET /api/issues/stats?projectId= */
    public record Stats(Long projectId, long total, long open, long unassigned,
                        Map<String, Long> byStatus, Map<String, Long> byPriority, Map<String, Long> byCategory) {
    }

    /* Corps de POST /api/issues */
    public record CreateRequest(Long projectId, String title, String description, String category, String priority) {
    }

    /* Corps de PUT /api/issues/{id} */
    public record UpdateRequest(String title, String description, String category, String priority) {
    }

    /* Corps de PUT /api/issues/{id}/assignee (null = désassigner) */
    public record AssignRequest(Long assigneeId) {
    }

    /* Corps de PUT /api/issues/{id}/status */
    public record StatusRequest(String status) {
    }

    /* project-service GET /api/projects/{id}/members (userEmail peut être null) */
    public record Member(Long userId, String userEmail, String projectRole) {

        public String display() {
            String name = userEmail == null || userEmail.isBlank() ? "Utilisateur #" + userId : userEmail;
            return "ADMIN".equals(projectRole) ? name + " (admin)" : name;
        }
    }
}
