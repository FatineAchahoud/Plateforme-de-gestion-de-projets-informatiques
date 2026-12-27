package com.team.desktop.issue;

import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.LinkedHashMap;
import java.util.Map;

/* Les libellés français des valeurs envoyées par issue-service (OPEN -> "Ouvert"...) */
public final class IssueLabels {

    public static final Map<String, String> STATUSES = new LinkedHashMap<>();
    public static final Map<String, String> PRIORITIES = new LinkedHashMap<>();
    public static final Map<String, String> CATEGORIES = new LinkedHashMap<>();
    private static final Map<String, String> FIELDS = new LinkedHashMap<>();

    static {
        STATUSES.put("OPEN", "Ouvert");
        STATUSES.put("IN_PROGRESS", "En cours");
        STATUSES.put("RESOLVED", "Résolu");
        STATUSES.put("CLOSED", "Fermé");

        PRIORITIES.put("LOW", "Basse");
        PRIORITIES.put("MEDIUM", "Moyenne");
        PRIORITIES.put("HIGH", "Haute");
        PRIORITIES.put("CRITICAL", "Critique");

        CATEGORIES.put("BUG", "Bug");
        CATEGORIES.put("TECHNIQUE", "Technique");
        CATEGORIES.put("ORGANISATION", "Organisation");
        CATEGORIES.put("AUTRE", "Autre");

        FIELDS.put("creation", "Création");
        FIELDS.put("title", "Titre");
        FIELDS.put("description", "Description");
        FIELDS.put("category", "Catégorie");
        FIELDS.put("priority", "Priorité");
        FIELDS.put("status", "Statut");
        FIELDS.put("assignee", "Assignation");
    }

    private static final DateTimeFormatter DISPLAY = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");

    private IssueLabels() {
    }

    public static String status(String value) {
        return STATUSES.getOrDefault(value, value);
    }

    public static String priority(String value) {
        return PRIORITIES.getOrDefault(value, value);
    }

    public static String category(String value) {
        return CATEGORIES.getOrDefault(value, value);
    }

    public static String field(String value) {
        return FIELDS.getOrDefault(value, value);
    }

    /* "2026-12-11T19:56:01.123" -> "11/12/2026 19:56" (texte d'origine si le format est inattendu) */
    public static String date(String isoDateTime) {
        if (isoDateTime == null || isoDateTime.isBlank()) {
            return "—";
        }
        try {
            return LocalDateTime.parse(isoDateTime).format(DISPLAY);
        } catch (DateTimeParseException e) {
            return isoDateTime;
        }
    }
}
