package com.team.issue.controller;

import static org.hamcrest.Matchers.hasSize;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.MvcResult;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import com.team.issue.client.ProjectServiceClient;
import com.team.issue.dto.ProjectAccess;
import com.team.issue.dto.ProjectMember;
import com.team.issue.exception.IssueException;
import com.team.issue.security.CurrentUser;

/*
 * Test d'intégration : vrai serveur Spring, vraie base (H2 en mémoire), vraies requêtes HTTP (MockMvc).
 * Seul project-service est remplacé par une doublure : ce test ne prouve PAS que project-service répond
 * comme prévu, seulement que issue-service applique correctement ce qu'il reçoit.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class IssueApiIntegrationTest {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @MockitoBean
    private ProjectServiceClient projectClient;

    @BeforeEach
    void projectTenWithAdmin1AndUsers2And3() {
        when(projectClient.getProject(any(), anyLong())).thenAnswer(call -> {
            CurrentUser user = call.getArgument(0);
            Long projectId = call.getArgument(1);
            if (projectId != 10L) {
                throw new IssueException(HttpStatus.NOT_FOUND, "Projet introuvable");
            }
            return switch (user.userId().intValue()) {
                case 1 -> new ProjectAccess(10L, "Projet", "ADMIN");
                case 2, 3 -> new ProjectAccess(10L, "Projet", "USER");
                default -> throw new IssueException(HttpStatus.FORBIDDEN, "Tu n'es pas membre de ce projet");
            };
        });
        when(projectClient.getMembers(any(), anyLong())).thenReturn(List.of(
                new ProjectMember(1L, null, "ADMIN"), new ProjectMember(2L, null, "USER"),
                new ProjectMember(3L, null, "USER")));
    }

    @Test
    void fullLifecycleWithPermissionsAndHistory() throws Exception {
        /* 2 (USER) déclare un problème */
        long id = createIssue("2", "Le build Maven échoue");

        /* 2 ne peut pas s'assigner lui-même : 403 au format {"message": ...} */
        mvc.perform(put("/api/issues/" + id + "/assignee").header("X-User-Id", "2")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"assigneeId\":2}"))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.message").exists());

        /* 1 (ADMIN) assigne à 3 */
        mvc.perform(put("/api/issues/" + id + "/assignee").header("X-User-Id", "1")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"assigneeId\":3}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assigneeId").value(3));

        /* 2 n'est pas assigné : il ne peut pas changer le statut */
        mvc.perform(put("/api/issues/" + id + "/status").header("X-User-Id", "2")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isForbidden());

        /* 3 est assigné : il peut */
        mvc.perform(put("/api/issues/" + id + "/status").header("X-User-Id", "3")
                        .contentType(MediaType.APPLICATION_JSON).content("{\"status\":\"IN_PROGRESS\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("IN_PROGRESS"))
                .andExpect(jsonPath("$.canChangeStatus").value(true));

        /* 2 a déclaré le problème, mais il n'est plus OPEN : suppression refusée */
        mvc.perform(delete("/api/issues/" + id).header("X-User-Id", "2"))
                .andExpect(status().isForbidden());

        /* Historique : création, assignation, statut */
        mvc.perform(get("/api/issues/" + id + "/history").header("X-User-Id", "3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(3)))
                .andExpect(jsonPath("$[0].field").value("creation"))
                .andExpect(jsonPath("$[1].field").value("assignee"))
                .andExpect(jsonPath("$[1].newValue").value("3"))
                .andExpect(jsonPath("$[2].field").value("status"))
                .andExpect(jsonPath("$[2].changedBy").value(3));

        /* Filtre par assigné + statistiques */
        mvc.perform(get("/api/issues").param("projectId", "10").param("assigneeId", "3").header("X-User-Id", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$", hasSize(1)));
        mvc.perform(get("/api/issues/stats").param("projectId", "10").header("X-User-Id", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.total").value(1))
                .andExpect(jsonPath("$.byStatus.IN_PROGRESS").value(1));

        /* L'ADMIN supprime */
        mvc.perform(delete("/api/issues/" + id).header("X-User-Id", "1"))
                .andExpect(status().isNoContent());
        mvc.perform(get("/api/issues/" + id).header("X-User-Id", "1"))
                .andExpect(status().isNotFound());
    }

    @Test
    void reporterDeletesHisOpenIssue() throws Exception {
        long id = createIssue("3", "Doublon");
        mvc.perform(delete("/api/issues/" + id).header("X-User-Id", "3"))
                .andExpect(status().isNoContent());
    }

    @Test
    void withoutIdentityGives401() throws Exception {
        mvc.perform(get("/api/issues").param("projectId", "10"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Utilisateur non authentifié"));
    }

    @Test
    void nonMemberGets403() throws Exception {
        mvc.perform(get("/api/issues").param("projectId", "10").header("X-User-Id", "99"))
                .andExpect(status().isForbidden());
    }

    @Test
    void invalidBodyGives400WithFrenchMessage() throws Exception {
        mvc.perform(post("/api/issues").header("X-User-Id", "2").contentType(MediaType.APPLICATION_JSON)
                        .content("{\"projectId\":10,\"title\":\"\",\"category\":\"BUG\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Le titre est obligatoire"));
    }

    @Test
    void projectServiceDownGives502() throws Exception {
        doThrow(new IssueException(HttpStatus.BAD_GATEWAY, "project-service est injoignable"))
                .when(projectClient).getProject(any(), anyLong());
        mvc.perform(get("/api/issues").param("projectId", "10").header("X-User-Id", "1"))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.message").value("project-service est injoignable"));
    }

    private long createIssue(String userId, String title) throws Exception {
        String body = "{\"projectId\":10,\"title\":\"" + title + "\",\"category\":\"BUG\",\"priority\":\"HIGH\"}";
        MvcResult result = mvc.perform(post("/api/issues").header("X-User-Id", userId)
                        .contentType(MediaType.APPLICATION_JSON).content(body))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.status").value("OPEN"))
                .andReturn();
        JsonNode node = json.readTree(result.getResponse().getContentAsString());
        return node.get("id").asLong();
    }
}
