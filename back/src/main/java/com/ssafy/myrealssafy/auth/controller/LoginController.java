package com.ssafy.myrealssafy.auth.controller;

import com.ssafy.myrealssafy.auth.dto.ChangePasswordRequest;
import com.ssafy.myrealssafy.auth.dto.LoginRequest;
import com.ssafy.myrealssafy.auth.dto.LoginResponse;
import com.ssafy.myrealssafy.auth.service.LoginService;
import com.ssafy.myrealssafy.auth.service.LoginTokenService;
import com.ssafy.myrealssafy.auth.service.PasswordChangeService;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import com.ssafy.myrealssafy.member.service.MemberWithdrawalService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.CookieValue;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class LoginController {

    private final LoginService service;
    private final LoginTokenService tokens;
    private final PasswordChangeService passwords;
    private final MemberWithdrawalService withdrawals;
    private final boolean secureCookie;

    public LoginController(LoginService service, LoginTokenService tokens, PasswordChangeService passwords,
                           MemberWithdrawalService withdrawals,
                           @Value("${app.auth.cookie-secure}") boolean secureCookie) {
        this.service = service;
        this.tokens = tokens;
        this.passwords = passwords;
        this.withdrawals = withdrawals;
        this.secureCookie = secureCookie;
    }

    @PostMapping(path = "/api/v1/auth/login", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<LoginResponse>> login(@Valid @RequestBody LoginRequest request) {
        var result = service.login(request);
        return tokenResponse("로그인 성공", result.response(), result.refreshToken(), LoginTokenService.REFRESH_TTL);
    }

    @PostMapping("/api/v1/auth/refresh")
    public ResponseEntity<ApiResponse<RefreshResponse>> refresh(
            @CookieValue(name = "refreshToken", required = false) String refreshToken) {
        var result = tokens.refresh(refreshToken);
        var response = new RefreshResponse(result.accessToken(), "Bearer", result.accessTtl().toSeconds());
        return tokenResponse("토큰이 재발급되었습니다.", response, result.refreshToken(), result.refreshTtl());
    }

    @PostMapping("/api/v1/auth/logout")
    public ResponseEntity<Void> logout(@AuthenticationPrincipal LoginTokenService.AccessSession session) {
        tokens.revoke(session);
        return expireRefreshCookie();
    }

    @PatchMapping(path = "/api/v1/members/me/password", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> changePassword(@AuthenticationPrincipal LoginTokenService.AccessSession session,
                                               @Valid @RequestBody ChangePasswordRequest request) {
        passwords.change(session.memberId(), request);
        return expireRefreshCookie();
    }

    @DeleteMapping(path = "/api/v1/members/me", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<Void> withdraw(@AuthenticationPrincipal LoginTokenService.AccessSession session,
                                         @Valid @RequestBody WithdrawalRequest request) {
        withdrawals.withdraw(session.memberId(), request.currentPassword());
        return expireRefreshCookie();
    }

    public record WithdrawalRequest(@NotBlank @Size(max = 72) String currentPassword) {}

    private ResponseEntity<Void> expireRefreshCookie() {
        return ResponseEntity.noContent()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, refreshCookie("", Duration.ZERO).toString())
                .build();
    }

    private <T> ResponseEntity<ApiResponse<T>> tokenResponse(String message, T data, String refreshToken, Duration ttl) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, refreshCookie(refreshToken, ttl).toString())
                .body(ApiResponse.success(message, data));
    }

    private ResponseCookie refreshCookie(String refreshToken, Duration ttl) {
        return refreshCookie(refreshToken, ttl, secureCookie);
    }

    static ResponseCookie refreshCookie(String refreshToken, Duration ttl, boolean secureCookie) {
        return ResponseCookie.from("refreshToken", refreshToken)
                .httpOnly(true)
                .secure(secureCookie)
                .sameSite("Lax")
                .path("/api/v1/auth")
                .maxAge(ttl)
                .build();
    }

    public record RefreshResponse(String accessToken, String tokenType, long expiresIn) {}
}
