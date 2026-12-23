package com.ssafy.myrealssafy.auth.service;

import com.ssafy.myrealssafy.auth.mapper.SignupMapper;
import com.ssafy.myrealssafy.auth.mapper.SocialLoginMapper;
import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.member.service.MemberWithdrawalService;
import java.net.URI;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class SocialLoginTests {
    @Test
    void rejectsNaverIdCopiedIntoSecretBeforeSendingAnAuthorizationRequest() {
        var client = new SocialOAuthClient("", "", "", "naver-example-id", "naver-example-id",
                "http://localhost:8081/api/v1/auth/social/NAVER/callback");

        var error = assertThrows(ApiException.class,
                () -> client.authorize(SocialOAuthClient.Provider.NAVER, "state"));
        assertEquals("SOCIAL_PROVIDER_NOT_CONFIGURED", error.code());
    }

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

    @ParameterizedTest
    @EnumSource(SocialOAuthClient.Provider.class)
    void linkProofIsBoundToInitiatingSessionAndProviderAndConsumedOnce(SocialOAuthClient.Provider provider) {
        var client = mock(SocialOAuthClient.class);
        var accounts = mock(SocialLoginAccounts.class);
        var redis = mock(StringRedisTemplate.class);
        var social = mock(SocialLoginMapper.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        var service = new SocialLoginService(client, accounts, redis, social, mock(MemberWithdrawalService.class), "test");
        var session = new AccessSession(7, "session-a", "USER");
        when(client.authorize(eq(provider), anyString())).thenAnswer(call ->
                URI.create("https://example.com/authorize?state=" + call.getArgument(1)));
        var start = service.authorizeLink(provider.name(), session);
        String state = UriComponentsBuilder.fromUri(start.authorizationUrl()).build().getQueryParams().getFirst("state");
        String stateKey = "test:social:state:" + provider.name() + ":" + state + ":" + start.browserKey();
        when(values.getAndDelete(stateKey)).thenReturn("link:7:session-a", (String) null);
        when(client.exchange(provider, "code", state)).thenReturn(new SocialOAuthClient.Identity("naver-subject", null, false));

        String otherProvider = provider == SocialOAuthClient.Provider.KAKAO ? "NAVER" : "KAKAO";
        assertThrows(ApiException.class, () -> service.callback(otherProvider, state, start.browserKey(), "code", null));
        var callback = service.callback(provider.name(), state, start.browserKey(), "code", null);
        assertNull(callback.refreshToken());
        verifyNoInteractions(accounts);
        String proofKey = "test:social:link:7:session-a:" + callback.linkProof();
        verify(values).set(proofKey, provider.name() + ":naver-subject", SocialLoginService.STATE_TTL);
        when(values.getAndDelete(proofKey)).thenReturn(provider.name() + ":naver-subject", (String) null);
        when(social.findProviders(7)).thenReturn(java.util.List.of("KAKAO", "NAVER"));

        assertThrows(ApiException.class, () -> service.confirmLink(new AccessSession(7, "session-b", "USER"), callback.linkProof()));
        assertThrows(ApiException.class, () -> service.confirmLink(new AccessSession(8, "session-a", "USER"), callback.linkProof()));
        assertEquals(java.util.List.of("KAKAO", "NAVER"), service.confirmLink(session, callback.linkProof()).providers());
        assertThrows(ApiException.class, () -> service.confirmLink(session, callback.linkProof()));
        verify(accounts).link(7, provider.name(), "naver-subject");
        verifyNoMoreInteractions(accounts);
    }

    @Test
    void confirmsLegacyNaverProofDuringDeployment() {
        var redis = mock(StringRedisTemplate.class);
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        var accounts = mock(SocialLoginAccounts.class);
        var service = new SocialLoginService(mock(SocialOAuthClient.class), accounts, redis,
                mock(SocialLoginMapper.class), mock(MemberWithdrawalService.class), "test");
        String proof = "a".repeat(32);
        when(values.getAndDelete("test:social:link:7:session-a:" + proof)).thenReturn("legacy-subject");
        service.confirmLink(new AccessSession(7, "session-a", "USER"), proof);
        verify(accounts).link(7, "NAVER", "legacy-subject");
    }

    @ParameterizedTest
    @EnumSource(SocialOAuthClient.Provider.class)
    void linkingRejectsTakenAccountsAndDoesNotReplaceExistingConnection(SocialOAuthClient.Provider provider) {
        var social = mock(SocialLoginMapper.class);
        var signup = mock(SignupMapper.class);
        var tokens = mock(LoginTokenService.class);
        var accounts = new SocialLoginAccounts(social, signup, tokens);
        when(social.lockActiveMemberForLink(7)).thenReturn(7L);
        when(social.findMemberId(provider.name(), "taken")).thenReturn(8L);
        assertEquals("SOCIAL_LINK_CONFLICT", assertThrows(ApiException.class,
                () -> accounts.link(7, provider.name(), "taken")).code());
        when(social.findSubject(7, provider.name())).thenReturn("existing");
        assertEquals("SOCIAL_LINK_CONFLICT", assertThrows(ApiException.class,
                () -> accounts.link(7, provider.name(), "replacement")).code());
        accounts.link(7, provider.name(), "existing");
        verify(social, never()).insertAccount(anyLong(), anyString(), anyString());
        verifyNoInteractions(signup, tokens);
    }

    @Test
    void connectedNaverAndKakaoSubjectsLogInToTheSameExistingMember() {
        var social = mock(SocialLoginMapper.class);
        var signup = mock(SignupMapper.class);
        var tokens = mock(LoginTokenService.class);
        when(social.lockActiveMemberForLink(7)).thenReturn(7L);
        when(social.insertAccount(7, "NAVER", "naver-subject")).thenReturn(1);
        when(social.lockMember(7)).thenReturn(new SocialLoginMapper.Member(7, "여행자", "USER", "ACTIVE"));
        var accounts = new SocialLoginAccounts(social, signup, tokens);
        when(social.findMemberId("NAVER", "taken")).thenReturn(8L);
        when(social.findMemberId("NAVER", "naver-subject")).thenReturn((Long) null);
        assertEquals("SOCIAL_LINK_CONFLICT", assertThrows(ApiException.class, () -> accounts.link(7, "NAVER", "taken")).code());
        accounts.link(7, "NAVER", "naver-subject");
        when(social.findMemberId("KAKAO", "kakao-subject")).thenReturn(7L);
        when(social.findMemberId("NAVER", "naver-subject")).thenReturn(7L);
        when(tokens.issue(7, "USER")).thenReturn(new LoginTokenService.Tokens("access", "refresh"));

        assertEquals("refresh", accounts.login("KAKAO", new SocialOAuthClient.Identity("kakao-subject", null, false), false));
        assertEquals("refresh", accounts.login("NAVER", new SocialOAuthClient.Identity("naver-subject", null, false), false));
        verify(tokens, times(2)).issue(7, "USER");
        verifyNoInteractions(signup);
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
