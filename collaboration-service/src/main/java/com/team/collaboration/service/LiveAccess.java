package com.team.collaboration.service;

import com.team.collaboration.client.TeamServices;
import com.team.collaboration.security.ChatActor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;
import org.springframework.http.HttpStatus;
import java.io.IOException;
import java.util.UUID;

@Service
public class LiveAccess {
    private final ConversationAccess access;
    private final TeamServices team;

    public LiveAccess(ConversationAccess access, TeamServices team) {
        this.access = access;
        this.team = team;
    }

    public void validate(ChatActor actor) {
        var current = team.authenticate(actor.authorization());
        if (!current.userId().equals(actor.userId()))
            throw new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Session invalide");
    }

    @FunctionalInterface
    public interface Delivery { void send() throws IOException; }

    @Transactional(propagation = Propagation.REQUIRES_NEW)
    public void whileAuthorized(ChatActor actor, UUID room, Delivery delivery) throws IOException {
        validate(actor);
        // Serialize local membership changes with the final permission check and delivery.
        access.requireReader(access.load(room, true), actor);
        delivery.send();
    }
}
