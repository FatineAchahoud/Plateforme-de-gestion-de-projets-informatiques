package com.team.project.repository;

import com.team.project.entity.Invitation;
import com.team.project.entity.InvitationStatus;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;
import java.util.Optional;

public interface InvitationRepository extends JpaRepository<Invitation, Long> {

    @EntityGraph(attributePaths = {"project"})
    Optional<Invitation> findByInvitationToken(String invitationToken);

    @EntityGraph(attributePaths = {"project"})
    List<Invitation> findByProjectIdOrderByCreatedAtDesc(Long projectId);

    @EntityGraph(attributePaths = {"project"})
    List<Invitation> findByProjectIdAndStatusOrderByCreatedAtDesc(Long projectId, InvitationStatus status);

    @EntityGraph(attributePaths = {"project"})
    List<Invitation> findByInvitedEmailIgnoreCaseAndStatusOrderByCreatedAtDesc(String invitedEmail, InvitationStatus status);

    boolean existsByProjectIdAndInvitedEmailIgnoreCaseAndStatus(
            Long projectId,
            String invitedEmail,
            InvitationStatus status
    );

    Optional<Invitation> findByIdAndProjectId(Long id, Long projectId);
}
