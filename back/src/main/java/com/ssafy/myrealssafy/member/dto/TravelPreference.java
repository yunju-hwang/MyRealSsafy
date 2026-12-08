package com.ssafy.myrealssafy.member.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record TravelPreference(@NotBlank @Size(max = 30) String type,
                               @NotBlank @Size(max = 100) String value) {}
