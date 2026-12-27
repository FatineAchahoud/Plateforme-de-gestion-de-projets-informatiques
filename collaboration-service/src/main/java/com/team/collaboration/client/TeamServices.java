package com.team.collaboration.client;

import com.team.collaboration.security.ChatActor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.server.ResponseStatusException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.util.List;

@Component
public class TeamServices {
    public record Member(Long userId, String projectRole) {}
    private record User(Long id) {}
    private final RestClient auth;
    private final RestClient projects;

    public TeamServices(RestClient.Builder builder,
                        @Value("${collaboration.auth-url}") String authUrl,
                        @Value("${collaboration.project-url}") String projectUrl) {
        var client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
        var factory = new JdkClientHttpRequestFactory(client);
        factory.setReadTimeout(Duration.ofSeconds(4));
        auth = builder.requestFactory(factory).baseUrl(authUrl).build();
        projects = builder.baseUrl(projectUrl).build();
    }

    public ChatActor authenticate(String authorization) {
        if (authorization == null || !authorization.startsWith("Bearer ")
                || authorization.substring(7).isBlank()) {
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Bearer token requis.");
        }
        try {
            var user = auth.get().uri("/api/users/me").header(HttpHeaders.AUTHORIZATION, authorization)
                    .retrieve().body(User.class);
            if (user == null || user.id() == null || user.id() <= 0) {
                throw unavailable();
            }
            return new ChatActor(user.id().toString(), authorization);
        } catch (RestClientResponseException ex) {
            if (ex.getStatusCode().value() == 401 || ex.getStatusCode().value() == 403) {
                throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session invalide ou expirée.");
            }
            throw unavailable();
        } catch (RestClientException ex) {
            throw unavailable();
        }
    }

    public List<Member> members(String projectId, ChatActor actor) {
        try {
            var members = projects.get().uri("/api/projects/{id}/members", projectId)
                    .header(HttpHeaders.AUTHORIZATION, actor.authorization()).retrieve()
                    .body(new ParameterizedTypeReference<List<Member>>() {});
            if (members == null || members.stream().anyMatch(m -> m == null || m.userId() == null
                    || !("ADMIN".equals(m.projectRole()) || "USER".equals(m.projectRole())))) {
                throw unavailable();
            }
            if (members.stream().noneMatch(m -> m.userId().toString().equals(actor.userId()))) {
                throw new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès au projet refusé.");
            }
            return members;
        } catch (RestClientResponseException ex) {
            throw switch (ex.getStatusCode().value()) {
                case 401 -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session refusée.");
                case 403 -> new ResponseStatusException(HttpStatus.FORBIDDEN, "Accès au projet refusé.");
                case 404 -> new ResponseStatusException(HttpStatus.NOT_FOUND, "Projet introuvable.");
                default -> unavailable();
            };
        } catch (RestClientException ex) {
            throw unavailable();
        }
    }

    private record ProjectRef(Long id) {}
    private record ProjectsPage(List<ProjectRef> items,boolean hasNext) {}
    public String[] projectIds(ChatActor actor) {
        var ids=new java.util.ArrayList<String>();
        try {
            for (int page=0; ;page++) {
                var data=projects.get().uri("/api/projects?page={page}&size=100",page)
                        .header(HttpHeaders.AUTHORIZATION,actor.authorization()).retrieve().body(ProjectsPage.class);
                if (data==null || data.items()==null) throw unavailable();
                data.items().forEach(project -> ids.add(project.id().toString()));
                if (!data.hasNext()) return ids.toArray(String[]::new);
            }
        } catch (RestClientException e) { throw unavailable(); }
    }

    private static ResponseStatusException unavailable() {
        return new ResponseStatusException(HttpStatus.SERVICE_UNAVAILABLE, "Service externe indisponible.");
    }
}
