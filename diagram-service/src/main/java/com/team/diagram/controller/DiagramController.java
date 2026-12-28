package com.team.diagram.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import com.team.diagram.dto.CreateDiagramRequest;
import com.team.diagram.dto.DiagramResponse;
import com.team.diagram.dto.DiagramSummaryResponse;
import com.team.diagram.dto.RejectDiagramRequest;
import com.team.diagram.dto.UpdateDiagramRequest;
import com.team.diagram.security.CurrentUserResolver;
import com.team.diagram.service.DiagramService;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;

@RestController
@RequestMapping("/api")
public class DiagramController {

    private final DiagramService service;
    private final CurrentUserResolver userResolver;

    public DiagramController(DiagramService service, CurrentUserResolver userResolver) {
        this.service = service;
        this.userResolver = userResolver;
    }

    @PostMapping("/projects/{projectId}/diagrams")
    public ResponseEntity<DiagramResponse> create(@PathVariable Long projectId,
                                                  @Valid @RequestBody CreateDiagramRequest request,
                                                  HttpServletRequest http) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(service.create(userResolver.resolve(http), projectId, request));
    }

    @GetMapping("/projects/{projectId}/diagrams")
    public List<DiagramSummaryResponse> list(@PathVariable Long projectId, HttpServletRequest http) {
        return service.list(userResolver.resolve(http), projectId);
    }

    @GetMapping("/diagrams/mine")
    public List<DiagramSummaryResponse> mine(HttpServletRequest http) {
        return service.mine(userResolver.resolve(http));
    }

    @GetMapping("/diagrams/{id}")
    public DiagramResponse get(@PathVariable Long id, HttpServletRequest http) {
        return service.get(userResolver.resolve(http), id);
    }

    @PutMapping("/diagrams/{id}")
    public DiagramResponse update(@PathVariable Long id,
                                  @Valid @RequestBody UpdateDiagramRequest request,
                                  HttpServletRequest http) {
        return service.update(userResolver.resolve(http), id, request);
    }

    @PostMapping("/diagrams/{id}/submit")
    public DiagramResponse submit(@PathVariable Long id, HttpServletRequest http) {
        return service.submit(userResolver.resolve(http), id);
    }

    @PostMapping("/diagrams/{id}/approve")
    public DiagramResponse approve(@PathVariable Long id,
                                   @RequestParam(required = false) Long version,
                                   HttpServletRequest http) {
        return service.approve(userResolver.resolve(http), id, version);
    }

    @PostMapping("/diagrams/{id}/reject")
    public DiagramResponse reject(@PathVariable Long id,
                                  @RequestParam(required = false) Long version,
                                  @Valid @RequestBody RejectDiagramRequest request,
                                  HttpServletRequest http) {
        return service.reject(userResolver.resolve(http), id, version, request);
    }

    @PostMapping("/diagrams/{id}/reopen")
    public DiagramResponse reopen(@PathVariable Long id, HttpServletRequest http) {
        return service.reopen(userResolver.resolve(http), id);
    }

    @DeleteMapping("/diagrams/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id, HttpServletRequest http) {
        service.delete(userResolver.resolve(http), id);
        return ResponseEntity.noContent().build();
    }
}
