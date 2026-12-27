package com.team.desktop.auth;

import java.util.Map;

import com.team.desktop.github.ApiException;

public class AuthApi {

    private final GatewayApi api;

    public AuthApi(String gatewayUrl) {
        api = new GatewayApi(gatewayUrl, null);
    }

    public Session login(String email, String password) throws ApiException {
        return authenticate("/api/auth/login", Map.of("email", email, "password", password));
    }

    public Session register(String firstName, String lastName, String email, String password) throws ApiException {
        return authenticate("/api/auth/register", Map.of(
                "firstName", firstName,
                "lastName", lastName,
                "email", email,
                "password", password
        ));
    }

    private Session authenticate(String path, Map<String, String> body) throws ApiException {
        Session session = api.post(path, body, Session.class);

        if (session == null || session.token() == null || session.token().isBlank()
                || session.user() == null || session.user().id() == null) {
            throw new ApiException(502, "Réponse du serveur invalide");
        }

        return session;
    }
}
