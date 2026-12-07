package com.ssafy.myrealssafy.global.config;

import com.ssafy.myrealssafy.auth.service.LoginTokenService;
import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.global.api.ErrorResponse;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.io.IOException;
import java.util.List;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.web.util.matcher.RequestMatcher;
import org.springframework.web.filter.OncePerRequestFilter;
import tools.jackson.databind.json.JsonMapper;

final class AccessTokenFilter extends OncePerRequestFilter {

    private final LoginTokenService tokens;
    private final JsonMapper json;
    private final RequestMatcher publicAuthEndpoints;

    AccessTokenFilter(LoginTokenService tokens, JsonMapper json, RequestMatcher publicAuthEndpoints) {
        this.tokens = tokens;
        this.json = json;
        this.publicAuthEndpoints = publicAuthEndpoints;
    }

    @Override
    protected boolean shouldNotFilter(HttpServletRequest request) {
        return publicAuthEndpoints.matches(request);
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request, HttpServletResponse response, FilterChain chain)
            throws ServletException, IOException {
        String authorization = request.getHeader(HttpHeaders.AUTHORIZATION);
        if (authorization == null || !authorization.regionMatches(true, 0, "Bearer ", 0, 7)) {
            chain.doFilter(request, response);
            return;
        }

        LoginTokenService.AccessSession session;
        try {
            session = tokens.authenticateAccessToken(authorization.substring(7));
        } catch (ApiException exception) {
            response.setStatus(exception.status().value());
            response.setContentType("application/json;charset=UTF-8");
            json.writeValue(response.getOutputStream(),
                    ErrorResponse.of(exception.code(), exception.getMessage(), request.getRequestURI()));
            return;
        }

        // 서명과 활성 세션이 확인된 요청에서만 인증된 회원 정보를 전달한다.
        var authentication = UsernamePasswordAuthenticationToken.authenticated(
                session, null, List.of(new SimpleGrantedAuthority("ROLE_" + session.role())));
        var context = SecurityContextHolder.createEmptyContext();
        context.setAuthentication(authentication);
        SecurityContextHolder.setContext(context);
        chain.doFilter(request, response);
    }
}
