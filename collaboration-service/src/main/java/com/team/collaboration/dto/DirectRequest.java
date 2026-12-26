package com.team.collaboration.dto;

import jakarta.validation.constraints.NotBlank;

public record DirectRequest(@NotBlank String otherUserId) {}
