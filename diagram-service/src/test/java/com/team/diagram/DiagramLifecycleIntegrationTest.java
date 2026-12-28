package com.team.diagram;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import java.util.Map;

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
import com.team.diagram.client.ProjectServiceClient;
import com.team.diagram.dto.ProjectAccess;
import com.team.diagram.exception.DiagramException;
import com.team.diagram.repository.DiagramRepository;
import com.team.diagram.security.CurrentUser;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
class DiagramLifecycleIntegrationTest {

    private static final long PROJECT = 7L;
    private static final long MEMBER = 2L;
    private static final long OTHER_MEMBER = 3L;
    private static final long ADMIN = 1L;
    private static final long STRANGER = 9L;

    @Autowired
    private MockMvc mvc;

    @Autowired
    private ObjectMapper json;

    @Autowired
    private DiagramRepository repository;

    @MockitoBean
    private ProjectServiceClient projectClient;

    @BeforeEach
    void setUp() {
        repository.deleteAll();
        when(projectClient.getProject(any(CurrentUser.class), eq(PROJECT))).thenAnswer(invocation -> {
            CurrentUser user = invocation.getArgument(0);
            if (user.userId() == ADMIN) {
                return new ProjectAccess(PROJECT, "Projet", "ADMIN");
            }
            if (user.userId() == MEMBER || user.userId() == OTHER_MEMBER) {
                return new ProjectAccess(PROJECT, "Projet", "USER");
            }
            throw new DiagramException(HttpStatus.FORBIDDEN, "Tu n'es pas membre de ce projet");
        });
    }

    @Test
    void savingUnderAProjectSendsTheDiagramForReview() throws Exception {
        JsonNode created = create(MEMBER, "Classes du domaine");
        assertEquals("PENDING", created.get("status").asText());
        assertTrue(created.get("canEdit").asBoolean());
        long id = created.get("id").asLong();

        mvc.perform(get("/api/diagrams/mine").header("X-User-Id", MEMBER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].name").value("Classes du domaine"))
                .andExpect(jsonPath("$[0].status").value("PENDING"));

        mvc.perform(get("/api/diagrams/mine").header("X-User-Id", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(0));

        JsonNode edited = update(MEMBER, id, created.get("version").asLong(), "{\"kind\":\"CLASS\",\"elements\":[]}");
        assertEquals("PENDING", edited.get("status").asText());

        mvc.perform(put("/api/diagrams/{id}", id).header("X-User-Id", MEMBER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(created.get("version").asLong(), "{}")))
                .andExpect(status().isConflict());

        mvc.perform(post("/api/diagrams/{id}/approve", id).header("X-User-Id", MEMBER))
                .andExpect(status().isForbidden());

        mvc.perform(post("/api/diagrams/{id}/approve", id).header("X-User-Id", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.canEdit").value(false));

        mvc.perform(put("/api/diagrams/{id}", id).header("X-User-Id", MEMBER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(edited.get("version").asLong() + 1, "{}")))
                .andExpect(status().isConflict());
    }

    @Test
    void correctingARejectedDiagramSendsItBackForReview() throws Exception {
        JsonNode created = create(MEMBER, "Séquence de connexion");
        long id = created.get("id").asLong();

        MvcResult rejected = mvc.perform(post("/api/diagrams/{id}/reject", id).header("X-User-Id", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Il manque le message de retour\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("Il manque le message de retour"))
                .andReturn();
        long version = json.readTree(rejected.getResponse().getContentAsString()).get("version").asLong();

        JsonNode corrected = update(MEMBER, id, version, "{\"kind\":\"SEQUENCE\"}");
        assertEquals("PENDING", corrected.get("status").asText());
        assertTrue(corrected.get("rejectionReason").isNull());
    }

    @Test
    void onlyTheAuthorCanEditAndAdminReviewsTheVersionActuallySeen() throws Exception {
        JsonNode created = create(MEMBER, "Flux de validation");
        long id = created.get("id").asLong();
        long initialVersion = created.get("version").asLong();

        mvc.perform(get("/api/diagrams/{id}", id).header("X-User-Id", OTHER_MEMBER))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.canEdit").value(false));
        mvc.perform(put("/api/diagrams/{id}", id).header("X-User-Id", OTHER_MEMBER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(initialVersion, "{}")))
                .andExpect(status().isConflict());

        JsonNode edited = update(MEMBER, id, initialVersion, "{\"kind\":\"CLASS\"}");
        mvc.perform(post("/api/diagrams/{id}/approve", id)
                        .param("version", String.valueOf(initialVersion))
                        .header("X-User-Id", ADMIN))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/diagrams/{id}/reject", id)
                        .param("version", String.valueOf(initialVersion))
                        .header("X-User-Id", ADMIN)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"reason\":\"Version ancienne\"}"))
                .andExpect(status().isConflict());
        mvc.perform(post("/api/diagrams/{id}/approve", id)
                        .param("version", edited.get("version").asText())
                        .header("X-User-Id", ADMIN))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"));
    }

    @Test
    void strangersAndInvalidContentAreRefused() throws Exception {
        mvc.perform(post("/api/projects/{p}/diagrams", PROJECT).header("X-User-Id", STRANGER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"kind\":\"CLASS\"}"))
                .andExpect(status().isForbidden());

        mvc.perform(get("/api/diagrams/mine"))
                .andExpect(status().isUnauthorized());

        mvc.perform(post("/api/projects/{p}/diagrams", PROJECT).header("X-User-Id", MEMBER)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"X\",\"kind\":\"CLASS\",\"content\":\"pas du json\"}"))
                .andExpect(status().isBadRequest());

        JsonNode created = create(ADMIN, "Diagramme admin");
        mvc.perform(delete("/api/diagrams/{id}", created.get("id").asLong()).header("X-User-Id", MEMBER))
                .andExpect(status().isForbidden());
        mvc.perform(delete("/api/diagrams/{id}", created.get("id").asLong()).header("X-User-Id", ADMIN))
                .andExpect(status().isNoContent());
    }

    private JsonNode create(long user, String name) throws Exception {
        MvcResult result = mvc.perform(post("/api/projects/{p}/diagrams", PROJECT).header("X-User-Id", user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"name\":\"" + name + "\",\"kind\":\"CLASS\"}"))
                .andExpect(status().isCreated())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString());
    }

    private JsonNode update(long user, long id, long version, String content) throws Exception {
        MvcResult result = mvc.perform(put("/api/diagrams/{id}", id).header("X-User-Id", user)
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(body(version, content)))
                .andExpect(status().isOk())
                .andReturn();
        return json.readTree(result.getResponse().getContentAsString());
    }

    private String body(long version, String content) throws Exception {
        return json.writeValueAsString(Map.of("name", "Diagramme", "content", content, "version", version));
    }
}
