package com.team.integration.dto;

import com.fasterxml.jackson.annotation.JsonProperty;

public record DeviceCodeResponse(      /* Pour des données qui ne changent pas ; elle génère seule les accesseurs */

        @JsonProperty("device_code") String deviceCode,   /* GitHub écrit device_code, Java préfère deviceCode ; cette annotation fait le lien */
        @JsonProperty("user_code") String userCode,
        @JsonProperty("verification_uri") String verificationUri,
        @JsonProperty("expires_in") int expiresIn,
        @JsonProperty("interval") int interval) {
}