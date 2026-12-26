package com.team.task.controller;

import com.team.task.dto.*;
import com.team.task.entity.TaskPriority;
import com.team.task.entity.TaskStatus;
import com.team.task.service.TaskService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.net.URI;
import java.util.List;

@RestController
@RequestMapping("/api/tasks")
@RequiredArgsConstructor
public class TaskController {

    private static final String USER_HEADER = "X-User-Id";

    private final TaskService taskService;

    @PostMapping
    public ResponseEntity<TaskResponse> create(@Valid @RequestBody TaskCreateRequest request) {
        TaskResponse created = taskService.create(request);
        return ResponseEntity.created(URI.create("/api/tasks/" + created.id())).body(created);
    }

    @GetMapping
    public List<TaskResponse> list(@RequestParam(required = false) Long projectId,
                                   @RequestParam(required = false) TaskStatus status,
                                   @RequestParam(required = false) Long assigneeId,
                                   @RequestParam(required = false) TaskPriority priority) {
        return taskService.list(projectId, status, assigneeId, priority);
    }

    @GetMapping("/board")
    public BoardResponse board(@RequestParam Long projectId) {
        return taskService.getBoard(projectId);
    }

    @GetMapping("/{id}")
    public TaskResponse getById(@PathVariable Long id) {
        return taskService.getById(id);
    }

    @PutMapping("/{id}")
    public TaskResponse update(@PathVariable Long id,
                               @Valid @RequestBody TaskUpdateRequest request,
                               @RequestHeader(USER_HEADER) Long userId) {
        return taskService.update(id, request, userId);
    }

    @PatchMapping("/{id}/status")
    public TaskResponse changeStatus(@PathVariable Long id,
                                     @Valid @RequestBody TaskStatusRequest request,
                                     @RequestHeader(USER_HEADER) Long userId) {
        return taskService.changeStatus(id, request.status(), userId);
    }

    @PatchMapping("/{id}/assignee")
    public TaskResponse assign(@PathVariable Long id,
                               @RequestBody TaskAssigneeRequest request,
                               @RequestHeader(USER_HEADER) Long userId) {
        return taskService.assign(id, request.assigneeId(), userId);
    }

    @PostMapping("/{id}/self-assign")
    public TaskResponse selfAssign(@PathVariable Long id,
                                   @RequestHeader(USER_HEADER) Long userId) {
        return taskService.selfAssign(id, userId);
    }

    @GetMapping("/{id}/history")
    public List<TaskHistoryResponse> history(@PathVariable Long id) {
        return taskService.getHistory(id);
    }

    @DeleteMapping("/{id}")
    public ResponseEntity<Void> delete(@PathVariable Long id) {
        taskService.delete(id);
        return ResponseEntity.noContent().build();
    }
}