package com.team.collaboration.security;

public record ChatActor(String userId, String authorization) {
    @Override
    public String toString() {
        return "ChatActor[userId=" + userId + "]";
    }
}
