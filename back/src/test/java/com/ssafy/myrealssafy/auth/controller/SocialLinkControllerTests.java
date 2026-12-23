package com.ssafy.myrealssafy.auth.controller;

import com.ssafy.myrealssafy.auth.service.LoginTokenService;
import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.auth.service.SocialLoginService;
import com.ssafy.myrealssafy.global.config.SecurityConfig;
import jakarta.servlet.http.Cookie;
import java.net.URI;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(controllers = SocialLoginController.class, properties = {
        "app.auth.cookie-secure=true", "app.frontend-url=https://tripbit.example"
})
@Import(SecurityConfig.class)
class SocialLinkControllerTests {
    @Autowired MockMvc mvc;
    @MockitoBean SocialLoginService service;
    @MockitoBean LoginTokenService tokens;

    @ParameterizedTest
    @ValueSource(strings = {"KAKAO", "NAVER"})
    void linkRequiresAuthenticationAndAcceptsBearerWithoutCsrf(String provider) throws Exception {
        String path = "/api/v1/auth/social/" + provider + "/link/authorize";
        mvc.perform(post(path)).andExpect(status().isUnauthorized());
        var session = new AccessSession(7, "session-a", "USER");
        when(tokens.authenticateAccessToken("access")).thenReturn(session);
        when(service.authorizeLink(provider, session)).thenReturn(new SocialLoginService.Authorization(
                URI.create("https://provider.example/authorize"), "a".repeat(32)));
        mvc.perform(post(path).header("Authorization", "Bearer access"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.authorizationUrl").value("https://provider.example/authorize"))
                .andExpect(cookie().httpOnly("socialLoginBrowser", true))
                .andExpect(cookie().secure("socialLoginBrowser", true));
        verify(service).authorizeLink(provider, session);
    }

    @ParameterizedTest
    @ValueSource(strings = {"KAKAO", "NAVER"})
    void callbackCarriesProviderAndHttpOnlyProofWithoutLinkingYet(String provider) throws Exception {
        String proof = "b".repeat(32);
        when(service.callback(provider, "state", "browser", "code", null))
                .thenReturn(new SocialLoginService.Callback(null, null, proof, null));
        mvc.perform(get("/api/v1/auth/social/" + provider + "/callback")
                        .cookie(new Cookie("socialLoginBrowser", "browser"))
                        .param("state", "state").param("code", "code"))
                .andExpect(status().isSeeOther())
                .andExpect(header().string("Location", containsString("provider=" + provider)))
                .andExpect(header().string("Location", containsString("social=link_confirm")))
                .andExpect(cookie().value("socialLinkProof", proof))
                .andExpect(cookie().path("socialLinkProof", "/api/v1/auth/social/link"))
                .andExpect(cookie().httpOnly("socialLinkProof", true))
                .andExpect(cookie().secure("socialLinkProof", true));
        verify(service, never()).confirmLink(any(), any());
    }

    @Test
    void confirmationUsesAuthenticatedSessionAndCookieAndClearsProof() throws Exception {
        mvc.perform(post("/api/v1/auth/social/link")).andExpect(status().isUnauthorized());
        var session = new AccessSession(7, "session-a", "USER");
        when(tokens.authenticateAccessToken("access")).thenReturn(session);
        when(service.confirmLink(session, "proof"))
                .thenReturn(new SocialLoginService.Connections(List.of("KAKAO", "NAVER")));
        mvc.perform(post("/api/v1/auth/social/link").header("Authorization", "Bearer access")
                        .cookie(new Cookie("socialLinkProof", "proof")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.providers[0]").value("KAKAO"))
                .andExpect(cookie().maxAge("socialLinkProof", 0));
        verify(service).confirmLink(session, "proof");
    }
}
