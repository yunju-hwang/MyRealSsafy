package com.ssafy.myrealssafy.auth.controller;

import com.ssafy.myrealssafy.auth.service.PasswordResetService;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class PasswordResetController {

    private final PasswordResetService passwords;

    public PasswordResetController(PasswordResetService passwords) {
        this.passwords = passwords;
    }

    @PostMapping(path = "/api/v1/auth/password/reset-request", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<Void>> request(@Valid @RequestBody ResetEmailRequest body,
                                                     HttpServletRequest request) {
        passwords.request(body.email(), request.getRemoteAddr());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("등록된 이메일인 경우 비밀번호 재설정 안내가 발송됩니다.", null));
    }

    @PostMapping(path = "/api/v1/auth/password/reset", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> reset(@Valid @RequestBody ResetPasswordRequest request) {
        passwords.reset(request.resetToken(), request.newPassword(), request.passwordConfirm());
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore()).build();
    }

    public record ResetEmailRequest(@NotBlank @Email @Size(max = 255) String email) {}

    public record ResetPasswordRequest(
            @NotBlank @Pattern(regexp = "[A-Za-z0-9_-]{43}") String resetToken,
            @NotBlank @Size(min = 8, max = 72) String newPassword,
            @NotBlank @Size(max = 72) String passwordConfirm
    ) {}
}
