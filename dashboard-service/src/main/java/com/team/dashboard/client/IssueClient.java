package com.team.dashboard.client;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpStatusCodeException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import com.team.dashboard.dto.IssueStatsInfo;
import com.team.dashboard.exception.ServiceUnavailableException;
import com.team.dashboard.security.CurrentUser;

/* issue-service (Hafsa) : GET /api/issues/stats?projectId= ; en cas d'échec -> issuesAvailable: false */
@Component
public class IssueClient {

    private final RestClient restClient;

    public IssueClient(@Value("${dashboard.issue-service.url}") String baseUrl) {
        this.restClient = ClientSupport.restClient(baseUrl);
    }

    public IssueStatsInfo getStats(CurrentUser user, Long projectId) {
        try {
            IssueStatsInfo stats = restClient.get()
                    .uri("/api/issues/stats?projectId={projectId}", projectId)
                    .headers(headers -> ClientSupport.identify(headers, user))
                    .retrieve()
                    .body(IssueStatsInfo.class);
            if (stats == null) {
                throw new ServiceUnavailableException("Réponse vide de issue-service");
            }
            return stats;
        } catch (HttpStatusCodeException e) {
            throw new ServiceUnavailableException("issue-service a répondu " + e.getStatusCode().value()
                    + " : statistiques des problèmes indisponibles");
        } catch (RestClientException e) {
            throw new ServiceUnavailableException("issue-service est injoignable : statistiques des problèmes indisponibles");
        }
    }
}
