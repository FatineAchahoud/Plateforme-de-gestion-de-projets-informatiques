package com.team.integration.dto;

public record DeviceFlowStartResponse(
        String userCode,
        String verificationUri,
        int expiresIn,
        int interval) {
}