package com.ssafy.myrealssafy.plan.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import java.util.List;

public record PlanItemOrderRequest(@NotNull @PositiveOrZero Integer expectedVersion,
                                   @NotEmpty List<@NotNull @Valid DayOrder> days) {
    public record DayOrder(@NotNull @Positive Long dayId,
                           @NotEmpty List<@NotNull @Positive Long> itemIds) {}
}
