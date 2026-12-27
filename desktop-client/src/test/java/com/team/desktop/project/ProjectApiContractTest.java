package com.team.desktop.project;

import static org.junit.jupiter.api.Assertions.*;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import com.sun.net.httpserver.HttpServer;
import com.team.desktop.Session;
import com.team.desktop.auth.GatewayApi;
import com.team.desktop.github.ApiException;
import com.team.desktop.github.IntegrationApi;
import com.team.desktop.project.ProjectModels.*;

/*
 * Vérifie le contrat JSON entre ProjectApiClient (IntegrationApi & GatewayApi) et project-service.
 */
class ProjectApiContractTest {

    private HttpServer server;
    private String baseUrl;
    private ProjectApiClient client;

    private String lastMethod;
    private String lastPath;
    private String lastBody;
    private String lastUserId;
    private String lastAuthorization;

    private final Map<String, Object[]> routes = new HashMap<>();

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", exchange -> {
            lastMethod = exchange.getRequestMethod();
            lastPath = exchange.getRequestURI().toString();
            lastBody = new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
            lastUserId = exchange.getRequestHeaders().getFirst("X-User-Id");
            lastAuthorization = exchange.getRequestHeaders().getFirst("Authorization");

            String key = lastMethod + " " + lastPath;
            Object[] route = routes.getOrDefault(key, new Object[]{404, "{\"message\":\"Route inconnue : " + key + "\"}"});
            byte[] bytes = ((String) route[1]).getBytes(StandardCharsets.UTF_8);
            exchange.getResponseHeaders().add("Content-Type", "application/json");
            exchange.sendResponseHeaders((int) route[0], bytes.length == 0 ? -1 : bytes.length);
            if (bytes.length > 0) {
                exchange.getResponseBody().write(bytes);
            }
            exchange.close();
        });
        server.start();
        baseUrl = "http://127.0.0.1:" + server.getAddress().getPort();
        IntegrationApi api = new IntegrationApi(baseUrl, new Session("1"), "mock-project-service");
        client = new ProjectApiClient(api, api);
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private void respond(String key, int status, String body) {
        routes.put(key, new Object[]{status, body});
    }

    @Test
    void listProjectsWithFiltersAndDeserializePage() throws ApiException {
        respond("GET /api/projects?page=0&size=10&sortBy=createdAt&direction=desc&status=IN_PROGRESS&search=tesserae&techStackId=3&role=ADMIN",
                200,
                """
                {
                  "items": [{
                    "id": 10,
                    "name": "Tesserae",
                    "description": "Plateforme collaborative",
                    "adminId": 1,
                    "status": "IN_PROGRESS",
                    "startDate": "2026-01-10",
                    "deadline": "2026-12-31",
                    "overdue": false,
                    "currentUserRole": "ADMIN",
                    "memberCount": 4,
                    "techStacks": [{"id": 3, "name": "Spring Boot", "category": "FRAMEWORK"}],
                    "createdAt": "2026-01-10T10:00:00",
                    "updatedAt": "2026-01-12T10:00:00"
                  }],
                  "pageNumber": 0,
                  "pageSize": 10,
                  "totalItems": 1,
                  "totalPages": 1,
                  "hasNext": false,
                  "hasPrevious": false
                }
                """);

        ProjectPage page = client.listProjects("IN_PROGRESS", "tesserae", 3L, "ADMIN", 0, 10, "createdAt", "desc");

        assertEquals(1, page.items().size());
        ProjectItem item = page.items().get(0);
        assertEquals(10L, item.id());
        assertTrue(item.isAdmin());
        assertEquals(4L, item.memberCount());
        assertEquals("Spring Boot", item.techStacks().get(0).name());
        assertEquals("1", lastUserId);
    }

    @Test
    void crudAndPatchStatusWorkEndToEnd() throws ApiException {
        String sampleProjectJson = """
                {
                  "id": 5, "name": "Projet Alpha", "description": "Desc", "adminId": 1,
                  "status": "COMPLETED", "startDate": "2026-02-01", "deadline": "2026-06-01",
                  "overdue": false, "currentUserRole": "ADMIN", "memberCount": 1,
                  "techStacks": [], "createdAt": "2026-02-01T09:00:00", "updatedAt": "2026-02-01T09:00:00"
                }
                """;
        respond("POST /api/projects", 201, sampleProjectJson);
        respond("PATCH /api/projects/5/status", 200, sampleProjectJson);
        respond("DELETE /api/projects/5", 204, "");

        ProjectItem created = client.createProject(
                new CreateProjectPayload("Projet Alpha", "Desc", "PLANNING", "2026-02-01", "2026-06-01", Set.of(1L)));
        assertEquals(5L, created.id());
        assertEquals("POST", lastMethod);

        ProjectItem patched = client.updateProjectStatus(5L, "COMPLETED");
        assertEquals("PATCH", lastMethod);
        assertEquals("COMPLETED", patched.status());
        assertTrue(lastBody.contains("COMPLETED"));

        client.deleteProject(5L);
        assertEquals("DELETE", lastMethod);
    }

    @Test
    void membersRolePatchAndUserLookup() throws ApiException {
        respond("GET /api/projects/5/members", 200,
                "[{\"id\":1,\"projectId\":5,\"userId\":1,\"userEmail\":\"rabie@team.com\",\"projectRole\":\"ADMIN\",\"joinedAt\":\"2026-02-01T09:00:00\"}]");
        respond("PATCH /api/projects/5/members/2/role", 200,
                "{\"id\":2,\"projectId\":5,\"userId\":2,\"userEmail\":\"nada@team.com\",\"projectRole\":\"ADMIN\",\"joinedAt\":\"2026-02-02T09:00:00\"}");
        respond("GET /api/users?ids=1,2", 200,
                "[{\"id\":1,\"firstName\":\"Rabie\",\"lastName\":\"LM\",\"email\":\"rabie@team.com\",\"role\":\"USER\"}]");

        List<MemberItem> members = client.listMembers(5L);
        assertEquals(1, members.size());
        assertTrue(members.get(0).isAdmin());

        MemberItem promoted = client.updateMemberRole(5L, 2L, "ADMIN");
        assertEquals("PATCH", lastMethod);
        assertEquals("ADMIN", promoted.projectRole());

        Map<Long, UserProfile> profiles = client.lookupUsersSafely(List.of(1L, 2L));
        assertEquals("Rabie LM", profiles.get(1L).fullName());
    }

    @Test
    void invitationsTokenExtractionAndAccept() throws ApiException {
        assertEquals("abcXYZ123", ProjectApiClient.extractToken("http://localhost:8080/api/invitations/token/abcXYZ123/"));
        assertEquals("abcXYZ123", ProjectApiClient.extractToken("  abcXYZ123  "));

        respond("POST /api/invitations/token/abcXYZ123/accept", 200,
                """
                {
                  "invitation": {
                    "id": 9, "projectId": 5, "projectName": "Tesserae", "invitedBy": 1,
                    "invitedEmail": "nada@team.com", "invitationToken": "abcXYZ123",
                    "inviteUrl": "http://localhost:8080/api/invitations/token/abcXYZ123",
                    "type": "EMAIL", "proposedRole": "USER", "status": "ACCEPTED",
                    "expirationDate": "2026-12-30T10:00:00", "createdAt": "2026-12-20T10:00:00",
                    "respondedAt": "2026-12-21T10:00:00"
                  },
                  "membership": {
                    "id": 15, "projectId": 5, "userId": 2, "userEmail": "nada@team.com",
                    "projectRole": "USER", "joinedAt": "2026-12-21T10:00:00"
                  }
                }
                """);

        AcceptInvitationResult result = client.acceptInvitation("http://localhost:8080/api/invitations/token/abcXYZ123");
        assertEquals("ACCEPTED", result.invitation().status());
        assertEquals(2L, result.membership().userId());
    }

    @Test
    void gatewayApiPatchSendsBearerTokenAndTranslatesErrors() throws ApiException {
        respond("PATCH /api/projects/5/status", 200,
                "{\"id\":5,\"name\":\"Alpha\",\"status\":\"IN_PROGRESS\",\"currentUserRole\":\"ADMIN\",\"memberCount\":2,\"techStacks\":[]}");
        respond("DELETE /api/projects/99", 403,
                "{\"status\":403,\"error\":\"Forbidden\",\"message\":\"Only project administrators can perform this action\"}");

        var jwtSession = new com.team.desktop.auth.Session(
                "mock-jwt-value",
                new com.team.desktop.auth.Session.User(1L, "Rabie", "LM", "rabie@team.com", "USER"));
        GatewayApi gatewayApi = new GatewayApi(baseUrl, jwtSession);
        try {
            ProjectApiClient gwClient = new ProjectApiClient(gatewayApi, gatewayApi);
            ProjectItem updated = gwClient.updateProjectStatus(5L, "IN_PROGRESS");
            assertEquals("PATCH", lastMethod);
            assertEquals("Bearer mock-jwt-value", lastAuthorization);
            assertEquals("IN_PROGRESS", updated.status());

            ApiException ex = assertThrows(ApiException.class, () -> gwClient.deleteProject(99L));
            assertEquals(403, ex.getStatus());
            assertTrue(ex.getMessage().contains("administrators"));
        } finally {
            gatewayApi.close();
        }
    }
}
