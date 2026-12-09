package com.ssafy.myrealssafy.island;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;
import java.util.List;

record PlacementSaveRequest(@NotNull @PositiveOrZero Integer expectedVersion,
                            @NotNull @Size(max = 1000) List<@NotNull @Valid Item> placements) {
    record Item(@NotNull @Positive Long memberObjectId, @NotNull Integer gridX, @NotNull Integer gridY,
                @NotNull Integer rotation) {}
}
