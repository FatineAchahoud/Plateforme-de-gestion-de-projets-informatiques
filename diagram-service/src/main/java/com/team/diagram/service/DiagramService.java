package com.team.diagram.service;

import java.time.Instant;
import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.team.diagram.client.ProjectServiceClient;
import com.team.diagram.dto.CreateDiagramRequest;
import com.team.diagram.dto.DiagramResponse;
import com.team.diagram.dto.DiagramSummaryResponse;
import com.team.diagram.dto.ProjectAccess;
import com.team.diagram.dto.RejectDiagramRequest;
import com.team.diagram.dto.UpdateDiagramRequest;
import com.team.diagram.entity.Diagram;
import com.team.diagram.entity.DiagramStatus;
import com.team.diagram.exception.DiagramException;
import com.team.diagram.repository.DiagramRepository;
import com.team.diagram.security.CurrentUser;

@Service
public class DiagramService {

    private static final int MAX_CONTENT_LENGTH = 2_000_000;

    private final DiagramRepository repository;
    private final ProjectServiceClient projectClient;
    private final ObjectMapper objectMapper;

    public DiagramService(DiagramRepository repository, ProjectServiceClient projectClient, ObjectMapper objectMapper) {
        this.repository = repository;
        this.projectClient = projectClient;
        this.objectMapper = objectMapper;
    }

    @Transactional
    public DiagramResponse create(CurrentUser user, Long projectId, CreateDiagramRequest request) {
        ProjectAccess access = projectClient.getProject(user, projectId);
        Diagram diagram = new Diagram();
        diagram.setProjectId(projectId);
        diagram.setName(request.name().strip());
        diagram.setKind(request.kind());
        diagram.setContent(validContent(request.content()));
        diagram.setAuthorId(user.userId());
        diagram.setLastEditorId(user.userId());
        sendForReview(diagram);
        return toResponse(repository.saveAndFlush(diagram), access, user);
    }

