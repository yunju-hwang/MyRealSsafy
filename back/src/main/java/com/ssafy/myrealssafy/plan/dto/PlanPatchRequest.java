package com.ssafy.myrealssafy.plan.dto;

import com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status;
import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record PlanPatchRequest(@NotNull @PositiveOrZero Integer expectedVersion,
                               @Size(max = 150) String title,
                               @Size(max = 16000) String description,
                               LocalDate startDate, LocalDate endDate,
                               @PositiveOrZero @Digits(integer = 13, fraction = 2) BigDecimal budget,
                               Status status, Boolean isPublic) {}
