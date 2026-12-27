package com.team.issue.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.team.issue.entity.IssueHistory;

public interface IssueHistoryRepository extends JpaRepository<IssueHistory, Long> {

    List<IssueHistory> findByIssueIdOrderByChangedAtAscIdAsc(Long issueId);

    void deleteByIssueId(Long issueId);
}
