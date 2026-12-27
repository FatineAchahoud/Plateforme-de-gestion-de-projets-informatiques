package com.team.desktop.project;

import java.net.URLEncoder;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.stream.Collectors;

import com.team.desktop.github.ApiException;
import com.team.desktop.github.IntegrationApi;
import com.team.desktop.project.ProjectModels.*;

/*
 * Client REST typé vers project-service (:8082 ou via gateway :8080).
 * Fonctionne indifféremment avec IntegrationApi (mode dev X-User-Id) et GatewayApi (JWT).
 */
public class ProjectApiClient {

    private final IntegrationApi projectApi;
    private final IntegrationApi userApi;

    public ProjectApiClient(IntegrationApi projectApi, IntegrationApi userApi) {
        this.projectApi = projectApi;
        this.userApi = userApi;
    }

    public ProjectApiClient(IntegrationApi projectApi) {
        this(projectApi, null);
    }

    /* ---------- Projets ---------- */

    public ProjectPage listProjects(
            String status,
            String search,
            Long techStackId,
            String role,
            int page,
            int size,
            String sortBy,
            String direction) throws ApiException {

        StringBuilder path = new StringBuilder("/api/projects?page=")
                .append(Math.max(page, 0))
                .append("&size=").append(Math.max(size, 1))
                .append("&sortBy=").append(encode(sortBy == null || sortBy.isBlank() ? "createdAt" : sortBy))
                .append("&direction=").append(encode(direction == null || direction.isBlank() ? "desc" : direction));

        if (status != null && !status.isBlank()) {
            path.append("&status=").append(encode(status));
        }
        if (search != null && !search.isBlank()) {
            path.append("&search=").append(encode(search.trim()));
        }
        if (techStackId != null) {
            path.append("&techStackId=").append(techStackId);
        }
        if (role != null && !role.isBlank()) {
            path.append("&role=").append(encode(role));
        }
        return projectApi.get(path.toString(), ProjectPage.class);
    }

    public ProjectItem getProject(Long projectId) throws ApiException {
        return projectApi.get("/api/projects/" + projectId, ProjectItem.class);
    }

    public ProjectItem createProject(CreateProjectPayload payload) throws ApiException {
        return projectApi.post("/api/projects", payload, ProjectItem.class);
    }

    public ProjectItem updateProject(Long projectId, UpdateProjectPayload payload) throws ApiException {
        return projectApi.put("/api/projects/" + projectId, payload, ProjectItem.class);
    }

    public ProjectItem updateProjectStatus(Long projectId, String status) throws ApiException {
        return projectApi.patch("/api/projects/" + projectId + "/status", new UpdateStatusPayload(status), ProjectItem.class);
    }

    public void deleteProject(Long projectId) throws ApiException {
        projectApi.delete("/api/projects/" + projectId);
    }

    public ProjectStats getMyStats() throws ApiException {
        return projectApi.get("/api/projects/stats", ProjectStats.class);
    }

    /* ---------- Membres & rôles ---------- */

    public List<MemberItem> listMembers(Long projectId) throws ApiException {
        MemberItem[] members = projectApi.get("/api/projects/" + projectId + "/members", MemberItem[].class);
        return members == null ? List.of() : Arrays.asList(members);
    }

    public MemberItem addMember(Long projectId, AddMemberPayload payload) throws ApiException {
        return projectApi.post("/api/projects/" + projectId + "/members", payload, MemberItem.class);
    }

    public MemberItem updateMemberRole(Long projectId, Long userId, String role) throws ApiException {
        return projectApi.patch(
                "/api/projects/" + projectId + "/members/" + userId + "/role",
                new UpdateRolePayload(role),
                MemberItem.class);
    }

    public void removeMember(Long projectId, Long userId) throws ApiException {
        projectApi.delete("/api/projects/" + projectId + "/members/" + userId);
    }

    public void leaveProject(Long projectId) throws ApiException {
        projectApi.post("/api/projects/" + projectId + "/members/leave", null, Void.class);
    }

    /* ---------- Invitations ---------- */

    public InvitationItem sendEmailInvitation(Long projectId, EmailInvitePayload payload) throws ApiException {
        return projectApi.post("/api/projects/" + projectId + "/invitations/email", payload, InvitationItem.class);
    }

    public InvitationItem createLinkInvitation(Long projectId, LinkInvitePayload payload) throws ApiException {
        return projectApi.post("/api/projects/" + projectId + "/invitations/link", payload, InvitationItem.class);
    }

    public List<InvitationItem> listProjectInvitations(Long projectId, String statusFilter) throws ApiException {
        String path = "/api/projects/" + projectId + "/invitations";
        if (statusFilter != null && !statusFilter.isBlank()) {
            path += "?status=" + encode(statusFilter);
        }
        InvitationItem[] items = projectApi.get(path, InvitationItem[].class);
        return items == null ? List.of() : Arrays.asList(items);
    }

    public void cancelInvitation(Long projectId, Long invitationId) throws ApiException {
        projectApi.delete("/api/projects/" + projectId + "/invitations/" + invitationId);
    }

