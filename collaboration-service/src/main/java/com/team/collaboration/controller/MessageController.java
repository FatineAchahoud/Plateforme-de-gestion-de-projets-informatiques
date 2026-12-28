package com.team.collaboration.controller;

import com.team.collaboration.dto.*;
import com.team.collaboration.security.ChatActor;
import com.team.collaboration.service.MessageService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.time.Instant;
import java.util.UUID;

@RestController
@RequestMapping("/api/collaboration/conversations/{id}/messages")
public class MessageController {
    private final MessageService messages;

    public MessageController(MessageService messages) {
        this.messages = messages;
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    public MessageResponse send(@RequestAttribute ChatActor actor, @PathVariable UUID id,
                               @Valid @RequestBody SendMessageRequest request) {
        return messages.send(actor, id, request.content());
    }

    @GetMapping
    public MessageHistoryResponse history(@RequestAttribute ChatActor actor, @PathVariable UUID id,
            @RequestParam(defaultValue = "30") int size, @RequestParam(required = false) Instant beforeSentAt,
            @RequestParam(required = false) UUID beforeId) {
        return messages.history(actor, id, size, beforeSentAt, beforeId);
    }
}
