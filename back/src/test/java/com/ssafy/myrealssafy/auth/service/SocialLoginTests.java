package com.ssafy.myrealssafy.auth.service;

import com.ssafy.myrealssafy.auth.mapper.SignupMapper;
import com.ssafy.myrealssafy.auth.mapper.SocialLoginMapper;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.net.URI;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SocialLoginTests {
    @Test
    void existingEmailIsNeverLinkedAutomatically() {
        var social = mock(SocialLoginMapper.class);
        var signup = mock(SignupMapper.class);
        var tokens = mock(LoginTokenService.class);
        when(social.findMemberId("KAKAO", "123")).thenReturn(null);
        when(signup.existsByEmail("existing@example.com")).thenReturn(true);

        var error = assertThrows(ApiException.class, () -> new SocialLoginAccounts(social, signup, tokens)
                .login("KAKAO", new SocialOAuthClient.Identity("123", "existing@example.com", true), true));

        assertEquals("SOCIAL_EMAIL_CONFLICT", error.code());
        verify(social).findMemberId("KAKAO", "123");
        verifyNoMoreInteractions(social);
        verifyNoInteractions(tokens);
    }

    @Test
    void callbackStateIsBoundToBrowserAndConsumedOnlyOnce() {
        var client = mock(SocialOAuthClient.class);
        var accounts = mock(SocialLoginAccounts.class);
        var redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        var provider = SocialOAuthClient.Provider.KAKAO;
        when(client.authorize(eq(provider), anyString())).thenAnswer(call ->
                URI.create("https://example.com/authorize?state=" + call.getArgument(1)));
        var service = new SocialLoginService(client, accounts, redis, "test");
        var authorization = service.authorize("KAKAO", true);
        String state = UriComponentsBuilder.fromUri(authorization.authorizationUrl()).build().getQueryParams().getFirst("state");
        String key = "test:social:state:KAKAO:" + state + ":" + authorization.browserKey();
        verify(values).set(key, "true", SocialLoginService.STATE_TTL);
        var identity = new SocialOAuthClient.Identity("123", "new@example.com", true);
        when(values.getAndDelete(key)).thenReturn("true", (String) null);
        when(client.exchange(provider, "code", state)).thenReturn(identity);
        when(accounts.login("KAKAO", identity, true)).thenReturn("refresh");

        assertThrows(ApiException.class, () -> service.callback("KAKAO", state, "0".repeat(32), "code", null));
        assertEquals("refresh", service.callback("KAKAO", state, authorization.browserKey(), "code", null));
        assertThrows(ApiException.class, () -> service.callback("KAKAO", state, authorization.browserKey(), "code", null));
        verify(accounts).login("KAKAO", identity, true);
        verifyNoMoreInteractions(accounts);
    }

    @Test
    void parsesProviderIdentityWithoutTreatingNaverEmailAsVerified() {
        var json = new JsonMapper();
        var kakao = json.valueToTree(Map.of("id", 123, "kakao_account", Map.of(
                "email", "member@example.com", "is_email_valid", true, "is_email_verified", true)));
        var naver = json.valueToTree(Map.of("response", Map.of("id", "external-id", "email", "member@example.com")));

        assertEquals(new SocialOAuthClient.Identity("123", "member@example.com", true),
                SocialOAuthClient.parse(SocialOAuthClient.Provider.KAKAO, kakao));
        assertEquals(new SocialOAuthClient.Identity("external-id", "member@example.com", false),
                SocialOAuthClient.parse(SocialOAuthClient.Provider.NAVER, naver));
    }
}
