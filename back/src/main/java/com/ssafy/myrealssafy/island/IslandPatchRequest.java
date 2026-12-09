package com.ssafy.myrealssafy.island;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

record IslandPatchRequest(@NotNull @PositiveOrZero Integer expectedVersion, @Size(max = 100) String name,
                          IslandService.Visibility visibility) {}
