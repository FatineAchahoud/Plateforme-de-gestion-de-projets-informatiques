package com.team.project.repository;

import com.team.project.entity.Project;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProjectRepository extends JpaRepository<Project, Long>, JpaSpecificationExecutor<Project> {

    @EntityGraph(attributePaths = {"techStacks"})
    Optional<Project> findWithTechStacksById(Long id);

    @Query("""
            SELECT DISTINCT p FROM Project p
            LEFT JOIN FETCH p.techStacks
            JOIN p.members m
            WHERE m.userId = :userId
            """)
    List<Project> findAllWithTechStacksByMemberUserId(@Param("userId") Long userId);
}
