package com.ssafy.myrealssafy.plan.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record PlanVisibilityRequest(@NotNull Boolean isPublic, @NotNull @PositiveOrZero Integer expectedVersion) {}
