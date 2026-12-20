package com.locaflix.server.dto;

import jakarta.validation.constraints.NotNull;

public record StreamTokenRequest(@NotNull Long mediaId) {}
