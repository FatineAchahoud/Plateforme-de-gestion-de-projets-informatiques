package com.team.dashboard.dto;

/*
 * Une tâche lue dans task-service (partie de Nada), réduite aux champs utiles aux statistiques.
 * Mêmes noms que TaskResponse de task-service ; les autres champs du JSON sont ignorés
 * (le Jackson de Spring ignore les propriétés inconnues par défaut).
 * status et dueDate restent des String : un statut inconnu ou une date bizarre ne doivent jamais faire planter le calcul.
 */
public record TaskInfo(Long id, String title, String status, Long assigneeId, String dueDate, Long projectId) {
}
