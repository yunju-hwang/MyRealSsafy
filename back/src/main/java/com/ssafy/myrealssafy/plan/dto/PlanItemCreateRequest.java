package com.ssafy.myrealssafy.plan.dto;

import jakarta.validation.constraints.Digits;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.time.LocalTime;

public record PlanItemCreateRequest(@NotNull @Positive Long attractionId,
                                    @NotNull @Positive Integer visitOrder,
                                    LocalTime startTime, LocalTime endTime,
                                    @Positive Integer stayMinutes,
                                    @PositiveOrZero @Digits(integer = 13, fraction = 2) BigDecimal estimatedCost,
                                    @Size(max = 16000) String memo,
                                    @NotNull @PositiveOrZero Integer expectedVersion) {}
