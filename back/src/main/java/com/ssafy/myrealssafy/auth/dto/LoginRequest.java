package com.ssafy.myrealssafy.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record LoginRequest(@NotBlank @Pattern(regexp = SignupRequest.LOGIN_ID_PATTERN) String loginId,
                           @NotBlank @Size(min = 8, max = 72) String password) {}
