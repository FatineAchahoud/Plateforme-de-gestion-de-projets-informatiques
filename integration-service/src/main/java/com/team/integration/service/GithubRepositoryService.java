package com.team.integration.service;

import java.util.ArrayList;
import java.util.List;

import org.springframework.stereotype.Service;

import com.team.integration.client.GithubApiClient;
import com.team.integration.dto.GithubInstallationsResponse;
import com.team.integration.dto.GithubRepositoriesResponse;

@Service
public class GithubRepositoryService {

    private final GithubAuthService githubAuthService;
    private final GithubApiClient githubApiClient;

    public GithubRepositoryService(GithubAuthService githubAuthService, GithubApiClient githubApiClient) {
        this.githubAuthService = githubAuthService;
        this.githubApiClient = githubApiClient;
    }

    /* Liste tous les dépôts accessibles à l'utilisateur via les installations de l'app */
    public List<GithubRepositoriesResponse.Repository> listRepositories(Long userId) {
        String accessToken = githubAuthService.getValidAccessToken(userId);

        GithubInstallationsResponse installations = githubApiClient.getInstallations(accessToken);

        List<GithubRepositoriesResponse.Repository> result = new ArrayList<>();
        for (GithubInstallationsResponse.Installation installation : installations.installations()) {
            GithubRepositoriesResponse repos =
                    githubApiClient.getInstallationRepositories(accessToken, installation.id());
            result.addAll(repos.repositories());
        }
        return result;
    }
}