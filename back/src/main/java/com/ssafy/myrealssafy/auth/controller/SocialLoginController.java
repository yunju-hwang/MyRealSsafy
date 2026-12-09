package com.ssafy.myrealssafy.auth.controller;

import com.ssafy.myrealssafy.auth.service.LoginTokenService;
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
import org.springframework.web.bind.annotation.*;
import org.springframework.web.util.UriComponentsBuilder;

@RestController
@RequestMapping("/api/v1/auth/social/{provider}")
class SocialLoginController {
    private static final String STATE_COOKIE = "socialLoginBrowser";
    private final SocialLoginService service;
    private final boolean secure;
    private final URI successUrl;

    SocialLoginController(SocialLoginService service, @Value("${app.auth.cookie-secure}") boolean secure,
                          @Value("${app.frontend-url}") String frontendUrl) {
        this.service = service;
        this.secure = secure;
        this.successUrl = UriComponentsBuilder.fromUriString(frontendUrl)
                .pathSegment("login").queryParam("social", "success").build().toUri();
    }

    @GetMapping("/authorize")
    ResponseEntity<ApiResponse<AuthorizationResponse>> authorize(@PathVariable("provider") String provider,
            @RequestParam(name = "termsAgreed", defaultValue = "false") boolean termsAgreed) {
        var authorization = service.authorize(provider, termsAgreed);
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .header(HttpHeaders.SET_COOKIE, stateCookie(authorization.browserKey(), SocialLoginService.STATE_TTL).toString())
                .body(ApiResponse.success("소셜 로그인 주소를 발급했습니다.", new AuthorizationResponse(authorization.authorizationUrl())));
    }

    @GetMapping("/callback")
    ResponseEntity<Void> callback(@PathVariable("provider") String provider,
            @CookieValue(name = STATE_COOKIE, required = false) String browser,
            @RequestParam(name = "state", required = false) String state,
            @RequestParam(name = "code", required = false) String code,
            @RequestParam(name = "error", required = false) String error) {
        String refreshToken = service.callback(provider, state, browser, code, error);
        return ResponseEntity.status(HttpStatus.SEE_OTHER).location(successUrl)
                .cacheControl(CacheControl.noStore()).header("Referrer-Policy", "no-referrer")
                .header(HttpHeaders.SET_COOKIE, stateCookie("", Duration.ZERO).toString(),
                        LoginController.refreshCookie(refreshToken, LoginTokenService.REFRESH_TTL, secure).toString())
                .build();
    }

    private ResponseCookie stateCookie(String browserKey, Duration ttl) {
        return ResponseCookie.from(STATE_COOKIE, browserKey).httpOnly(true).secure(secure).sameSite("Lax")
                .path("/api/v1/auth/social").maxAge(ttl).build();
    }

    record AuthorizationResponse(URI authorizationUrl) {}
}
