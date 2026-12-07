package com.team.integration.dto;

public record BranchResponse(String name, String lastCommitSha, boolean isProtected) {
}