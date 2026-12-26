package com.team.desktop.github;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;
import com.team.desktop.Session;
import com.team.desktop.github.GithubModels.Branch;
import com.team.desktop.github.GithubModels.Commit;
import com.team.desktop.github.GithubModels.Issue;
import com.team.desktop.github.GithubModels.LinkIssueRequest;
import com.team.desktop.github.GithubModels.NewIssue;
import com.team.desktop.github.GithubModels.Repository;
import com.team.desktop.github.GithubModels.RepositoryLink;
import com.team.desktop.github.GithubModels.Status;
import com.team.desktop.github.GithubModels.TaskIssueLink;

/*
 * Vérifie que le client lit correctement ce que les serveurs envoient.
 * Un faux serveur local répond avec EXACTEMENT les JSON produits par integration-service
 * (noms de champs, dates en ISO, noms de GitHub comme full_name) : si un DTO du serveur change,
 * ce test le signale avant que l'écran ne casse.
 */
class ApiContractTest {

    private HttpServer server;
    private IntegrationApi api;

    /* Ce que le faux serveur a reçu en dernier */
    private String lastMethod;
    private String lastBody;
    private String lastUserId;

    /* "METHODE /chemin?requête" -> code HTTP et corps de la réponse */
    private final Map<String, Object[]> routes = new HashMap<>();

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            lastMethod = exchange.getRequestMethod();
            lastBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            lastUserId = exchange.getRequestHeaders().getFirst("X-User-Id");
            String key = lastMethod + " " + exchange.getRequestURI();
            Object[] route = routes.getOrDefault(key, new Object[] {404, "{\"error\":\"route inconnue : " + key + "\"}"});
            byte[] bytes = ((String) route[1]).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders((int) route[0], bytes.length == 0 ? -1 : bytes.length);
            if (bytes.length > 0) {
                exchange.getResponseBody().write(bytes);
            }
            exchange.close();
        });
        server.start();
        api = new IntegrationApi("http://127.0.0.1:" + server.getAddress().getPort(), new Session("1"), "faux-service");
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private void respond(String key, int status, String body) {
        routes.put(key, new Object[] {status, body});
    }

    @Test
    void readsBranches() throws ApiException {
        respond("GET /b", 200, "[{\"name\":\"main\",\"lastCommitSha\":\"abc1234567\",\"isProtected\":true},"
                + "{\"name\":\"dev\",\"lastCommitSha\":\"def7654321\",\"isProtected\":false}]");

        Branch[] branches = api.get("/b", Branch[].class);

        assertEquals(2, branches.length);
        assertEquals("main", branches[0].name());
        assertTrue(branches[0].isProtected());
        assertFalse(branches[1].isProtected());
        assertEquals("1", lastUserId);   /* l'identité est envoyée à chaque requête */
    }

    @Test
    void readsCommitsWithAMissingGithubAccount() throws ApiException {
        respond("GET /c", 200, "[{\"sha\":\"abc1234567\",\"message\":\"Titre\",\"authorName\":\"Ali\","
                + "\"authorLogin\":null,\"date\":\"2026-12-08T12:50:48Z\",\"htmlUrl\":\"https://github.com/x/y/commit/abc\"}]");

        Commit[] commits = api.get("/c", Commit[].class);

        assertEquals("Titre", commits[0].message());
        assertNull(commits[0].authorLogin());   /* un commit sans compte GitHub associé n'est pas une erreur */
        assertEquals("2026-12-08T12:50:48Z", commits[0].date());
    }

    @Test
    void readsIssuesWithLabels() throws ApiException {
        respond("GET /i", 200, "[{\"number\":3,\"title\":\"Tâche 101 : test\",\"state\":\"open\",\"authorLogin\":\"aliiiimc\","
                + "\"labels\":[\"bug\",\"urgent\"],\"comments\":2,\"htmlUrl\":\"https://github.com/x/y/issues/3\","
                + "\"createdAt\":\"2026-12-08T12:50:48Z\",\"updatedAt\":\"2026-12-08T13:00:00Z\"}]");

        Issue[] issues = api.get("/i", Issue[].class);

        assertEquals(3L, issues[0].number());
        assertEquals("Tâche 101 : test", issues[0].title());   /* les accents survivent au transport */
        assertEquals(2, issues[0].labels().size());
        assertEquals(2, issues[0].comments());
    }

    @Test
    void readsRepositoriesWithGithubFieldNames() throws ApiException {
        respond("GET /r", 200, "[{\"id\":1482397482,\"name\":\"study\",\"full_name\":\"aliiiimc/study\",\"private\":true,"
                + "\"html_url\":\"https://github.com/aliiiimc/study\",\"default_branch\":\"main\",\"description\":null}]");

        Repository[] repos = api.get("/r", Repository[].class);

        assertEquals("aliiiimc/study", repos[0].fullName());
        assertTrue(repos[0].isPrivate());
        assertEquals("main", repos[0].defaultBranch());
    }

    @Test
    void readsStatusAndRepositoryLink() throws ApiException {
        respond("GET /s", 200, "{\"connected\":true,\"githubLogin\":\"aliiiimc\",\"reconnectBefore\":\"2027-06-05T16:30:17Z\"}");
        respond("GET /l", 200, "{\"projectId\":2,\"githubRepoId\":1482397482,\"fullName\":\"aliiiimc/study\","
                + "\"htmlUrl\":\"https://github.com/aliiiimc/study\",\"linkedByUserId\":1,\"linkedAt\":\"2026-12-07T17:35:51.018154700Z\"}");

        Status status = api.get("/s", Status.class);
        RepositoryLink link = api.get("/l", RepositoryLink.class);

        assertTrue(status.connected());
        assertEquals("aliiiimc", status.githubLogin());
        assertEquals(2L, link.projectId());
        assertEquals("aliiiimc/study", link.fullName());
    }

    @Test
    void readsTaskIssueLinks() throws ApiException {
        String json = "{\"taskId\":101,\"projectId\":2,\"issueNumber\":3,\"issueTitle\":\"T\",\"issueState\":\"open\","
                + "\"htmlUrl\":\"https://github.com/x/y/issues/3\",\"linkedByUserId\":1,\"linkedAt\":\"2026-12-08T12:50:48.282181600Z\"}";
        respond("GET /t", 200, json);
        respond("GET /ts", 200, "[" + json.replace("\"issueState\":\"open\"", "\"issueState\":null") + "]");   /* la liste ne lit pas GitHub */

        TaskIssueLink one = api.get("/t", TaskIssueLink.class);
        TaskIssueLink[] list = api.get("/ts", TaskIssueLink[].class);

        assertEquals(101L, one.taskId());
        assertEquals("open", one.issueState());
        assertNull(list[0].issueState());
    }

    @Test
    void readsTaskCommits() throws ApiException {
        respond("GET /api/integration/projects/2/task-commits", 200, """
                [{"taskId":101,"issueNumber":3,"commits":[{"sha":"1e103bf","message":"Login","authorName":"Ali",
                  "authorLogin":null,"date":"2026-12-03T16:33:57Z","htmlUrl":"https://x"}]}]""");

        GithubModels.TaskCommits[] tasks = api.get("/api/integration/projects/2/task-commits", GithubModels.TaskCommits[].class);

        assertEquals(3L, tasks[0].issueNumber());
        assertEquals("Login", tasks[0].commits().get(0).message());
    }

    @Test
    void sendsANewIssueAsJson() throws ApiException {
        respond("POST /issues", 200, "{\"number\":4,\"title\":\"Nouvelle\",\"state\":\"open\",\"labels\":[],\"comments\":0,"
                + "\"htmlUrl\":\"https://github.com/x/y/issues/4\"}");

        Issue created = api.post("/issues", new NewIssue("Nouvelle", "Description"), Issue.class);

        assertEquals("POST", lastMethod);
        assertTrue(lastBody.contains("\"title\":\"Nouvelle\""));
        assertTrue(lastBody.contains("\"body\":\"Description\""));
        assertEquals(4L, created.number());
    }

    @Test
    void linksAnExistingIssueWithPut() throws ApiException {
        respond("PUT /tasks/101/issue", 200, "{\"taskId\":101,\"projectId\":2,\"issueNumber\":3,\"issueTitle\":\"T\","
                + "\"issueState\":\"open\",\"htmlUrl\":\"u\",\"linkedByUserId\":1,\"linkedAt\":\"2026-12-08T12:50:48Z\"}");

        TaskIssueLink linked = api.put("/tasks/101/issue", new LinkIssueRequest(3L), TaskIssueLink.class);

        assertEquals("PUT", lastMethod);
        assertEquals("{\"issueNumber\":3}", lastBody);
        assertEquals(101L, linked.taskId());
    }

    @Test
    void deleteWithNoContentReturnsNothing() throws ApiException {
        respond("DELETE /tasks/101/issue", 204, "");

        api.delete("/tasks/101/issue");

        assertEquals("DELETE", lastMethod);
    }

    @Test
    void integrationServiceErrorsShowTheServerMessage() {
        respond("GET /x", 404, "{\"error\":\"Aucun dépôt GitHub lié à ce projet\"}");

        ApiException error = assertThrows(ApiException.class, () -> api.get("/x", RepositoryLink.class));

        assertEquals(404, error.getStatus());
        assertEquals("Aucun dépôt GitHub lié à ce projet", error.getMessage());
    }

    @Test
    void projectServiceErrorsShowTheMessageField() {
        /* project-service répond avec "error": "Forbidden" ET "message": le détail utile */
        respond("GET /p", 403, "{\"timestamp\":\"2026-12-08T12:00:00\",\"status\":403,\"error\":\"Forbidden\","
                + "\"message\":\"You are not a member of project 2\",\"path\":\"/api/projects/2\"}");

        ApiException error = assertThrows(ApiException.class, () -> api.get("/p", Status.class));

        assertEquals(403, error.getStatus());
        assertEquals("You are not a member of project 2", error.getMessage());
    }

    @Test
    void anUnreachableServiceGivesAClearMessage() {
        server.stop(0);   /* plus personne n'écoute */

        ApiException error = assertThrows(ApiException.class, () -> api.get("/x", Status.class));

        assertEquals(0, error.getStatus());
        assertTrue(error.getMessage().contains("faux-service"));
    }
}
