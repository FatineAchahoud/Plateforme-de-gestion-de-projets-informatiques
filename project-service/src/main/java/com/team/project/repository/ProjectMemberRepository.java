package com.team.project.repository;

import com.team.project.entity.ProjectMember;
import com.team.project.entity.ProjectRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.List;
import java.util.Optional;

public interface ProjectMemberRepository extends JpaRepository<ProjectMember, Long> {

    List<ProjectMember> findByProjectIdOrderByJoinedAtAsc(Long projectId);

    Optional<ProjectMember> findByProjectIdAndUserId(Long projectId, Long userId);

    boolean existsByProjectIdAndUserId(Long projectId, Long userId);

    boolean existsByProjectIdAndUserEmailIgnoreCase(Long projectId, String userEmail);

    long countByProjectId(Long projectId);

    long countByProjectIdAndProjectRole(Long projectId, ProjectRole projectRole);

    List<ProjectMember> findByUserId(Long userId);

    @Query("SELECT pm.userId FROM ProjectMember pm WHERE pm.project.id = :projectId ORDER BY pm.joinedAt ASC")
    List<Long> findUserIdsByProjectId(@Param("projectId") Long projectId);

    @Query("SELECT pm.project.id FROM ProjectMember pm WHERE pm.userId = :userId ORDER BY pm.joinedAt DESC")
    List<Long> findProjectIdsByUserId(@Param("userId") Long userId);
}
