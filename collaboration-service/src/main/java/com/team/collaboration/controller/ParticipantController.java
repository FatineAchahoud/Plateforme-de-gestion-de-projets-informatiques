package com.team.collaboration.controller;

import com.team.collaboration.dto.*;
import com.team.collaboration.security.ChatActor;
import com.team.collaboration.service.ParticipantService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.UUID;

@RestController
@RequestMapping("/api/collaboration/conversations/{id}")
public class ParticipantController {
    private final ParticipantService participants;

    public ParticipantController(ParticipantService participants) {
        this.participants = participants;
    }

    @GetMapping("/participants")
    public SliceResponse<ConversationMemberResponse> list(@RequestAttribute ChatActor actor, @PathVariable UUID id,
            @RequestParam(defaultValue = "0") int page, @RequestParam(defaultValue = "30") int size) {
        return participants.list(actor, id, page, size);
    }

    @PostMapping("/participants")
    public ParticipantResponse add(@RequestAttribute ChatActor actor, @PathVariable UUID id,
            @Valid @RequestBody AddParticipantRequest request) {
        return participants.add(actor, id, request.userId());
    }

    @DeleteMapping("/participants/{userId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void remove(@RequestAttribute ChatActor actor, @PathVariable UUID id, @PathVariable String userId) {
        participants.remove(actor, id, userId);
    }

    @PutMapping("/manager/{userId}")
    public ConversationResponse transfer(@RequestAttribute ChatActor actor, @PathVariable UUID id, @PathVariable String userId) {
        return participants.transfer(actor, id, userId);
    }
}
