package com.locaflix.server.dto;

import jakarta.validation.constraints.NotBlank;

public record DeviceActivateRequest(@NotBlank String userCode) {}
