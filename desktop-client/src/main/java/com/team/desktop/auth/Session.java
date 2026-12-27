package com.team.desktop.auth;

public record Session(String token, User user) {

    public record User(Long id, String firstName, String lastName, String email, String role) {
    }

    @Override
    public String toString() {
        return "Session[userId=" + user.id() + "]";
    }
}
