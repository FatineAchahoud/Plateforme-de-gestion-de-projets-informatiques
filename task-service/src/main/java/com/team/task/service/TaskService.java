package com.team.task.service;

import com.team.task.dto.*;
import com.team.task.entity.*;
import com.team.task.exception.InvalidTaskOperationException;
import com.team.task.exception.TaskNotFoundException;
import com.team.task.repository.TaskHistoryRepository;
import com.team.task.repository.TaskRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.*;

@Service
@RequiredArgsConstructor
public class TaskService {

    private final TaskRepository taskRepository;
    private final TaskHistoryRepository historyRepository;
    private final ProjectMembershipService access;

    // ---------- CRUD ----------

    @Transactional
    public TaskResponse create(TaskCreateRequest request, Long userId) {
        access.assertMember(request.projectId(), userId);
        Task task = Task.builder()
                .title(request.title())
                .description(request.description())
                .priority(request.priority())
                .type(request.type())
                .projectId(request.projectId())
                .assigneeId(request.assigneeId())
                .createdBy(userId)
                .dueDate(request.dueDate())
                .build();
        Task saved = taskRepository.save(task);
        recordChange(saved, "creation", null, saved.getTitle(), userId);
        return TaskResponse.from(saved);
    }

    @Transactional(readOnly = true)
    public TaskResponse getById(Long id, Long userId) {
        return TaskResponse.from(findAuthorized(id, userId));
    }

    @Transactional(readOnly = true)
    public List<TaskResponse> list(Long projectId, TaskStatus status, Long assigneeId,
                                   TaskPriority priority, Long userId) {
        access.assertMember(projectId, userId);
        List<Specification<Task>> specs = new ArrayList<>();
        specs.add((root, query, cb) -> cb.equal(root.get("projectId"), projectId));
        if (status != null) {
            specs.add((root, query, cb) -> cb.equal(root.get("status"), status));
        }
        if (assigneeId != null) {
            specs.add((root, query, cb) -> cb.equal(root.get("assigneeId"), assigneeId));
        }
        if (priority != null) {
            specs.add((root, query, cb) -> cb.equal(root.get("priority"), priority));
        }
        return taskRepository.findAll(Specification.allOf(specs), Sort.by(Sort.Direction.DESC, "createdAt"))
                .stream().map(TaskResponse::from).toList();
    }

    @Transactional
    public TaskResponse update(Long id, TaskUpdateRequest request, Long userId) {
        Task task = findAuthorized(id, userId);

        recordChange(task, "title", task.getTitle(), request.title(), userId);
        recordChange(task, "description", task.getDescription(), request.description(), userId);
        recordChange(task, "priority", task.getPriority(), request.priority(), userId);
        recordChange(task, "type", task.getType(), request.type(), userId);
        recordChange(task, "dueDate", task.getDueDate(), request.dueDate(), userId);

        task.setTitle(request.title());
        task.setDescription(request.description());
        task.setPriority(request.priority());
        task.setType(request.type());
        task.setDueDate(request.dueDate());
        return TaskResponse.from(taskRepository.save(task));
    }

    @Transactional
    public void delete(Long id, Long userId) {
        Task task = findAuthorized(id, userId);
        historyRepository.deleteByTaskId(id);
        taskRepository.delete(task);
    }

    // ---------- Kanban ----------

    @Transactional
    public TaskResponse changeStatus(Long id, TaskStatus newStatus, Long userId) {
        Task task = findAuthorized(id, userId);
        if (task.getStatus() == newStatus) {
            throw new InvalidTaskOperationException("La tâche est déjà au statut " + newStatus);
        }
        recordChange(task, "status", task.getStatus(), newStatus, userId);
        task.setStatus(newStatus);
        return TaskResponse.from(taskRepository.save(task));
    }

    @Transactional
    public TaskResponse assign(Long id, Long assigneeId, Long userId) {
        Task task = findAuthorized(id, userId);
        recordChange(task, "assigneeId", task.getAssigneeId(), assigneeId, userId);
        task.setAssigneeId(assigneeId);
        return TaskResponse.from(taskRepository.save(task));
    }

    @Transactional
    public TaskResponse selfAssign(Long id, Long userId) {
        Task task = findAuthorized(id, userId);
        if (task.getAssigneeId() != null && !task.getAssigneeId().equals(userId)) {
            throw new InvalidTaskOperationException(
                    "La tâche est déjà affectée à l'utilisateur " + task.getAssigneeId());
        }
        recordChange(task, "assigneeId", task.getAssigneeId(), userId, userId);
        task.setAssigneeId(userId);
        return TaskResponse.from(taskRepository.save(task));
    }

    @Transactional(readOnly = true)
    public BoardResponse getBoard(Long projectId, Long userId) {
        access.assertMember(projectId, userId);
        Map<TaskStatus, List<TaskResponse>> columns = new EnumMap<>(TaskStatus.class);
        for (TaskStatus status : TaskStatus.values()) {
            columns.put(status, new ArrayList<>());
        }
        taskRepository.findByProjectId(projectId)
                .forEach(t -> columns.get(t.getStatus()).add(TaskResponse.from(t)));
        return new BoardResponse(projectId, columns);
    }

    // ---------- Historique ----------

    @Transactional(readOnly = true)
    public List<TaskHistoryResponse> getHistory(Long id, Long userId) {
        findAuthorized(id, userId);
        return historyRepository.findByTaskIdOrderByChangedAtDesc(id)
                .stream().map(TaskHistoryResponse::from).toList();
    }

    // ---------- Méthodes internes ----------

    /** Charge la tâche, puis vérifie que l'utilisateur est membre de son projet. */
    private Task findAuthorized(Long id, Long userId) {
        Task task = taskRepository.findById(id)
                .orElseThrow(() -> new TaskNotFoundException(id));
        access.assertMember(task.getProjectId(), userId);
        return task;
    }

    private void recordChange(Task task, String field, Object oldValue, Object newValue, Long userId) {
        String oldStr = oldValue == null ? null : oldValue.toString();
        String newStr = newValue == null ? null : newValue.toString();
        if (Objects.equals(oldStr, newStr)) {
            return;
        }
        historyRepository.save(TaskHistory.builder()
                .task(task)
                .fieldName(field)
                .oldValue(truncate(oldStr))
                .newValue(truncate(newStr))
                .changedBy(userId)
                .build());
    }

    private String truncate(String value) {
        if (value == null || value.length() <= 255) {
            return value;
        }
        return value.substring(0, 252) + "...";
    }
}