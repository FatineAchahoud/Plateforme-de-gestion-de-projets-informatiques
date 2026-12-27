package com.team.desktop.auth;

import java.util.Map;

import com.team.desktop.github.ApiException;

public class ProfileApi {

    private final GatewayApi api;

    public ProfileApi(GatewayApi api) {
        this.api = api;
    }

    public Session.User getProfile() throws ApiException {
        return requireUser(api.get("/api/users/me", Session.User.class));
    }

    public Session.User updateProfile(String firstName, String lastName) throws ApiException {
        return requireUser(api.put("/api/users/me", Map.of(
                "firstName", firstName,
                "lastName", lastName
        ), Session.User.class));
    }

    private Session.User requireUser(Session.User user) throws ApiException {
        if (user == null || user.id() == null || user.firstName() == null || user.lastName() == null
                || user.email() == null || user.role() == null) {
            throw new ApiException(502, "Profil invalide");
        }
        return user;
    }

    public void changePassword(String currentPassword, String newPassword) throws ApiException {
        api.put("/api/users/me/password", Map.of(
                "currentPassword", currentPassword,
                "newPassword", newPassword
        ), Void.class);
    }
}
