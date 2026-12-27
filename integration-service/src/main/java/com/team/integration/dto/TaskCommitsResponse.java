package com.team.integration.dto;

import java.util.List;

/* Les commits qui citent l'issue d'une tâche (#n dans leur message) */
public record TaskCommitsResponse(Long taskId, Long issueNumber, List<CommitResponse> commits) {
}
