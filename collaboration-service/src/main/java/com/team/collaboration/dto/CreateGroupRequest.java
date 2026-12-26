package com.team.collaboration.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import org.hibernate.validator.constraints.CodePointLength;

public record CreateGroupRequest(@NotBlank @Pattern(regexp = "[^\\x00]*") @CodePointLength(max = 120) String title) {}
