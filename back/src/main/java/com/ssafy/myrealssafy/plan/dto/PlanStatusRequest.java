package com.ssafy.myrealssafy.plan.dto;

import com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

public record PlanStatusRequest(@NotNull Status status, @NotNull @PositiveOrZero Integer expectedVersion) {}
