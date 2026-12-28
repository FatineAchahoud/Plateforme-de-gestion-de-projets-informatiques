package com.team.desktop.diagrameditor.api;

import java.time.Instant;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.List;

import com.team.desktop.diagrameditor.model.DiagramKind;

public final class DiagramModels {

    private static final DateTimeFormatter DATE_FORMAT =
            DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm").withZone(ZoneId.systemDefault());

    private DiagramModels() {
    }

    public record ProjectPage(List<Project> items, boolean hasNext) {
    }

    public record Project(Long id, String name, String status, String currentUserRole) {

        public boolean isAdmin() {
            return "ADMIN".equals(currentUserRole);
        }
    }

    public record DiagramSummary(
            Long id,
            Long projectId,
            String name,
            String kind,
            String status,
            Long authorId,
            Long lastEditorId,
            String updatedAt,
            Long version) {

        public DiagramKind diagramKind() {
            return parseKind(kind);
        }
    }

    public record DiagramDetails(
            Long id,
            Long projectId,
            String name,
            String kind,
            String status,
            String content,
            Long authorId,
            Long lastEditorId,
            Long reviewerId,
            String rejectionReason,
            String createdAt,
            String updatedAt,
            String submittedAt,
            String reviewedAt,
            Long version,
            String currentUserRole,
            boolean canEdit,
            boolean canSubmit,
            boolean canReview,
            boolean canReopen,
            boolean canDelete) {

        public DiagramKind diagramKind() {
            return parseKind(kind);
        }
    }

    public record CreateRequest(String name, String kind, String content) {
    }

    public record UpdateRequest(String name, String content, Long version) {
    }

    public static DiagramKind parseKind(String kind) {
        try {
            return kind == null ? DiagramKind.CLASS : DiagramKind.valueOf(kind);
        } catch (IllegalArgumentException e) {
            return DiagramKind.CLASS;
        }
    }

    public static String statusLabel(String status) {
        if (status == null) {
            return "";
        }
        return switch (status) {
            case "DRAFT" -> "Brouillon";
            case "PENDING" -> "En attente de validation";
            case "APPROVED" -> "Approuvé";
            case "REJECTED" -> "Refusé";
            default -> status;
        };
    }

    public static String statusStyle(String status) {
        if (status == null) {
            return "draft";
        }
        return switch (status) {
            case "PENDING" -> "pending";
            case "APPROVED" -> "approved";
            case "REJECTED" -> "rejected";
            default -> "draft";
        };
    }

    public static String formatDate(String isoInstant) {
        if (isoInstant == null || isoInstant.isBlank()) {
            return "";
        }
        try {
            return DATE_FORMAT.format(Instant.parse(isoInstant));
        } catch (RuntimeException e) {
            return isoInstant;
        }
    }
}
