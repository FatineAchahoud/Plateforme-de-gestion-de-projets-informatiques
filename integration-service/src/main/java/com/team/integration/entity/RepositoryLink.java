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
@Table(name = "repository_link")
@Getter
@Setter
@NoArgsConstructor
public class RepositoryLink {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "project_id", nullable = false, unique = true)  /* Géré par project-service */
    private Long projectId;

    @Column(name = "github_repo_id", nullable = false)  /* Id réel du dépôt chez GitHub */
    private Long githubRepoId;

    @Column(name = "full_name", nullable = false)  /* ex. aliiimc/study */
    private String fullName;

    @Column(name = "linked_by_user_id", nullable = false)  /* Qui a fait la liaison */
    private Long linkedByUserId;

    @Column(name = "linked_at", nullable = false)
    private Instant linkedAt;
}