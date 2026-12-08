package com.ssafy.myrealssafy.plan.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

public record RouteOptimizationRequest(@NotNull @Positive Long dayId, @Size(max = 30) String transportType,
                                       @NotNull @PositiveOrZero Integer expectedVersion) {}
