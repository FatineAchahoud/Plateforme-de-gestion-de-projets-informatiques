package com.team.task.dto;

import com.team.task.entity.TaskStatus;

import java.util.List;
import java.util.Map;

public record BoardResponse(
        Long projectId,
        Map<TaskStatus, List<TaskResponse>> columns
) {}