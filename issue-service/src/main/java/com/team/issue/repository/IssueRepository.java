package com.team.issue.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.team.issue.entity.Issue;

public interface IssueRepository extends JpaRepository<Issue, Long> {

    /* Tous les problèmes d'un projet, les plus récents d'abord (les filtres sont appliqués dans IssueService) */
    List<Issue> findByProjectIdOrderByCreatedAtDesc(Long projectId);
}
