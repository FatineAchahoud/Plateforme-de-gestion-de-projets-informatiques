package com.team.task.service;

import com.team.task.dto.TaskCreateRequest;
import com.team.task.dto.TaskResponse;
import com.team.task.entity.*;
import com.team.task.exception.ApiException;
import com.team.task.exception.InvalidTaskOperationException;
import com.team.task.exception.TaskNotFoundException;
import com.team.task.repository.TaskHistoryRepository;
import com.team.task.repository.TaskRepository;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.HttpStatus;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class TaskServiceTest {

    @Mock TaskRepository taskRepository;
    @Mock TaskHistoryRepository historyRepository;
    @Mock ProjectMembershipService access;
    @InjectMocks TaskService service;

    private Task task(Long id, TaskStatus status, Long assigneeId) {
        return Task.builder().id(id).title("Titre").priority(TaskPriority.MEDIUM)
                .type(TaskType.BUG).status(status).projectId(1L)
                .assigneeId(assigneeId).createdBy(1L).build();
    }

    @Test
    void create_utilise_l_utilisateur_connecte_comme_createur() {
        when(taskRepository.save(any(Task.class))).thenAnswer(inv -> {
            Task t = inv.getArgument(0);
            t.setId(10L);
            return t;
        });
        TaskCreateRequest request = new TaskCreateRequest(
                "Titre", null, TaskPriority.HIGH, TaskType.BUG, 1L, null, null);

        TaskResponse response = service.create(request, 7L);

        assertEquals(7L, response.createdBy());
        verify(access).assertMember(1L, 7L);
    }

    @Test
    void getById_refuse_un_utilisateur_non_membre() {
        when(taskRepository.findById(5L)).thenReturn(Optional.of(task(5L, TaskStatus.TO_DO, null)));
        doThrow(new ApiException(HttpStatus.FORBIDDEN, "refusé")).when(access).assertMember(1L, 2L);

        ApiException ex = assertThrows(ApiException.class, () -> service.getById(5L, 2L));
        assertEquals(HttpStatus.FORBIDDEN, ex.getStatus());
    }

    @Test
    void getById_leve_une_exception_si_la_tache_n_existe_pas() {
        when(taskRepository.findById(99L)).thenReturn(Optional.empty());

        assertThrows(TaskNotFoundException.class, () -> service.getById(99L, 1L));
    }

    @Test
    void changeStatus_refuse_le_meme_statut() {
        when(taskRepository.findById(5L)).thenReturn(Optional.of(task(5L, TaskStatus.IN_PROGRESS, null)));

        assertThrows(InvalidTaskOperationException.class,
                () -> service.changeStatus(5L, TaskStatus.IN_PROGRESS, 2L));
        verify(taskRepository, never()).save(any());
    }

    @Test
    void selfAssign_refuse_une_tache_deja_prise_par_un_autre() {
        when(taskRepository.findById(5L)).thenReturn(Optional.of(task(5L, TaskStatus.TO_DO, 3L)));

        assertThrows(InvalidTaskOperationException.class, () -> service.selfAssign(5L, 4L));
        verify(taskRepository, never()).save(any());
    }
}
