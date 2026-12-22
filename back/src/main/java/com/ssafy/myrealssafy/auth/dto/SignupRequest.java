package com.ssafy.myrealssafy.auth.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record SignupRequest(
        @NotBlank @Pattern(regexp = LOGIN_ID_PATTERN) String loginId,
        @NotBlank @Size(min = 8, max = 72) String password,
        @NotBlank @Size(max = 72) String passwordConfirm,
        @NotBlank @Email @Size(max = 255) String email,
        @NotBlank @Size(min = 2, max = 30) String nickname,
        @NotNull Boolean termsAgreed,
        @NotBlank @Pattern(regexp = "[a-f0-9]{32}") String emailVerificationCode
) {
    public static final String LOGIN_ID_PATTERN = "[A-Za-z0-9][A-Za-z0-9_-]{3,49}";
    public SignupRequest(String loginId, String password, String passwordConfirm, String email, String nickname,
                         Boolean termsAgreed) {
        this(loginId, password, passwordConfirm, email, nickname, termsAgreed, null);
    }
}
