package com.team.integration.entity;

import java.time.Instant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Entity
@Table(name = "task_issue_link")
@Getter
@Setter
@NoArgsConstructor
public class TaskIssueLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "task_id", nullable = false, unique = true)  /* Géré par task-service : une issue par tâche */
    private Long taskId;

    @Column(name = "project_id", nullable = false)  /* Géré par project-service */
    private Long projectId;

    @Column(name = "github_repo_id")  /* Le dépôt de l'issue : #3 n'est pas la même issue d'un dépôt à l'autre. Vide sur les anciens liens */
    private Long githubRepoId;

    @Column(name = "issue_number", nullable = false)  /* Le numéro #n de l'issue dans le dépôt lié */
    private Long issueNumber;

    @Column(name = "issue_title", length = 500)  /* Copie du titre au moment de la liaison */
    private String issueTitle;

    @Column(name = "html_url")
    private String htmlUrl;

    @Column(name = "linked_by_user_id", nullable = false)
    private Long linkedByUserId;

    @Column(name = "linked_at", nullable = false)
    private Instant linkedAt;
}