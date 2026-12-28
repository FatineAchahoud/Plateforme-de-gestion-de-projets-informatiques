package com.team.diagram.repository;

import java.util.List;

import org.springframework.data.jpa.repository.JpaRepository;

import com.team.diagram.entity.Diagram;

public interface DiagramRepository extends JpaRepository<Diagram, Long> {

    List<Diagram> findByProjectIdOrderByUpdatedAtDesc(Long projectId);

    List<Diagram> findByAuthorIdOrderByUpdatedAtDesc(Long authorId);
}
