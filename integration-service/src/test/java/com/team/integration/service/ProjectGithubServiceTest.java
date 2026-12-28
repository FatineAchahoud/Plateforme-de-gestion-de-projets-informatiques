package com.team.integration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.team.integration.client.GithubApiClient;
import com.team.integration.dto.CommitResponse;
import com.team.integration.dto.GithubCommit;
import com.team.integration.entity.RepositoryLink;
import com.team.integration.security.CurrentUser;

class ProjectGithubServiceTest {

    @Test
    void findsTheIssuesCitedInACommitMessage() {
        assertThat(ProjectGithubService.citedIssues("Ajout du login, Fixes #3")).containsExactly(3L);
        assertThat(ProjectGithubService.citedIssues("Titre\n\nFixes #3, closes #12 (#3)")).containsExactly(3L, 12L);
        assertThat(ProjectGithubService.citedIssues("#30 n'est pas #3")).containsExactly(30L, 3L);
        assertThat(ProjectGithubService.citedIssues("autre/depot#3 couleur #3a2f25 &#39;")).isEmpty();
        assertThat(ProjectGithubService.citedIssues(null)).isEmpty();
    }

    @Test
    void groupsCommitsByRequestedIssue() {
        RepositoryLinkService links = mock(RepositoryLinkService.class);
        GithubAuthService auth = mock(GithubAuthService.class);
        GithubApiClient api = mock(GithubApiClient.class);
        RepositoryLink link = new RepositoryLink();
        link.setFullName("aliiiimc/study");
        link.setLinkedByUserId(1L);
        when(links.findLink(2L)).thenReturn(link);
        when(auth.getValidAccessToken(1L)).thenReturn("jeton");
        when(api.listCommits("jeton", "aliiiimc", "study", null, 100)).thenReturn(List.of(
                commit("a", "Login\n\nFixes #3"), commit("b", "Sans rapport"), commit("c", "Suite #3 et #8")));
        ProjectGithubService service = new ProjectGithubService(mock(ProjectAccessService.class), links, auth, api);

        Map<Long, List<CommitResponse>> found = service.findCommitsCiting(new CurrentUser(1L, null), 2L, Set.of(3L, 5L));

        assertThat(found).containsOnlyKeys(3L);   /* #5 n'est citée nulle part, #8 n'est pas demandée */
        assertThat(found.get(3L)).extracting(CommitResponse::sha).containsExactly("a", "c");
        assertThat(found.get(3L).get(0).message()).isEqualTo("Login");
    }

    private GithubCommit commit(String sha, String message) {
        return new GithubCommit(sha, "https://x", new GithubCommit.Details(message, null), null);
    }
}
