package com.team.collaboration.controller;

import com.team.collaboration.dto.*;
import com.team.collaboration.security.ChatActor;
import com.team.collaboration.service.ConversationService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/collaboration")
public class ConversationController {
    private final ConversationService conversations;

    public ConversationController(ConversationService conversations) {
        this.conversations = conversations;
    }

    @GetMapping("/conversations")
    public SliceResponse<ConversationResponse> personal(@RequestAttribute ChatActor actor,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "30") int size) {
        return conversations.personal(actor, page, size);
    }

    @GetMapping("/projects/{projectId}/channels")
    public SliceResponse<ConversationResponse> channels(@RequestAttribute ChatActor actor, @PathVariable String projectId,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "30") int size) {
        return conversations.channels(actor, projectId, page, size);
    }

    @PutMapping("/projects/{projectId}/general")
    public ConversationResponse general(@RequestAttribute ChatActor actor, @PathVariable String projectId) {
        return conversations.general(actor, projectId);
    }

    @PostMapping("/channels")
    @ResponseStatus(HttpStatus.CREATED)
    public ConversationResponse createChannel(@RequestAttribute ChatActor actor,
            @Valid @RequestBody CreateProjectConversationRequest request) {
        return conversations.createChannel(actor, request);
    }

    @PostMapping("/groups")
    @ResponseStatus(HttpStatus.CREATED)
    public ConversationResponse createGroup(@RequestAttribute ChatActor actor, @Valid @RequestBody CreateGroupRequest request) {
        return conversations.createGroup(actor, request.title());
    }

    @PutMapping("/direct")
    public ConversationResponse direct(@RequestAttribute ChatActor actor, @Valid @RequestBody DirectRequest request) {
        return conversations.direct(actor, request.otherUserId());
    }
}
