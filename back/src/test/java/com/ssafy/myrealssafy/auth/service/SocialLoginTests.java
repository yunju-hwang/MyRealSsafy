package com.ssafy.myrealssafy.auth.service;

import com.ssafy.myrealssafy.auth.mapper.SignupMapper;
import com.ssafy.myrealssafy.auth.mapper.SocialLoginMapper;
import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.member.service.MemberWithdrawalService;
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
        var service = new SocialLoginService(client, accounts, redis, mock(SocialLoginMapper.class),
                mock(MemberWithdrawalService.class), "test");
        var authorization = service.authorize("KAKAO", true);
        String state = UriComponentsBuilder.fromUri(authorization.authorizationUrl()).build().getQueryParams().getFirst("state");
        String key = "test:social:state:KAKAO:" + state + ":" + authorization.browserKey();
        verify(values).set(key, "true", SocialLoginService.STATE_TTL);
        var identity = new SocialOAuthClient.Identity("123", "new@example.com", true);
        when(values.getAndDelete(key)).thenReturn("true", (String) null);
        when(client.exchange(provider, "code", state)).thenReturn(identity);
        when(accounts.login("KAKAO", identity, true)).thenReturn("refresh");

        assertThrows(ApiException.class, () -> service.callback("KAKAO", state, "0".repeat(32), "code", null));
        assertEquals("refresh", service.callback("KAKAO", state, authorization.browserKey(), "code", null).refreshToken());
        assertThrows(ApiException.class, () -> service.callback("KAKAO", state, authorization.browserKey(), "code", null));
        verify(accounts).login("KAKAO", identity, true);
        verifyNoMoreInteractions(accounts);
    }

    @Test
    void withdrawalProofIsBoundToTheOriginalSessionAndConsumedOnce() {
        var client = mock(SocialOAuthClient.class);
        var accounts = mock(SocialLoginAccounts.class);
        var redis = mock(StringRedisTemplate.class);
        var social = mock(SocialLoginMapper.class);
        var withdrawals = mock(MemberWithdrawalService.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        var service = new SocialLoginService(client, accounts, redis, social, withdrawals, "test");
        var provider = SocialOAuthClient.Provider.KAKAO;
        when(social.canWithdraw(7, "KAKAO")).thenReturn(true);
        when(client.authorize(eq(provider), anyString(), eq(true))).thenAnswer(call ->
                URI.create("https://example.com/authorize?state=" + call.getArgument(1)));
        var session = new AccessSession(7, "session-a", "USER");
        var start = service.authorizeWithdrawal("KAKAO", session);
        String state = UriComponentsBuilder.fromUri(start.authorizationUrl()).build().getQueryParams().getFirst("state");
        String stateKey = "test:social:state:KAKAO:" + state + ":" + start.browserKey();
        when(values.getAndDelete(stateKey)).thenReturn("withdraw:7:session-a");
        when(client.exchange(provider, "code", state)).thenReturn(new SocialOAuthClient.Identity("123", null, false));
        when(social.findMemberId("KAKAO", "123")).thenReturn(8L, 7L);

        var mismatch = assertThrows(ApiException.class, () -> service.callback("KAKAO", state, start.browserKey(), "code", null));
        assertEquals("SOCIAL_ACCOUNT_MISMATCH", mismatch.code());
        verifyNoInteractions(withdrawals);

        var result = service.callback("KAKAO", state, start.browserKey(), "code", null);
        assertNull(result.refreshToken());
        verifyNoInteractions(withdrawals, accounts);
        String proofKey = "test:social:withdraw:7:session-a:" + result.withdrawalProof();
        verify(values).set(proofKey, "KAKAO:123", SocialLoginService.STATE_TTL);
        when(values.getAndDelete(proofKey)).thenReturn("KAKAO:123", (String) null);

        assertThrows(ApiException.class, () -> service.confirmWithdrawal(new AccessSession(7, "session-b", "USER"), result.withdrawalProof()));
        service.confirmWithdrawal(session, result.withdrawalProof());
        assertThrows(ApiException.class, () -> service.confirmWithdrawal(session, result.withdrawalProof()));
        verify(withdrawals).withdrawSocial(7, "KAKAO", "123");
        verifyNoMoreInteractions(withdrawals);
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
