package com.team.integration.service;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.web.client.HttpClientErrorException;

import com.team.integration.client.GithubApiClient;
import com.team.integration.dto.CommitResponse;
import com.team.integration.dto.CreateIssueRequest;
import com.team.integration.dto.GithubCommit;
import com.team.integration.dto.GithubIssue;
import com.team.integration.entity.RepositoryLink;
import com.team.integration.exception.IntegrationException;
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

    /* Le dépôt a été lié par l'utilisateur 1 (admin) ; c'est le membre 5 qui crée l'issue */
    private final GithubAuthService memberAuth = mock(GithubAuthService.class);
    private final GithubApiClient memberApi = mock(GithubApiClient.class);
    private final CurrentUser member = new CurrentUser(5L, null);

    private final ProjectAccessService access = mock(ProjectAccessService.class);

    private ProjectGithubService serviceLinkedByAdmin() {
        RepositoryLinkService links = mock(RepositoryLinkService.class);
        RepositoryLink link = new RepositoryLink();
        link.setFullName("aliiiimc/study");
        link.setLinkedByUserId(1L);
        when(links.findLink(2L)).thenReturn(link);
        return new ProjectGithubService(access, links, memberAuth, memberApi);
    }

    @Test
    void issueIsCreatedWithTheTokenOfTheMemberNotOfTheAdmin() {
        GithubIssue created = mock(GithubIssue.class);
        when(created.number()).thenReturn(12L);
        when(memberAuth.getValidAccessToken(5L)).thenReturn("jeton-membre");
        when(memberApi.createIssue("jeton-membre", "aliiiimc", "study", "Titre", null)).thenReturn(created);

        assertThat(serviceLinkedByAdmin().createIssue(member, 2L, new CreateIssueRequest("Titre", null)).number())
                .isEqualTo(12L);
        verify(memberAuth, never()).getValidAccessToken(1L);
    }

    @Test
    void memberWithoutGithubAccountIsAskedToConnect() {
        when(memberAuth.getValidAccessToken(5L))
                .thenThrow(new IntegrationException(HttpStatus.NOT_FOUND, "Aucun compte GitHub"));

        assertThatThrownBy(() -> serviceLinkedByAdmin().createIssue(member, 2L, new CreateIssueRequest("Titre", null)))
                .isInstanceOf(IntegrationException.class)
                .hasMessageContaining("Connecte ton compte GitHub")
                .extracting("status").isEqualTo(HttpStatus.FORBIDDEN);
        verify(memberApi, never()).createIssue(any(), any(), any(), any(), any());
    }

    @Test
    void memberWithoutAccessToTheRepositoryGetsAClearMessage() {
        when(memberAuth.getValidAccessToken(5L)).thenReturn("jeton-membre");
        when(memberApi.createIssue(any(), any(), any(), any(), any())).thenThrow(
                HttpClientErrorException.create(HttpStatus.NOT_FOUND, "Not Found", HttpHeaders.EMPTY, null, null));

        assertThatThrownBy(() -> serviceLinkedByAdmin().createIssue(member, 2L, new CreateIssueRequest("Titre", null)))
                .isInstanceOf(IntegrationException.class)
                .hasMessageContaining("aliiiimc/study")
                .extracting("status").isEqualTo(HttpStatus.FORBIDDEN);
    }

    @Test
    void repositoryIsReadWithTheTokenOfTheAdminWhileStillAMember() {
        when(access.isMember(2L, 1L)).thenReturn(true);
        when(memberAuth.getValidAccessToken(1L)).thenReturn("jeton-admin");
        when(memberApi.listBranches("jeton-admin", "aliiiimc", "study")).thenReturn(List.of());

        assertThat(serviceLinkedByAdmin().listBranches(member, 2L)).isEmpty();
        verify(memberApi).listBranches("jeton-admin", "aliiiimc", "study");
    }

    @Test
    void tokenOfAnAdminWhoLeftTheProjectIsNoLongerUsed() {
        when(access.isMember(2L, 1L)).thenReturn(false);

        assertThatThrownBy(() -> serviceLinkedByAdmin().listBranches(member, 2L))
                .isInstanceOf(IntegrationException.class)
                .hasMessageContaining("n'est plus membre")
                .extracting("status").isEqualTo(HttpStatus.FORBIDDEN);
        verify(memberAuth, never()).getValidAccessToken(any());
    }

    private GithubCommit commit(String sha, String message) {
        return new GithubCommit(sha, "https://x", new GithubCommit.Details(message, null), null);
    }
}
