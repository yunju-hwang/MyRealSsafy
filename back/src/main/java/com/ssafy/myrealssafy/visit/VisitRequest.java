package com.ssafy.myrealssafy.visit;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import java.math.BigDecimal;
import java.time.Instant;

public record VisitRequest(@NotNull @Positive Long attractionId, @Positive Long planItemId,
                           @NotNull BigDecimal latitude, @NotNull BigDecimal longitude,
                           @NotNull BigDecimal accuracy, @NotNull Instant measuredAt,
                           @NotNull @Pattern(regexp = "[A-Za-z0-9_-]{8,100}") String requestKey) {}
