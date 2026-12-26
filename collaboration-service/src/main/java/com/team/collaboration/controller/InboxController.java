package com.team.collaboration.controller;

import com.team.collaboration.dto.*;
import com.team.collaboration.security.ChatActor;
import com.team.collaboration.service.InboxService;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;
import java.util.UUID;

@RestController
@RequestMapping("/api/collaboration")
public class InboxController {
    private final InboxService inbox;
    public InboxController(InboxService inbox) { this.inbox=inbox; }
    @GetMapping("/inbox")
    public InboxService.Summary summary(@RequestAttribute ChatActor actor) { return inbox.summary(actor); }
    @GetMapping("/notifications")
    public SliceResponse<InboxService.Notice> list(@RequestAttribute ChatActor actor,@RequestParam(defaultValue="0") int page,
            @RequestParam(defaultValue="30") int size) { return inbox.list(actor,page,size); }
    @PutMapping("/notifications/{id}/read") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void readOne(@RequestAttribute ChatActor actor,@PathVariable UUID id) { inbox.notificationRead(actor,id); }
    @PutMapping("/notifications/read") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void readAll(@RequestAttribute ChatActor actor) { inbox.notificationRead(actor,null); }
    @PutMapping("/conversations/{room}/read/{message}") @ResponseStatus(HttpStatus.NO_CONTENT)
    public void read(@RequestAttribute ChatActor actor,@PathVariable UUID room,@PathVariable UUID message) { inbox.read(actor,room,message); }
    @GetMapping("/conversations/{room}")
    public ConversationResponse room(@RequestAttribute ChatActor actor,@PathVariable UUID room) { return inbox.room(actor,room); }
}
