package com.team.integration.repository;

import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;

import com.team.integration.entity.RepositoryLink;

public interface RepositoryLinkRepository extends JpaRepository<RepositoryLink, Long> {

    Optional<RepositoryLink> findByProjectId(Long projectId);
}