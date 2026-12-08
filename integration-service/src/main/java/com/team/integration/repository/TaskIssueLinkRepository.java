package com.team.integration.repository;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.team.integration.entity.TaskIssueLink;

public interface TaskIssueLinkRepository extends JpaRepository<TaskIssueLink, Long> {

    Optional<TaskIssueLink> findByTaskId(Long taskId);

    List<TaskIssueLink> findByProjectId(Long projectId);
}