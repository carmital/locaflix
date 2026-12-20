package com.locaflix.server.dto;

import jakarta.validation.constraints.NotBlank;

public record DeviceCodeRequest(
        @NotBlank String platform,
        @NotBlank String deviceName
) {}
