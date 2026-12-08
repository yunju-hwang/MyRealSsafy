package com.ssafy.myrealssafy.plan.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalDate;

public record PlanCreateRequest(
        @NotBlank @Size(max = 150) String title,
        @NotNull @Positive Long regionId,
        @NotNull LocalDate startDate,
        @NotNull LocalDate endDate,
        @NotNull @Positive Integer travelerCount,
        @PositiveOrZero @Digits(integer = 13, fraction = 2) BigDecimal budget,
        @Size(max = 16000) String description,
        @Size(max = 30) String transportType,
        Boolean isPublic) {}
