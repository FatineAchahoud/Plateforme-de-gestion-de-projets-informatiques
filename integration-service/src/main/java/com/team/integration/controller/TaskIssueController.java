package com.team.integration.controller;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.team.integration.dto.CreateIssueRequest;
import com.team.integration.dto.LinkTaskIssueRequest;
import com.team.integration.dto.TaskCommitsResponse;
import com.team.integration.dto.TaskIssueLinkResponse;
import com.team.integration.security.CurrentUserResolver;
import com.team.integration.service.TaskIssueService;

import jakarta.servlet.http.HttpServletRequest;

@RestController
@RequestMapping("/api/integration/projects/{projectId}")
public class TaskIssueController {

    private final TaskIssueService taskIssueService;
    private final CurrentUserResolver currentUserResolver;

    public TaskIssueController(TaskIssueService taskIssueService, CurrentUserResolver currentUserResolver) {
        this.taskIssueService = taskIssueService;
        this.currentUserResolver = currentUserResolver;
    }

    @PostMapping("/tasks/{taskId}/issue")
    @ResponseStatus(HttpStatus.CREATED)
    public TaskIssueLinkResponse create(HttpServletRequest request, @PathVariable Long projectId,
                                        @PathVariable Long taskId, @RequestBody CreateIssueRequest body) {
        return taskIssueService.createIssueForTask(currentUserResolver.resolve(request), projectId, taskId, body);
    }

    @PutMapping("/tasks/{taskId}/issue")
    public TaskIssueLinkResponse link(HttpServletRequest request, @PathVariable Long projectId,
                                      @PathVariable Long taskId, @RequestBody LinkTaskIssueRequest body) {
        return taskIssueService.linkExistingIssue(currentUserResolver.resolve(request), projectId, taskId, body);
    }

    @GetMapping("/tasks/{taskId}/issue")
    public TaskIssueLinkResponse get(HttpServletRequest request, @PathVariable Long projectId,
                                     @PathVariable Long taskId) {
        return taskIssueService.getTaskIssue(currentUserResolver.resolve(request), projectId, taskId);
    }

    @DeleteMapping("/tasks/{taskId}/issue")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void unlink(HttpServletRequest request, @PathVariable Long projectId, @PathVariable Long taskId) {
        taskIssueService.unlink(currentUserResolver.resolve(request), projectId, taskId);
    }

    @GetMapping("/task-issues")
    public List<TaskIssueLinkResponse> list(HttpServletRequest request, @PathVariable Long projectId) {
        return taskIssueService.listForProject(currentUserResolver.resolve(request), projectId);
    }

    @GetMapping("/task-commits")
    public List<TaskCommitsResponse> commits(HttpServletRequest request, @PathVariable Long projectId) {
        return taskIssueService.listTaskCommits(currentUserResolver.resolve(request), projectId);
    }
}