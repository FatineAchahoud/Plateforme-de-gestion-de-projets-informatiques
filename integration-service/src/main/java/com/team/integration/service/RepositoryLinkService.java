package com.team.integration.service;

import java.time.Instant;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

import com.team.integration.dto.GithubRepositoriesResponse;
import com.team.integration.dto.LinkRepositoryRequest;
import com.team.integration.dto.RepositoryLinkResponse;
import com.team.integration.entity.RepositoryLink;
import com.team.integration.exception.IntegrationException;
import com.team.integration.repository.RepositoryLinkRepository;
import com.team.integration.security.CurrentUser;

@Service
public class RepositoryLinkService {

    private final RepositoryLinkRepository repositoryLinkRepository;
    private final GithubRepositoryService githubRepositoryService;
    private final ProjectAccessService projectAccessService;

    public RepositoryLinkService(RepositoryLinkRepository repositoryLinkRepository,
                                 GithubRepositoryService githubRepositoryService,
                                 ProjectAccessService projectAccessService) {
        this.repositoryLinkRepository = repositoryLinkRepository;
        this.githubRepositoryService = githubRepositoryService;
        this.projectAccessService = projectAccessService;
    }

    /* Lie un dépôt à un projet (ou remplace le dépôt déjà lié) : réservé aux ADMIN du projet */
    public RepositoryLinkResponse link(CurrentUser user, LinkRepositoryRequest request) {
        if (request.projectId() == null || request.githubRepoId() == null) {
            throw new IntegrationException(HttpStatus.BAD_REQUEST,
                    "projectId et githubRepoId sont obligatoires");
        }

        projectAccessService.requireAdmin(user, request.projectId());

        /* Le dépôt doit être dans la liste GitHub de l'utilisateur : on ne croit pas l'id sur parole */
        GithubRepositoriesResponse.Repository repo = githubRepositoryService.listRepositories(user.userId()).stream()
                .filter(r -> r.id().equals(request.githubRepoId()))
                .findFirst()
                .orElseThrow(() -> new IntegrationException(HttpStatus.FORBIDDEN,
                        "Ce dépôt n'est pas accessible avec ton compte GitHub"));

        /* Un seul dépôt par projet : on met à jour la ligne si elle existe déjà */
        RepositoryLink link = repositoryLinkRepository.findByProjectId(request.projectId())
                .orElseGet(RepositoryLink::new);

        link.setProjectId(request.projectId());
        link.setGithubRepoId(repo.id());
        link.setFullName(repo.fullName());
        link.setLinkedByUserId(user.userId());
        link.setLinkedAt(Instant.now());

        return toResponse(repositoryLinkRepository.save(link));
    }

    /* Quel dépôt est lié à ce projet ? Réservé aux membres */
    public RepositoryLinkResponse getLink(CurrentUser user, Long projectId) {
        projectAccessService.requireMember(user, projectId);
        return toResponse(findLink(projectId));
    }

    /* Retire le lien (le dépôt GitHub lui-même n'est pas touché) : réservé aux ADMIN */
    public void unlink(CurrentUser user, Long projectId) {
        projectAccessService.requireAdmin(user, projectId);
        repositoryLinkRepository.delete(findLink(projectId));
    }

    /* Utilisé aussi par les lots suivants (branches, commits, issues), APRÈS un contrôle d'accès */
    public RepositoryLink findLink(Long projectId) {
        return repositoryLinkRepository.findByProjectId(projectId)
                .orElseThrow(() -> new IntegrationException(HttpStatus.NOT_FOUND,
                        "Aucun dépôt GitHub lié à ce projet"));
    }

    private RepositoryLinkResponse toResponse(RepositoryLink link) {
        return new RepositoryLinkResponse(
                link.getProjectId(),
                link.getGithubRepoId(),
                link.getFullName(),
                "https://github.com/" + link.getFullName(),
                link.getLinkedByUserId(),
                link.getLinkedAt());
    }
}