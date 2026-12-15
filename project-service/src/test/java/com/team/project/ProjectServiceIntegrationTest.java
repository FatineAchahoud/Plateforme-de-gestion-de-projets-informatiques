package com.team.project;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.team.project.dto.*;
import com.team.project.entity.ProjectRole;
import com.team.project.entity.ProjectStatus;
import com.team.project.entity.TechCategory;
import com.team.project.repository.InvitationRepository;
import com.team.project.repository.ProjectMemberRepository;
import com.team.project.repository.ProjectRepository;
import com.team.project.repository.TechStackRepository;
import com.team.project.security.JwtService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import java.time.LocalDate;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.hamcrest.Matchers.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ProjectServiceIntegrationTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private ObjectMapper objectMapper;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private ProjectRepository projectRepository;

    @Autowired
    private ProjectMemberRepository memberRepository;

    @Autowired
    private InvitationRepository invitationRepository;

    @Autowired
    private TechStackRepository techStackRepository;

    private String rabieJwt;
    private String nadaJwt;
    private String aliJwt;

    @BeforeEach
    void cleanDatabase() {
        invitationRepository.deleteAll();
        memberRepository.deleteAll();
        projectRepository.deleteAll();

        rabieJwt = jwtService.generateToken(1L, "rabie@team.com", "USER", 3600_000L);
        nadaJwt = jwtService.generateToken(2L, "nada@team.com", "USER", 3600_000L);
        aliJwt = jwtService.generateToken(3L, "ali@team.com", "USER", 3600_000L);
    }

    @Test
    void security_shouldRequireAuthAndRejectInvalidJwt() throws Exception {
        mockMvc.perform(get("/api/projects"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.status").value(401));

        mockMvc.perform(get("/api/projects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer invalid.jwt.token")
                        .header("X-User-Id", "1"))
                .andExpect(status().isUnauthorized());

        mockMvc.perform(get("/api/projects")
                        .header("X-User-Id", "1")
                        .header("X-User-Email", "rabie@team.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.items").isArray());
    }

    @Test
    void projectLifecycle_crudFilteringAndPerProjectRbac() throws Exception {
        Long javaStackId = techStackRepository.findByNameIgnoreCase("Java").orElseThrow().getId();
        Long springStackId = techStackRepository.findByNameIgnoreCase("Spring Boot").orElseThrow().getId();

        // 1. Validation error when deadline precedes startDate
        var badDates = new CreateProjectRequest(
                "Bad Schedule", "desc", ProjectStatus.PLANNING,
                LocalDate.of(2026, 6, 10), LocalDate.of(2026, 6, 1), null
        );
        mockMvc.perform(post("/api/projects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(badDates)))
                .andExpect(status().isBadRequest());

        // 2. Create project with initial tech stacks -> creator becomes ADMIN
        var createReq = new CreateProjectRequest(
                "DevOps Platform",
                "Collaborative Java microservices platform",
                ProjectStatus.IN_PROGRESS,
                LocalDate.of(2026, 1, 1),
                LocalDate.of(2026, 12, 31),
                Set.of(javaStackId, springStackId)
        );
        MvcResult createRes = mockMvc.perform(post("/api/projects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(createReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.name").value("DevOps Platform"))
                .andExpect(jsonPath("$.adminId").value(1))
                .andExpect(jsonPath("$.currentUserRole").value("ADMIN"))
                .andExpect(jsonPath("$.memberCount").value(1))
                .andExpect(jsonPath("$.techStacks", hasSize(2)))
                .andReturn();

        Long projectId = objectMapper.readTree(createRes.getResponse().getContentAsString()).get("id").asLong();

        // 3. Non-member gets 403; non-existent project gets 404
        mockMvc.perform(get("/api/projects/{id}", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + nadaJwt))
                .andExpect(status().isForbidden());

        mockMvc.perform(get("/api/projects/{id}", 999999L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt))
                .andExpect(status().isNotFound());

        // 4. Add Nada as USER -> Nada can view, CANNOT update or delete
        mockMvc.perform(post("/api/projects/{id}/members", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AddMemberRequest(2L, "nada@team.com", ProjectRole.USER))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.projectRole").value("USER"));

        mockMvc.perform(get("/api/projects/{id}", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + nadaJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.currentUserRole").value("USER"))
                .andExpect(jsonPath("$.memberCount").value(2));

        mockMvc.perform(patch("/api/projects/{id}/status", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + nadaJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateProjectStatusRequest(ProjectStatus.COMPLETED))))
                .andExpect(status().isForbidden());

        // 5. Same user (Nada) can be ADMIN of her own second project (per-project role isolation!)
        var nadaProjectReq = new CreateProjectRequest(
                "Nada Kanban App", "Task module", ProjectStatus.PLANNING, null, null, null
        );
        MvcResult nadaProjectRes = mockMvc.perform(post("/api/projects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + nadaJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(nadaProjectReq)))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.currentUserRole").value("ADMIN"))
                .andReturn();
        Long nadaProjectId = objectMapper.readTree(nadaProjectRes.getResponse().getContentAsString()).get("id").asLong();

        // Filter Nada's projects by role=ADMIN -> only 1 project
        mockMvc.perform(get("/api/projects")
                        .param("role", "ADMIN")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + nadaJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1))
                .andExpect(jsonPath("$.items[0].id").value(nadaProjectId));

        // Filter Rabie's projects by techStackId & search keyword
        mockMvc.perform(get("/api/projects")
                        .param("techStackId", String.valueOf(springStackId))
                        .param("search", "devops")
                        .param("status", "IN_PROGRESS")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalItems").value(1));

        // 6. Admin updates and deletes project
        mockMvc.perform(put("/api/projects/{id}", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateProjectRequest(
                                "DevOps Platform v2", "Updated", ProjectStatus.COMPLETED,
                                LocalDate.of(2026, 1, 1), LocalDate.of(2026, 11, 30)
                        ))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.name").value("DevOps Platform v2"))
                .andExpect(jsonPath("$.status").value("COMPLETED"));

        mockMvc.perform(delete("/api/projects/{id}", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt))
                .andExpect(status().isNoContent());

        assertThat(projectRepository.existsById(projectId)).isFalse();
        assertThat(memberRepository.findByProjectIdOrderByJoinedAtAsc(projectId)).isEmpty();
    }

    @Test
    void invitationsFlow_emailAndShareableLinkEndToEnd() throws Exception {
        Long projectId = createProjectAs(rabieJwt, "Invitation Test Project", ProjectStatus.IN_PROGRESS);

        // 1. Send email invitation to Nada
        MvcResult emailInvRes = mockMvc.perform(post("/api/projects/{id}/invitations/email", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateEmailInvitationRequest("nada@team.com", ProjectRole.USER, 7))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("EMAIL"))
                .andExpect(jsonPath("$.status").value("PENDING"))
                .andReturn();

        String emailToken = objectMapper.readTree(emailInvRes.getResponse().getContentAsString())
                .get("invitationToken").asText();

        // 2. Nada sees it in GET /api/invitations/my
        mockMvc.perform(get("/api/invitations/my")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + nadaJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)))
                .andExpect(jsonPath("$[0].invitationToken").value(emailToken));

        // 3. Ali cannot accept Nada's email invitation -> 403
        mockMvc.perform(post("/api/invitations/token/{token}/accept", emailToken)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliJwt))
                .andExpect(status().isForbidden());

        // 4. Nada accepts -> joins project as USER and invite becomes ACCEPTED
        mockMvc.perform(post("/api/invitations/token/{token}/accept", emailToken)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + nadaJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.invitation.status").value("ACCEPTED"))
                .andExpect(jsonPath("$.membership.userId").value(2))
                .andExpect(jsonPath("$.membership.projectRole").value("USER"));

        // 5. Generate shareable invite link -> Ali joins using it, then Admin cancels link
        MvcResult linkInvRes = mockMvc.perform(post("/api/projects/{id}/invitations/link", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateLinkInvitationRequest(ProjectRole.USER, 3))))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.type").value("LINK"))
                .andReturn();

        JsonNode linkJson = objectMapper.readTree(linkInvRes.getResponse().getContentAsString());
        Long linkId = linkJson.get("id").asLong();
        String linkToken = linkJson.get("invitationToken").asText();

        // Preview link
        mockMvc.perform(get("/api/invitations/token/{token}", linkToken)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectName").value("Invitation Test Project"));

        // Ali accepts link
        mockMvc.perform(post("/api/invitations/token/{token}/accept", linkToken)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.membership.userId").value(3));

        // Admin cancels invite link -> further accept fails with 409
        mockMvc.perform(delete("/api/projects/{id}/invitations/{invId}", projectId, linkId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt))
                .andExpect(status().isNoContent());

        String fourthUserJwt = jwtService.generateToken(4L, "hafsa@team.com", "USER", 3600_000L);
        mockMvc.perform(post("/api/invitations/token/{token}/accept", linkToken)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + fourthUserJwt))
                .andExpect(status().isConflict());
    }

    @Test
    void techStacks_internalApisDashboardStatsAndOpenApiDocs() throws Exception {
        // 1. Seeded catalog exists & custom creation works (with duplicate guard)
        mockMvc.perform(get("/api/tech-stacks")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()", greaterThanOrEqualTo(20)));

        MvcResult customStackRes = mockMvc.perform(post("/api/tech-stacks")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateTechStackRequest("GraphQL", TechCategory.FRAMEWORK))))
                .andExpect(status().isCreated())
                .andReturn();
        Long graphqlId = objectMapper.readTree(customStackRes.getResponse().getContentAsString()).get("id").asLong();

        mockMvc.perform(post("/api/tech-stacks")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateTechStackRequest("graphql", TechCategory.FRAMEWORK))))
                .andExpect(status().isConflict());

        // 2. Attach & verify stack on project
        Long projectId = createProjectAs(rabieJwt, "Analytics Hub", ProjectStatus.IN_PROGRESS);
        mockMvc.perform(post("/api/projects/{id}/tech-stacks/{stackId}", projectId, graphqlId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("GraphQL"));

        // 3. Inter-service internal endpoints (no JWT required)
        mockMvc.perform(get("/api/internal/projects/{id}/exists", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.exists").value(true));

        mockMvc.perform(get("/api/internal/projects/{id}/members/{userId}/access", projectId, 1L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectExists").value(true))
                .andExpect(jsonPath("$.member").value(true))
                .andExpect(jsonPath("$.admin").value(true))
                .andExpect(jsonPath("$.role").value("ADMIN"));

        mockMvc.perform(get("/api/internal/projects/{id}/members/{userId}/access", projectId, 2L))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectExists").value(true))
                .andExpect(jsonPath("$.member").value(false))
                .andExpect(jsonPath("$.admin").value(false));

        mockMvc.perform(get("/api/internal/projects/{id}/member-ids", projectId))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", contains(1)));

        // 4. Dashboard stats & summary
        mockMvc.perform(get("/api/projects/stats")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.totalProjects").value(1))
                .andExpect(jsonPath("$.inProgressCount").value(1))
                .andExpect(jsonPath("$.adminProjectsCount").value(1))
                .andExpect(jsonPath("$.techStackUsage.GraphQL").value(1));

        mockMvc.perform(get("/api/projects/{id}/summary", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.memberCount").value(1))
                .andExpect(jsonPath("$.adminCount").value(1));

        // 5. OpenAPI / Swagger schema renders cleanly
        mockMvc.perform(get("/v3/api-docs"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.info.title").value("Project Service API"));
    }

    @Test
    void memberRolePromotionLeaveAndEmailRejectionFlow() throws Exception {
        Long projectId = createProjectAs(rabieJwt, "Team Workflow Project", ProjectStatus.PLANNING);

        // Send email invite to Ali and Ali rejects it
        MvcResult invRes = mockMvc.perform(post("/api/projects/{id}/invitations/email", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new CreateEmailInvitationRequest("ali@team.com", ProjectRole.USER, 5))))
                .andExpect(status().isCreated())
                .andReturn();
        String aliToken = objectMapper.readTree(invRes.getResponse().getContentAsString()).get("invitationToken").asText();

        mockMvc.perform(post("/api/invitations/token/{token}/reject", aliToken)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + nadaJwt))
                .andExpect(status().isForbidden());

        mockMvc.perform(post("/api/invitations/token/{token}/reject", aliToken)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"));

        // Rejected invite cannot be accepted afterward
        mockMvc.perform(post("/api/invitations/token/{token}/accept", aliToken)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + aliJwt))
                .andExpect(status().isConflict());

        // Add Nada as USER -> Rabie cannot leave yet (sole ADMIN) -> promote Nada -> Rabie can leave!
        mockMvc.perform(post("/api/projects/{id}/members", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new AddMemberRequest(2L, "nada@team.com", ProjectRole.USER))))
                .andExpect(status().isCreated());

        mockMvc.perform(post("/api/projects/{id}/members/leave", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt))
                .andExpect(status().isConflict());

        mockMvc.perform(patch("/api/projects/{id}/members/{userId}/role", projectId, 2L)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new UpdateMemberRoleRequest(ProjectRole.ADMIN))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.projectRole").value("ADMIN"));

        mockMvc.perform(post("/api/projects/{id}/members/leave", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + rabieJwt))
                .andExpect(status().isNoContent());

        // Nada is now sole remaining ADMIN and primary adminId
        mockMvc.perform(get("/api/projects/{id}", projectId)
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + nadaJwt))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.adminId").value(2))
                .andExpect(jsonPath("$.memberCount").value(1));
    }

    private Long createProjectAs(String jwt, String name, ProjectStatus status) throws Exception {
        var req = new CreateProjectRequest(name, "Test description", status, null, null, null);
        MvcResult result = mockMvc.perform(post("/api/projects")
                        .header(HttpHeaders.AUTHORIZATION, "Bearer " + jwt)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(req)))
                .andExpect(status().isCreated())
                .andReturn();
        return objectMapper.readTree(result.getResponse().getContentAsString()).get("id").asLong();
    }
}
