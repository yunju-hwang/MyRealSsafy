package com.ssafy.myrealssafy.auth.controller;

import com.ssafy.myrealssafy.auth.service.LoginTokenService;
import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.auth.service.SocialLoginService;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import java.net.URI;
import java.time.Duration;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseCookie;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/auth/social")
class SocialLoginController {
    private static final String STATE_COOKIE = "socialLoginBrowser";
    private static final String PROOF_COOKIE = "socialWithdrawalProof";
    private static final String LINK_COOKIE = "socialLinkProof";
    private static final String LINK_PATH = "/api/v1/auth/social/link";
    private static final String WITHDRAWAL_PATH = "/api/v1/auth/social/withdrawal";
    private final SocialLoginService service;
    private final boolean secure;
    private final URI successUrl;
    private final URI withdrawalUrl;
    private final URI linkUrl;

    SocialLoginController(SocialLoginService service, @Value("${app.auth.cookie-secure}") boolean secure,
                          @Value("${app.frontend-url}") String frontendUrl) {
        this.service = service;
        this.secure = secure;
        this.successUrl = UriComponentsBuilder.fromUriString(frontendUrl)
                .pathSegment("login").queryParam("social", "success").build().toUri();
        this.withdrawalUrl = UriComponentsBuilder.fromUriString(frontendUrl)
                .pathSegment("account").queryParam("social", "withdraw_confirm").build().toUri();
        this.linkUrl = UriComponentsBuilder.fromUriString(frontendUrl).pathSegment("account").build().toUri();
    }

    @GetMapping("/{provider}/authorize")
    ResponseEntity<ApiResponse<AuthorizationResponse>> authorize(@PathVariable("provider") String provider,
            @RequestParam(name = "termsAgreed", defaultValue = "false") boolean termsAgreed) {
        var authorization = service.authorize(provider, termsAgreed);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, stateCookie(authorization.browserKey(), SocialLoginService.STATE_TTL).toString())
                .body(ApiResponse.success("소셜 로그인 주소를 발급했습니다.", new AuthorizationResponse(authorization.authorizationUrl())));
    }

    @PostMapping("/{provider}/withdrawal/authorize")
    ResponseEntity<ApiResponse<AuthorizationResponse>> authorizeWithdrawal(@PathVariable("provider") String provider,
            @AuthenticationPrincipal AccessSession session) {
        var authorization = service.authorizeWithdrawal(provider, session);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, stateCookie(authorization.browserKey(), SocialLoginService.STATE_TTL).toString())
                .body(ApiResponse.success("소셜 탈퇴 확인 주소를 발급했습니다.", new AuthorizationResponse(authorization.authorizationUrl())));
    }

    @DeleteMapping("/withdrawal")
    ResponseEntity<Void> withdraw(@AuthenticationPrincipal AccessSession session,
            @CookieValue(name = PROOF_COOKIE, required = false) String proof) {
        service.confirmWithdrawal(session, proof);
        return ResponseEntity.noContent().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, proofCookie("", Duration.ZERO).toString(),
                        LoginController.refreshCookie("", Duration.ZERO, secure).toString())
                .build();
    }

    @GetMapping("/connections")
    ResponseEntity<ApiResponse<SocialLoginService.Connections>> connections(@AuthenticationPrincipal AccessSession session) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("연결된 소셜 계정 조회 완료", service.connections(session)));
    }

    @PostMapping("/{provider}/link/authorize")
    ResponseEntity<ApiResponse<AuthorizationResponse>> authorizeLink(@PathVariable("provider") String provider,
            @AuthenticationPrincipal AccessSession session) {
        var authorization = service.authorizeLink(provider, session);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, stateCookie(authorization.browserKey(), SocialLoginService.STATE_TTL).toString(),
                        linkCookie("", Duration.ZERO).toString())
                .body(ApiResponse.success("소셜 계정 연결 주소를 발급했습니다.", new AuthorizationResponse(authorization.authorizationUrl())));
    }

    @PostMapping("/link")
    ResponseEntity<ApiResponse<SocialLoginService.Connections>> link(@AuthenticationPrincipal AccessSession session,
            @CookieValue(name = LINK_COOKIE, required = false) String proof) {
        var result = service.confirmLink(session, proof);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, linkCookie("", Duration.ZERO).toString())
                .body(ApiResponse.success("소셜 계정 연결 완료", result));
    }

    @GetMapping("/{provider}/callback")
    ResponseEntity<Void> callback(@PathVariable("provider") String provider,
            @CookieValue(name = STATE_COOKIE, required = false) String browser,
            @RequestParam(name = "state", required = false) String state,
            @RequestParam(name = "code", required = false) String code,
            @RequestParam(name = "error", required = false) String error) {
        var result = service.callback(provider, state, browser, code, error);
        if (result.linkProof() != null || result.linkError() != null) {
            var redirect = UriComponentsBuilder.fromUri(linkUrl).queryParam("provider", provider);
            if (result.linkProof() == null) redirect.queryParam("social", "link_error").queryParam("code", result.linkError());
            else redirect.queryParam("social", "link_confirm");
            return ResponseEntity.status(HttpStatus.SEE_OTHER).location(redirect.build().toUri())
                    .cacheControl(CacheControl.noStore()).header("Referrer-Policy", "no-referrer")
                    .header(HttpHeaders.SET_COOKIE, stateCookie("", Duration.ZERO).toString(),
                            linkCookie(result.linkProof() == null ? "" : result.linkProof(),
                                    result.linkProof() == null ? Duration.ZERO : SocialLoginService.STATE_TTL).toString())
                    .build();
        }
        if (result.withdrawalProof() != null) {
            return ResponseEntity.status(HttpStatus.SEE_OTHER).location(withdrawalUrl)
                    .cacheControl(CacheControl.noStore()).header("Referrer-Policy", "no-referrer")
                    .header(HttpHeaders.SET_COOKIE, stateCookie("", Duration.ZERO).toString(),
                            proofCookie(result.withdrawalProof(), SocialLoginService.STATE_TTL).toString())
                    .build();
        }
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(successUrl)
                .cacheControl(CacheControl.noStore()).header("Referrer-Policy", "no-referrer")
                .header(HttpHeaders.SET_COOKIE, stateCookie("", Duration.ZERO).toString(),
                        LoginController.refreshCookie(result.refreshToken(), LoginTokenService.REFRESH_TTL, secure).toString())
                .build();
    }

    private ResponseCookie stateCookie(String browserKey, Duration ttl) {
        return ResponseCookie.from(STATE_COOKIE, browserKey).httpOnly(true).secure(secure).sameSite("Lax")
                .path("/api/v1/auth/social").maxAge(ttl).build();
    }

    private ResponseCookie proofCookie(String value, Duration ttl) {
        return ResponseCookie.from(PROOF_COOKIE, value).httpOnly(true).secure(secure).sameSite("Lax")
                .path(WITHDRAWAL_PATH).maxAge(ttl).build();
    }

    private ResponseCookie linkCookie(String value, Duration ttl) {
        return ResponseCookie.from(LINK_COOKIE, value).httpOnly(true).secure(secure).sameSite("Lax")
                .path(LINK_PATH).maxAge(ttl).build();
    }

    record AuthorizationResponse(URI authorizationUrl) {}
}