    public List<InvitationItem> listMyInvitations() throws ApiException {
        InvitationItem[] items = projectApi.get("/api/invitations/my", InvitationItem[].class);
        return items == null ? List.of() : Arrays.asList(items);
    }

    public InvitationItem previewInvitation(String rawTokenOrUrl) throws ApiException {
        String token = extractToken(rawTokenOrUrl);
        return projectApi.get("/api/invitations/token/" + encode(token), InvitationItem.class);
    }

    public AcceptInvitationResult acceptInvitation(String rawTokenOrUrl) throws ApiException {
        String token = extractToken(rawTokenOrUrl);
        return projectApi.post("/api/invitations/token/" + encode(token) + "/accept", null, AcceptInvitationResult.class);
    }

    public InvitationItem rejectInvitation(String rawTokenOrUrl) throws ApiException {
        String token = extractToken(rawTokenOrUrl);
        return projectApi.post("/api/invitations/token/" + encode(token) + "/reject", null, InvitationItem.class);
    }

    /* ---------- Stacks technologiques ---------- */

    public List<TechStackItem> listTechStackCatalog(String category, String search) throws ApiException {
        StringBuilder path = new StringBuilder("/api/tech-stacks");
        boolean hasQuery = false;
        if (category != null && !category.isBlank()) {
            path.append("?category=").append(encode(category));
            hasQuery = true;
        }
        if (search != null && !search.isBlank()) {
            path.append(hasQuery ? "&" : "?").append("search=").append(encode(search.trim()));
        }
        TechStackItem[] stacks = projectApi.get(path.toString(), TechStackItem[].class);
        return stacks == null ? List.of() : Arrays.asList(stacks);
    }

    public TechStackItem createTechStack(CreateTechStackPayload payload) throws ApiException {
        return projectApi.post("/api/tech-stacks", payload, TechStackItem.class);
    }

    public List<TechStackItem> listProjectStacks(Long projectId) throws ApiException {
        TechStackItem[] stacks = projectApi.get("/api/projects/" + projectId + "/tech-stacks", TechStackItem[].class);
        return stacks == null ? List.of() : Arrays.asList(stacks);
    }

    public List<TechStackItem> replaceProjectStacks(Long projectId, Set<Long> stackIds) throws ApiException {
        TechStackItem[] stacks = projectApi.put(
                "/api/projects/" + projectId + "/tech-stacks",
                new ReplaceStacksPayload(stackIds),
                TechStackItem[].class);
        return stacks == null ? List.of() : Arrays.asList(stacks);
    }

    public List<TechStackItem> attachTechStack(Long projectId, Long stackId) throws ApiException {
        TechStackItem[] stacks = projectApi.post(
                "/api/projects/" + projectId + "/tech-stacks/" + stackId,
                null,
                TechStackItem[].class);
        return stacks == null ? List.of() : Arrays.asList(stacks);
    }

    public List<TechStackItem> detachTechStack(Long projectId, Long stackId) throws ApiException {
        projectApi.delete("/api/projects/" + projectId + "/tech-stacks/" + stackId);
        return listProjectStacks(projectId);
    }

    /* ---------- Enrichissement optionnel via auth-service (/api/users) ---------- */

    public Map<Long, UserProfile> lookupUsersSafely(List<Long> userIds) {
        if (userApi == null || userIds == null || userIds.isEmpty()) {
            return Map.of();
        }
        String joined = userIds.stream()
                .distinct()
                .map(String::valueOf)
                .collect(Collectors.joining(","));
        try {
            UserProfile[] profiles = userApi.get("/api/users?ids=" + joined, UserProfile[].class);
            if (profiles == null) {
                return Map.of();
            }
            Map<Long, UserProfile> map = new HashMap<>();
            for (UserProfile p : profiles) {
                if (p != null && p.id() != null) {
                    map.put(p.id(), p);
                }
            }
            return map;
        } catch (ApiException ignored) {
            return Map.of();
        }
    }

    public Optional<UserProfile> lookupUserByEmail(String email) {
        if (userApi == null || email == null || email.isBlank()) {
            return Optional.empty();
        }
        try {
            UserProfile profile = userApi.get("/api/users?email=" + encode(email.trim().toLowerCase()), UserProfile.class);
            return Optional.ofNullable(profile);
        } catch (ApiException ignored) {
            return Optional.empty();
        }
    }

    public boolean supportsUserLookup() {
        return userApi != null;
    }

    /* Extrait le token si l'utilisateur colle l'URL complète d'invitation ou directement le token */
    public static String extractToken(String rawInput) {
        if (rawInput == null) {
            return "";
        }
        String trimmed = rawInput.trim();
        while (trimmed.endsWith("/")) {
            trimmed = trimmed.substring(0, trimmed.length() - 1);
        }
        int lastSlash = trimmed.lastIndexOf('/');
        return lastSlash >= 0 ? trimmed.substring(lastSlash + 1).trim() : trimmed;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
