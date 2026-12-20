package com.locaflix.server.dto;

import jakarta.validation.constraints.NotBlank;

public record DevicePollRequest(@NotBlank String deviceCode) {}
