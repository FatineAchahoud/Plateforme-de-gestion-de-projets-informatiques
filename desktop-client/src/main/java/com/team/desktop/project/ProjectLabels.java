package com.team.desktop.project;

import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;

/* Libellés français et classes CSS pour les énumérations de project-service. */
public final class ProjectLabels {

    public static final List<String> PROJECT_STATUSES = List.of(
            "PLANNING", "IN_PROGRESS", "ON_HOLD", "COMPLETED", "ARCHIVED"
    );

    public static final List<String> PROJECT_ROLES = List.of("ADMIN", "USER");

    public static final List<String> TECH_CATEGORIES = List.of(
            "LANGUAGE", "FRAMEWORK", "DATABASE", "DEVOPS", "CLOUD", "TOOL", "OTHER"
    );

    public static final List<String> INVITATION_STATUSES = List.of(
            "PENDING", "ACCEPTED", "REJECTED", "EXPIRED", "CANCELLED"
    );

    private static final DateTimeFormatter DISPLAY_DATE = DateTimeFormatter.ofPattern("dd/MM/yyyy");

    private ProjectLabels() {
    }

    public static String statusLabel(String status) {
        if (status == null) {
            return "Tous les statuts";
        }
        return switch (status) {
            case "PLANNING" -> "Planification";
            case "IN_PROGRESS" -> "En cours";
            case "ON_HOLD" -> "En pause";
            case "COMPLETED" -> "Terminé";
            case "ARCHIVED" -> "Archivé";
            default -> status;
        };
    }

    public static String statusBadgeClass(String status) {
        if (status == null) {
            return "proj-status-planning";
        }
        return switch (status) {
            case "IN_PROGRESS" -> "proj-status-progress";
            case "ON_HOLD" -> "proj-status-hold";
            case "COMPLETED" -> "proj-status-done";
            case "ARCHIVED" -> "proj-status-archived";
            default -> "proj-status-planning";
        };
    }

    public static String roleLabel(String role) {
        if (role == null) {
            return "Tous les rôles";
        }
        return switch (role) {
            case "ADMIN" -> "Administrateur";
            case "USER" -> "Membre";
            default -> role;
        };
    }

    public static String invitationStatusLabel(String status) {
        if (status == null) {
            return "Tous";
        }
        return switch (status) {
            case "PENDING" -> "En attente";
            case "ACCEPTED" -> "Acceptée";
            case "REJECTED" -> "Refusée";
            case "EXPIRED" -> "Expirée";
            case "CANCELLED" -> "Annulée";
            default -> status;
        };
    }

    public static String invitationStatusClass(String status) {
        if (status == null) {
            return "off";
        }
        return switch (status) {
            case "PENDING" -> "proj-inv-pending";
            case "ACCEPTED" -> "ok";
            case "REJECTED", "CANCELLED" -> "proj-inv-rejected";
            case "EXPIRED" -> "off";
            default -> "off";
        };
    }

    public static String invitationTypeLabel(String type) {
        return "LINK".equals(type) ? "Lien partageable" : "Email";
    }

    public static String categoryLabel(String category) {
        if (category == null) {
            return "Toutes catégories";
        }
        return switch (category) {
            case "LANGUAGE" -> "Langage";
            case "FRAMEWORK" -> "Framework";
            case "DATABASE" -> "Base de données";
            case "DEVOPS" -> "DevOps";
            case "CLOUD" -> "Cloud";
            case "TOOL" -> "Outil";
            case "OTHER" -> "Autre";
            default -> category;
        };
    }

    public static String formatDate(String isoDateOrDateTime) {
        if (isoDateOrDateTime == null || isoDateOrDateTime.isBlank()) {
            return "—";
        }
        String datePart = isoDateOrDateTime.length() >= 10 ? isoDateOrDateTime.substring(0, 10) : isoDateOrDateTime;
        try {
            return LocalDate.parse(datePart).format(DISPLAY_DATE);
        } catch (DateTimeParseException ignored) {
            return datePart;
        }
    }

    public static LocalDate parseIsoDate(String isoDate) {
        if (isoDate == null || isoDate.isBlank()) {
            return null;
        }
        try {
            return LocalDate.parse(isoDate.length() >= 10 ? isoDate.substring(0, 10) : isoDate);
        } catch (DateTimeParseException ignored) {
            return null;
        }
    }
}