    @Transactional(readOnly = true)
    public List<DiagramSummaryResponse> mine(CurrentUser user) {
        return repository.findByAuthorIdOrderByUpdatedAtDesc(user.userId()).stream()
                .map(DiagramSummaryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<DiagramSummaryResponse> list(CurrentUser user, Long projectId) {
        projectClient.getProject(user, projectId);
        return repository.findByProjectIdOrderByUpdatedAtDesc(projectId).stream()
                .map(DiagramSummaryResponse::from)
                .toList();
    }

    @Transactional(readOnly = true)
    public DiagramResponse get(CurrentUser user, Long id) {
        Diagram diagram = find(id);
        ProjectAccess access = projectClient.getProject(user, diagram.getProjectId());
        return toResponse(diagram, access, user);
    }

    @Transactional
    public DiagramResponse update(CurrentUser user, Long id, UpdateDiagramRequest request) {
        Diagram diagram = find(id);
        ProjectAccess access = projectClient.getProject(user, diagram.getProjectId());
        DiagramPermissions permissions = DiagramPermissions.of(diagram, access, user);
        if (!permissions.canEdit()) {
            throw new DiagramException(HttpStatus.CONFLICT, statusMessage(diagram.getStatus()));
        }
        if (!diagram.getVersion().equals(request.version())) {
            throw new DiagramException(HttpStatus.CONFLICT,
                    "Ce diagramme vient d'être modifié par quelqu'un d'autre. Recharge-le avant d'enregistrer.");
        }
        diagram.setName(request.name().strip());
        diagram.setContent(validContent(request.content()));
        diagram.setLastEditorId(user.userId());
        sendForReview(diagram);
        return toResponse(repository.saveAndFlush(diagram), access, user);
    }

    @Transactional
    public DiagramResponse submit(CurrentUser user, Long id) {
        Diagram diagram = find(id);
        ProjectAccess access = projectClient.getProject(user, diagram.getProjectId());
        if (!DiagramPermissions.of(diagram, access, user).canSubmit()) {
            throw new DiagramException(HttpStatus.CONFLICT, statusMessage(diagram.getStatus()));
        }
        sendForReview(diagram);
        return toResponse(repository.saveAndFlush(diagram), access, user);
    }

    private static void sendForReview(Diagram diagram) {
        diagram.setStatus(DiagramStatus.PENDING);
        diagram.setSubmittedAt(Instant.now());
        diagram.setRejectionReason(null);
        diagram.setReviewerId(null);
        diagram.setReviewedAt(null);
    }

    @Transactional
    public DiagramResponse approve(CurrentUser user, Long id, Long version) {
        Diagram diagram = find(id);
        ProjectAccess access = requireReviewer(user, diagram);
        requireCurrentVersion(diagram, version);
        diagram.setStatus(DiagramStatus.APPROVED);
        diagram.setRejectionReason(null);
        diagram.setReviewerId(user.userId());
        diagram.setReviewedAt(Instant.now());
        return toResponse(repository.saveAndFlush(diagram), access, user);
    }

    @Transactional
    public DiagramResponse reject(CurrentUser user, Long id, Long version, RejectDiagramRequest request) {
        Diagram diagram = find(id);
        ProjectAccess access = requireReviewer(user, diagram);
        requireCurrentVersion(diagram, version);
        diagram.setStatus(DiagramStatus.REJECTED);
        diagram.setRejectionReason(request.reason().strip());
        diagram.setReviewerId(user.userId());
        diagram.setReviewedAt(Instant.now());
        return toResponse(repository.saveAndFlush(diagram), access, user);
    }

    @Transactional
    public DiagramResponse reopen(CurrentUser user, Long id) {
        Diagram diagram = find(id);
        ProjectAccess access = projectClient.getProject(user, diagram.getProjectId());
        if (!access.isAdmin()) {
            throw new DiagramException(HttpStatus.FORBIDDEN, "Seul un admin du projet peut rouvrir un diagramme approuvé");
        }
        if (diagram.getStatus() != DiagramStatus.APPROVED) {
            throw new DiagramException(HttpStatus.CONFLICT, "Seul un diagramme approuvé peut être rouvert");
        }
        diagram.setStatus(DiagramStatus.DRAFT);
        return toResponse(repository.saveAndFlush(diagram), access, user);
    }

    @Transactional
    public void delete(CurrentUser user, Long id) {
        Diagram diagram = find(id);
        ProjectAccess access = projectClient.getProject(user, diagram.getProjectId());
        if (!DiagramPermissions.of(diagram, access, user).canDelete()) {
            throw new DiagramException(HttpStatus.FORBIDDEN,
                    "Seul l'auteur (tant que le diagramme est un brouillon) ou un admin du projet peut le supprimer");
        }
        repository.delete(diagram);
    }

    private ProjectAccess requireReviewer(CurrentUser user, Diagram diagram) {
        ProjectAccess access = projectClient.getProject(user, diagram.getProjectId());
        if (!access.isAdmin()) {
            throw new DiagramException(HttpStatus.FORBIDDEN, "Seul un admin du projet peut approuver ou refuser un diagramme");
        }
        if (diagram.getStatus() != DiagramStatus.PENDING) {
            throw new DiagramException(HttpStatus.CONFLICT, "Ce diagramme n'est pas en attente de validation");
        }
        return access;
    }

    private void requireCurrentVersion(Diagram diagram, Long version) {
        if (version != null && !version.equals(diagram.getVersion())) {
            throw new DiagramException(HttpStatus.CONFLICT,
                    "Ce diagramme a changé depuis son ouverture. Recharge-le avant de décider.");
        }
    }

    private Diagram find(Long id) {
        return repository.findById(id)
                .orElseThrow(() -> new DiagramException(HttpStatus.NOT_FOUND, "Diagramme introuvable"));
    }

    private String validContent(String content) {
        if (content == null || content.isBlank()) {
            return null;
        }
        if (content.length() > MAX_CONTENT_LENGTH) {
            throw new DiagramException(HttpStatus.PAYLOAD_TOO_LARGE, "Le diagramme est trop volumineux");
        }
        try {
            if (!objectMapper.readTree(content).isObject()) {
                throw new DiagramException(HttpStatus.BAD_REQUEST, "Le contenu du diagramme doit être un objet JSON");
            }
        } catch (JsonProcessingException e) {
            throw new DiagramException(HttpStatus.BAD_REQUEST, "Le contenu du diagramme n'est pas un JSON valide");
        }
        return content;
    }

    private static String statusMessage(DiagramStatus status) {
        return switch (status) {
            case APPROVED -> "Ce diagramme est approuvé : un admin du projet doit le rouvrir pour le modifier";
            default -> "Action impossible dans l'état actuel du diagramme";
        };
    }

    private DiagramResponse toResponse(Diagram diagram, ProjectAccess access, CurrentUser user) {
        return DiagramResponse.from(diagram, DiagramPermissions.of(diagram, access, user));
    }
}
