package com.team.issue.entity;

import java.time.LocalDateTime;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Index;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

/*
 * Un problème déclaré dans un projet.
 * projectId, reporterId et assigneeId sont de simples identifiants : les projets et les utilisateurs
 * appartiennent à d'autres services (une base par service, aucune jointure entre services).
 */
@Entity
@Table(name = "issues", indexes = @Index(name = "idx_issues_project", columnList = "project_id"))
@Getter
@Setter
@NoArgsConstructor
public class Issue {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false)
    private Long projectId;

    /* Qui a déclaré le problème */
    @Column(name = "reporter_id", nullable = false)
    private Long reporterId;

    /* Qui doit le traiter (facultatif) */
    @Column(name = "assignee_id")
    private Long assigneeId;

    @Column(nullable = false, length = 150)
    private String title;

    @Column(columnDefinition = "TEXT")
    private String description;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IssueCategory category;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IssuePriority priority;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private IssueStatus status;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    @Column(name = "updated_at", nullable = false)
    private LocalDateTime updatedAt;

    /* Rempli quand le problème passe à RESOLVED ou CLOSED, vidé s'il est rouvert */
    @Column(name = "resolved_at")
    private LocalDateTime resolvedAt;
}
