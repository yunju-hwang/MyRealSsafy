package com.ssafy.myrealssafy;

import com.ssafy.myrealssafy.attraction.dto.AttractionSearch;
import com.ssafy.myrealssafy.attraction.dto.AttractionSearch.EnvironmentType;
import com.ssafy.myrealssafy.attraction.dto.AttractionSummary;
import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper;
import com.ssafy.myrealssafy.auth.mapper.LoginMapper;
import com.ssafy.myrealssafy.member.dto.MemberProfileResponse;
import com.ssafy.myrealssafy.member.dto.TravelPreference;
import com.ssafy.myrealssafy.member.mapper.MemberPreferenceMapper;
import com.ssafy.myrealssafy.member.mapper.MemberProfileMapper;
import com.ssafy.myrealssafy.member.mapper.MemberWithdrawalMapper;
import com.ssafy.myrealssafy.auth.service.PasswordResetMail;
import com.ssafy.myrealssafy.auth.mapper.LoginMapper.LoginMember;
import com.ssafy.myrealssafy.auth.mapper.SignupMapper;
import java.sql.SQLIntegrityConstraintViolationException;
import jakarta.servlet.http.Cookie;
import java.util.Base64;
import tools.jackson.databind.json.JsonMapper;
import java.util.Map;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentMatchers;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.data.redis.RedisConnectionFailureException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.ValueOperations;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.PlatformTransactionManager;

import static org.hamcrest.Matchers.allOf;
import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.ArgumentMatchers.anyMap;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.options;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.patch;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.redirectedUrl;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "app.auth.jwt-secret=synthetic-test-secret-0123456789abcdef",
        "app.auth.cookie-secure=true",
        "app.auth.redis-key-prefix=myrealssafy:local"
})
@ActiveProfiles("test")
@AutoConfigureMockMvc
class MyrealssafyApplicationTests {

    @Autowired
    private MockMvc mvc;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @MockitoBean
    private SignupMapper signupMapper;

    @MockitoBean
    private PlatformTransactionManager transactionManager;

    @MockitoBean
    private LoginMapper loginMapper;

    @MockitoBean
    private StringRedisTemplate redis;

    private static final String LOGIN_REQUEST = """
            {"loginId":"traveluser","password":"Example1234!"}
            """;

    @Test
    void returnsAccessTokenAndSetsRefreshCookieAfterRedisSave() throws Exception {
        stubActiveLoginMember();
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(), anyList(), anyString(), eq("604800"), anyString()))
                .thenAnswer(call -> {
                    String session = call.getArgument(2);
                    assertTrue(session.matches("(?s).*\"tokenHash\":\"[a-f0-9]{64}\".*"));
                    return 1L;
                });

        mvc.perform(post("/api/v1/auth/login").contentType("application/json").content(LOGIN_REQUEST))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.refreshToken").doesNotExist())
                .andExpect(jsonPath("$.data.expiresIn").value(1800))
                .andExpect(jsonPath("$.data.member.memberId").value(101))
                .andExpect(header().string("Set-Cookie", allOf(containsString("refreshToken="),
                        containsString("HttpOnly"), containsString("Secure"), containsString("SameSite=Lax"))));
    }

    @Test
    void rejectsInvalidLoginWithoutStoringSession() throws Exception {
        stubActiveLoginMember();
        mvc.perform(post("/api/v1/auth/login").contentType("application/json")
                        .content(LOGIN_REQUEST.replace("Example1234!", "Incorrect!")))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_CREDENTIALS"));
        verifyNoInteractions(redis);
    }

    @Test
    void returnsNoTokensWhenRedisCannotSaveSession() throws Exception {
        stubActiveLoginMember();
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(), anyList(), anyString(), anyString(), anyString()))
                .thenThrow(new RedisConnectionFailureException("test"));

        mvc.perform(post("/api/v1/auth/login").contentType("application/json").content(LOGIN_REQUEST))
                .andExpect(status().isServiceUnavailable())
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andExpect(jsonPath("$.code").value("SERVICE_UNAVAILABLE"));
    }

    @Test
    void rotatesRefreshCookieWithoutExtendingSessionExpiry() throws Exception {
        String oldToken = obtainRefreshToken();
        when(loginMapper.findActiveRole(101L)).thenReturn("USER");
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(), anyList(), anyString(), anyString()))
                .thenReturn(1L, 0L);

        var renewed = mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refreshToken", oldToken)))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.accessToken").isNotEmpty())
                .andExpect(jsonPath("$.data.member").doesNotExist())
                .andReturn();
        String newToken = refreshCookieToken(renewed.getResponse().getHeader("Set-Cookie"));
        assertTrue(!oldToken.equals(newToken));
        assertEquals(jwtPayload(oldToken).get("exp"), jwtPayload(newToken).get("exp"));

        mvc.perform(post("/api/v1/auth/refresh").cookie(new Cookie("refreshToken", oldToken)))
                .andExpect(status().isUnauthorized())
                .andExpect(header().doesNotExist("Set-Cookie"))
                .andExpect(jsonPath("$.code").value("REFRESH_TOKEN_REVOKED"));
    }

    @Test
    void rejectsMissingRefreshCookie() throws Exception {
        mvc.perform(post("/api/v1/auth/refresh"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
        verifyNoInteractions(redis);
    }

    @Test
    void rejectsRefreshFromUntrustedOrigin() throws Exception {
        mvc.perform(post("/api/v1/auth/refresh").header("Origin", "https://untrusted.example"))
                .andExpect(status().isForbidden());
        verifyNoInteractions(redis);
    }

    private String obtainRefreshToken() throws Exception {
        stubActiveLoginMember();
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(), anyList(), anyString(), eq("604800"), anyString()))
                .thenReturn(1L);
        var response = mvc.perform(post("/api/v1/auth/login").contentType("application/json").content(LOGIN_REQUEST))
                .andExpect(status().isOk())
                .andReturn();
        return refreshCookieToken(response.getResponse().getHeader("Set-Cookie"));
    }

    private static String refreshCookieToken(String setCookie) {
        return setCookie.substring("refreshToken=".length(), setCookie.indexOf(';'));
    }

    private static tools.jackson.databind.JsonNode jwtPayload(String token) {
        return JsonMapper.builder().build().readTree(Base64.getUrlDecoder().decode(token.split("\\.")[1]));
    }

    @Test
    void logsOutCurrentSessionAndExpiresRefreshCookie() throws Exception {
        stubActiveLoginMember();
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(), anyList(), anyString(), eq("604800"), anyString()))
                .thenReturn(1L);
        String token = mvc.perform(post("/api/v1/auth/login").contentType("application/json").content(LOGIN_REQUEST))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        String accessToken = JsonMapper.builder().build().readTree(token).path("data").path("accessToken").asString();
        String sessionId = jwtPayload(accessToken).path("sid").asString();
        String sessionKey = "myrealssafy:local:auth:refresh:101:" + sessionId;
        when(loginMapper.findActiveRole(101L)).thenReturn("USER");
        when(redis.hasKey(sessionKey)).thenReturn(true, false);

        mvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", allOf(containsString("Max-Age=0"),
                        containsString("Path=/api/v1/auth"))));
        org.mockito.Mockito.verify(redis).execute(ArgumentMatchers.<RedisScript<Long>>any(),
                eq(java.util.List.of(sessionKey, "myrealssafy:local:auth:sessions:101")), eq(sessionId));

        mvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("SESSION_REVOKED"));
    }

    @Test
    void rejectsRefreshTokenAsLogoutBearer() throws Exception {
        String refreshToken = obtainRefreshToken();
        mvc.perform(post("/api/v1/auth/logout").header("Authorization", "Bearer " + refreshToken))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("INVALID_TOKEN"));
    }

    @Test
    void rejectsLogoutWithoutBearer() throws Exception {
        mvc.perform(post("/api/v1/auth/logout"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(redis);
    }

    @Test
    void checksLoginIdAndEmailWithoutAuthentication() throws Exception {
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(), anyList())).thenReturn(1L, 2L);
        when(signupMapper.existsByLoginId("traveluser")).thenReturn(true);

        mvc.perform(get("/api/v1/auth/check-id").param("loginId", "traveluser"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(false));
        mvc.perform(get("/api/v1/auth/check-email").param("email", "available@example.com"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.available").value(true));
    }

    @Test
    void rejectsInvalidAvailabilityParameters() throws Exception {
        mvc.perform(get("/api/v1/auth/check-email").param("email", "invalid"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(get("/api/v1/auth/check-id"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        verifyNoInteractions(redis, signupMapper);
    }

    @Test
    void rateLimitsAvailabilityBeforeQueryingMySql() throws Exception {
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(), anyList())).thenReturn(21L);

        mvc.perform(get("/api/v1/auth/check-id").param("loginId", "traveluser"))
                .andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"));
        verifyNoInteractions(signupMapper);
    }

    @Test
    void changesPasswordAndRevokesAllMemberSessions() throws Exception {
        String accessToken = activeAccessToken();
        when(loginMapper.findActivePasswordHash(101L)).thenReturn(passwordEncoder.encode("Example1234!"));
        when(loginMapper.updatePassword(eq(101L), anyString(), anyString())).thenAnswer(call -> {
            assertTrue(passwordEncoder.matches("Replacement1234!", call.getArgument(2)));
            return 1;
        });
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(),
                eq(java.util.List.of("myrealssafy:local:auth:sessions:101")),
                eq("myrealssafy:local:auth:refresh:101:"))).thenReturn(1L);

        mvc.perform(patch("/api/v1/members/me/password").header("Authorization", "Bearer " + accessToken)
                        .contentType("application/json").content("""
                                {"currentPassword":"Example1234!","newPassword":"Replacement1234!",
                                 "passwordConfirm":"Replacement1234!"}
                                """))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));
        org.mockito.Mockito.verify(redis).execute(ArgumentMatchers.<RedisScript<Long>>any(),
                eq(java.util.List.of("myrealssafy:local:auth:sessions:101")),
                eq("myrealssafy:local:auth:refresh:101:"));
    }

    @Test
    void rejectsWrongCurrentPassword() throws Exception {
        String accessToken = activeAccessToken();
        when(loginMapper.findActivePasswordHash(101L)).thenReturn(passwordEncoder.encode("Example1234!"));

        mvc.perform(patch("/api/v1/members/me/password").header("Authorization", "Bearer " + accessToken)
                        .contentType("application/json").content("""
                                {"currentPassword":"Incorrect!","newPassword":"Replacement1234!",
                                 "passwordConfirm":"Replacement1234!"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CURRENT_PASSWORD"));
        org.mockito.Mockito.verify(loginMapper, org.mockito.Mockito.never())
                .updatePassword(eq(101L), anyString(), anyString());
    }

    private String activeAccessToken() throws Exception {
        stubActiveLoginMember();
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(), anyList(), anyString(), eq("604800"), anyString()))
                .thenReturn(1L);
        var result = mvc.perform(post("/api/v1/auth/login").contentType("application/json").content(LOGIN_REQUEST))
                .andExpect(status().isOk()).andReturn();
        String accessToken = JsonMapper.builder().build().readTree(result.getResponse().getContentAsString())
                .path("data").path("accessToken").asString();
        String sessionId = jwtPayload(accessToken).path("sid").asString();
        when(loginMapper.findActiveRole(101L)).thenReturn("USER");
        when(redis.hasKey("myrealssafy:local:auth:refresh:101:" + sessionId)).thenReturn(true);
        return accessToken;
    }

    @MockitoBean
    private PasswordResetMail resetMail;

    @Test
    void acceptsResetRequestForUnknownEmailWithoutSendingMail() throws Exception {
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(), anyList())).thenReturn(1L);
        mvc.perform(post("/api/v1/auth/password/reset-request").contentType("application/json")
                        .content("""
                                {"email":"unknown@example.com"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("등록된 이메일인 경우 비밀번호 재설정 안내가 발송됩니다."))
                .andExpect(jsonPath("$.data").isEmpty());
        org.mockito.Mockito.verify(resetMail, org.mockito.Mockito.never()).send(anyString(), anyString());
    }

    @Test
    void rejectsMissingResetGrant() throws Exception {
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = org.mockito.Mockito.mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        mvc.perform(post("/api/v1/auth/password/reset").contentType("application/json")
                        .content("""
                                {"resetToken":"AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
                                 "newPassword":"Replacement1234!","passwordConfirm":"Replacement1234!"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_RESET_TOKEN"));
        verifyNoInteractions(loginMapper);
    }

    @Test
    void issuesResetLinkAndConsumesTokenOnlyOnce() throws Exception {
        @SuppressWarnings("unchecked")
        ValueOperations<String, String> values = org.mockito.Mockito.mock(ValueOperations.class);
        when(redis.opsForValue()).thenReturn(values);
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(), anyList())).thenReturn(1L);
        when(values.setIfAbsent(anyString(), eq("1"), eq(java.time.Duration.ofMinutes(1)))).thenReturn(true);
        var stored = new java.util.HashMap<String, String>();
        org.mockito.Mockito.doAnswer(call -> {
            stored.put(call.getArgument(0), call.getArgument(1));
            return null;
        }).when(values).set(anyString(), anyString(), eq(java.time.Duration.ofMinutes(10)));
        when(values.getAndDelete(anyString())).thenAnswer(call -> stored.remove(call.getArgument(0)));
        String oldHash = passwordEncoder.encode("Example1234!");
        when(loginMapper.findResetAccount("member@example.com")).thenReturn(
                new LoginMapper.ResetAccount(101L, "member@example.com", oldHash));
        when(loginMapper.findActivePasswordHash(101L)).thenReturn(oldHash);
        when(loginMapper.updatePassword(eq(101L), eq(oldHash), anyString())).thenAnswer(call -> {
            assertTrue(passwordEncoder.matches("Replacement1234!", call.getArgument(2)));
            return 1;
        });
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(),
                eq(java.util.List.of("myrealssafy:local:auth:sessions:101")),
                eq("myrealssafy:local:auth:refresh:101:"))).thenReturn(1L);

        mvc.perform(post("/api/v1/auth/password/reset-request").contentType("application/json")
                        .content("""
                                {"email":"member@example.com"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.message").value("등록된 이메일인 경우 비밀번호 재설정 안내가 발송됩니다."));
        var token = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(resetMail).send(eq("member@example.com"), token.capture());
        assertTrue(stored.keySet().stream().noneMatch(key -> key.contains(token.getValue())));
        String body = """
                {"resetToken":"%s","newPassword":"Replacement1234!","passwordConfirm":"Replacement1234!"}
                """.formatted(token.getValue());

        mvc.perform(post("/api/v1/auth/password/reset").contentType("application/json").content(body))
                .andExpect(status().isNoContent());
        mvc.perform(post("/api/v1/auth/password/reset").contentType("application/json").content(body))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_RESET_TOKEN"));
    }

    @MockitoBean
    private MemberProfileMapper profileMapper;

    @Test
    void readsOnlyTheAuthenticatedMembersProfile() throws Exception {
        String accessToken = activeAccessToken();
        when(profileMapper.findActiveProfile(101L)).thenReturn(new MemberProfileResponse(
                101L, "traveluser", "traveluser@example.com", "여행자", null, "USER", false));

        mvc.perform(get("/api/v1/members/me").param("memberId", "999")
                        .header("Authorization", "Bearer " + accessToken))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.memberId").value(101))
                .andExpect(jsonPath("$.data.email").value("traveluser@example.com"))
                .andExpect(jsonPath("$.data.passwordHash").doesNotExist())
                .andExpect(jsonPath("$.data.accessToken").doesNotExist());
        org.mockito.Mockito.verify(profileMapper).findActiveProfile(101L);
    }

    @MockitoBean
    private MemberWithdrawalMapper withdrawalMapper;

    @Test
    void withdrawsAuthenticatedMemberAndExpiresRefreshCookie() throws Exception {
        String accessToken = activeAccessToken();
        when(loginMapper.findActivePasswordHash(101L)).thenReturn(passwordEncoder.encode("Example1234!"));
        when(withdrawalMapper.withdraw(eq(101L), anyString(), anyString(), anyString())).thenReturn(1);
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(),
                eq(java.util.List.of("myrealssafy:local:auth:sessions:101")),
                eq("myrealssafy:local:auth:refresh:101:"))).thenReturn(1L);

        mvc.perform(delete("/api/v1/members/me").header("Authorization", "Bearer " + accessToken)
                        .contentType("application/json").content("""
                                {"currentPassword":"Example1234!"}
                                """))
                .andExpect(status().isNoContent())
                .andExpect(header().string("Set-Cookie", containsString("Max-Age=0")));
        org.mockito.Mockito.verify(withdrawalMapper).removeSocialAccounts(101L);
        org.mockito.Mockito.verify(withdrawalMapper).hidePlans(101L);
        org.mockito.Mockito.verify(withdrawalMapper).hideIsland(101L);
        org.mockito.Mockito.verify(withdrawalMapper).hideRecords(101L);
        org.mockito.Mockito.verify(withdrawalMapper).hideHotPlaces(101L);
        org.mockito.Mockito.verify(redis).execute(ArgumentMatchers.<RedisScript<Long>>any(),
                eq(java.util.List.of("myrealssafy:local:auth:sessions:101")),
                eq("myrealssafy:local:auth:refresh:101:"));
    }

    @Test
    void refusesWithdrawalWithIncorrectPassword() throws Exception {
        String accessToken = activeAccessToken();
        when(loginMapper.findActivePasswordHash(101L)).thenReturn(passwordEncoder.encode("Example1234!"));

        mvc.perform(delete("/api/v1/members/me").header("Authorization", "Bearer " + accessToken)
                        .contentType("application/json").content("""
                                {"currentPassword":"Incorrect!"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("INVALID_CURRENT_PASSWORD"));
        verifyNoInteractions(withdrawalMapper);
    }

    @Test
    void updatesOwnNicknameAndClearsProfileImage() throws Exception {
        String token = activeAccessToken();
        when(profileMapper.findActiveProfile(101L)).thenReturn(new MemberProfileResponse(
                101L, "traveluser", "traveluser@example.com", "새닉네임", null, "USER", false));

        mvc.perform(patch("/api/v1/members/me").param("memberId", "999")
                        .header("Authorization", "Bearer " + token).contentType("application/json")
                        .content("""
                                {"nickname":"새닉네임","profileImageUrl":null}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.nickname").value("새닉네임"))
                .andExpect(jsonPath("$.data.profileImageUrl").isEmpty());
        org.mockito.Mockito.verify(profileMapper).updateProfile(101L, "새닉네임", true, null);
    }

    @Test
    void rejectsDuplicateNicknameWithoutUpdatingImage() throws Exception {
        String token = activeAccessToken();
        when(profileMapper.updateProfile(101L, "중복닉네임", false, null))
                .thenThrow(new DuplicateKeyException("nickname"));

        mvc.perform(patch("/api/v1/members/me").header("Authorization", "Bearer " + token)
                        .contentType("application/json").content("""
                                {"nickname":"중복닉네임"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_NICKNAME"));
    }

    @Test
    void rejectsProfileUpdatesWithFieldsOutsideAllowedList() throws Exception {
        String token = activeAccessToken();
        mvc.perform(patch("/api/v1/members/me").header("Authorization", "Bearer " + token)
                        .contentType("application/json").content("""
                                {"nickname":"새닉네임","role":"ADMIN"}
                                """))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        verifyNoInteractions(profileMapper);
    }

    @MockitoBean
    private MemberPreferenceMapper preferencesMapper;

    @Test
    void replacesOwnTravelPreferencesAndPreservesRankCodes() throws Exception {
        String token = activeAccessToken();
        when(preferencesMapper.lockActiveMember(101L)).thenReturn(101L);
        var expected = java.util.List.of(new TravelPreference("PLACE", "SEA"),
                new TravelPreference("PLACE", "CAFE"), new TravelPreference("PRIORITY_2", "REST"),
                new TravelPreference("PRIORITY_1", "FOOD"), new TravelPreference("PRIORITY_3", "PHOTO"));
        when(preferencesMapper.findAll(101L)).thenReturn(expected);

        mvc.perform(put("/api/v1/members/me/preferences").param("memberId", "999")
                        .header("Authorization", "Bearer " + token).contentType("application/json").content("""
                                {"preferences":[{"type":"PLACE","value":"SEA"},{"type":"PLACE","value":"CAFE"},
                                {"type":"PRIORITY_2","value":"REST"},{"type":"PRIORITY_1","value":"FOOD"},
                                {"type":"PRIORITY_3","value":"PHOTO"}]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.preferences[3].type").value("PRIORITY_1"));
        var writes = org.mockito.Mockito.inOrder(preferencesMapper);
        writes.verify(preferencesMapper).lockActiveMember(101L);
        writes.verify(preferencesMapper).deleteAll(101L);
        writes.verify(preferencesMapper).insertAll(101L, expected);

        mvc.perform(get("/api/v1/members/me/preferences").header("Authorization", "Bearer " + token))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.preferences[4].value").value("PHOTO"));
    }

    @Test
    void rejectsInvalidPreferenceSelectionsBeforeAnyWrite() throws Exception {
        String token = activeAccessToken();
        for (String body : java.util.List.of(
                """
                {"preferences":[{"type":"COMPANION","value":"FAMILY"},{"type":"COMPANION","value":"SOLO"}]}
                """,
                """
                {"preferences":[{"type":"PRIORITY_1","value":"FOOD"}]}
                """,
                """
                {"preferences":[{"type":"PLACE","value":"UNSUPPORTED"}]}
                """,
                """
                {"preferences":[{"type":"PRIORITY_1","value":"FOOD"},{"type":"PRIORITY_2","value":"FOOD"},
                {"type":"PRIORITY_3","value":"REST"}]}
                """)) {
            mvc.perform(put("/api/v1/members/me/preferences").header("Authorization", "Bearer " + token)
                            .contentType("application/json").content(body))
                    .andExpect(status().isBadRequest())
                    .andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        }
        verifyNoInteractions(preferencesMapper);
    }

    @Test
    void clearsTravelPreferencesWithEmptyArray() throws Exception {
        String token = activeAccessToken();
        when(preferencesMapper.lockActiveMember(101L)).thenReturn(101L);

        mvc.perform(put("/api/v1/members/me/preferences").header("Authorization", "Bearer " + token)
                        .contentType("application/json").content("""
                                {"preferences":[]}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.preferences").isEmpty());
        org.mockito.Mockito.verify(preferencesMapper).deleteAll(101L);
        org.mockito.Mockito.verify(preferencesMapper, org.mockito.Mockito.never())
                .insertAll(eq(101L), anyList());
    }

    @MockitoBean
    private AttractionCatalogMapper catalogMapper;

    @MockitoBean
    private com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper travelPlans;

    @MockitoBean
    private com.ssafy.myrealssafy.ai.mapper.AiConversationMapper aiConversations;

    @MockitoBean
    private com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper aiSuggestions;

    @Test
    void approvesNewSuggestionAndRejectsAlreadyProcessedOrExpiredSuggestions() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        var date = java.time.LocalDate.of(2026, 12, 20);
        var draft = com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status.DRAFT;
        when(aiSuggestions.lockOwned(101, 701)).thenReturn(
                new com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.DecisionRow(null, null, "CREATE", "PENDING", false, """
                        {"title":"부산 여행","regionId":26,"startDate":"2026-12-20","endDate":"2026-12-20",
                         "travelerCount":2,"days":[{"travelDate":"2026-12-20","items":[{"attractionId":42,"visitOrder":1}]}],
                         "budgetDetail":{"total":26000,"perPerson":13000,"categories":{"식비":10000,"교통":16000},"lines":[
                           {"category":"식비","title":"국밥집","date":"2026-12-20","amount":10000,"source":"GOOD_PRICE","attractionId":42},
                           {"category":"교통","title":"현지 교통비","date":null,"amount":16000,"source":"ESTIMATED","attractionId":null}]}}
                        """),
                new com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.DecisionRow(201L, null, "CREATE", "APPROVED", false, "{}"));
        when(aiSuggestions.lockOwned(101, 702)).thenReturn(
                new com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.DecisionRow(null, null, "CREATE", "PENDING", true, "{}"));
        when(aiSuggestions.lockOwned(101, 703)).thenReturn(
                new com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.DecisionRow(null, null, "CREATE", "PENDING", false, "{}"));
        when(travelPlans.regionExists(26)).thenReturn(true);
        org.mockito.Mockito.doAnswer(invocation -> {
            com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.PlanInsert row = invocation.getArgument(0);
            org.junit.jupiter.api.Assertions.assertFalse(row.getRequest().isPublic());
            row.setPlanId(201L);
            return null;
        }).when(travelPlans).insertPlan(org.mockito.ArgumentMatchers.any());
        when(travelPlans.insertDays(eq(201L), anyList())).thenReturn(1);
        when(travelPlans.findDays(201)).thenReturn(java.util.List.of(
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.DayRow(301, 1, date, null)));
        when(travelPlans.lockPlan(201)).thenReturn(
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.PlanWriteState(101, date, date, 0, draft));
        when(travelPlans.containsDay(201, 301)).thenReturn(true);
        when(travelPlans.activeAttractionExists(42)).thenReturn(true);
        when(travelPlans.insertItem(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> {
            com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.ItemInsert row = invocation.getArgument(0);
            row.setItemId(401L);
            return 1;
        });
        when(travelPlans.advanceVersion(201, 0)).thenReturn(1);
        var savedExpenses = new java.util.ArrayList<com.ssafy.myrealssafy.plan.dto.ExpenseWriteRequest>();
        when(travelExpenses.insert(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> {
            com.ssafy.myrealssafy.plan.mapper.TravelExpenseMapper.ExpenseInsert row = invocation.getArgument(0);
            savedExpenses.add(row.getValues());
            return 1;
        });
        when(aiSuggestions.approve(eq(101L), eq(701L), eq(201L), eq(1), org.mockito.ArgumentMatchers.any())).thenReturn(1);
        when(aiSuggestions.reject(eq(101L), eq(703L), org.mockito.ArgumentMatchers.any())).thenReturn(1);

        mvc.perform(post("/api/v1/ai/plan-suggestions/701/approve").header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.planId").value(201))
                .andExpect(jsonPath("$.data.planVersion").value(1));
        mvc.perform(post("/api/v1/ai/plan-suggestions/701/approve").header("Authorization", bearer))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("AI_SUGGESTION_NOT_PENDING"));
        mvc.perform(post("/api/v1/ai/plan-suggestions/702/reject").header("Authorization", bearer))
                .andExpect(status().isGone());
        mvc.perform(post("/api/v1/ai/plan-suggestions/703/reject").header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("REJECTED"));
        org.junit.jupiter.api.Assertions.assertEquals(java.util.List.of("식비", "교통"),
                savedExpenses.stream().map(com.ssafy.myrealssafy.plan.dto.ExpenseWriteRequest::category).toList());
        org.junit.jupiter.api.Assertions.assertEquals(new java.math.BigDecimal("10000"), savedExpenses.get(0).estimatedAmount());
        org.junit.jupiter.api.Assertions.assertNull(savedExpenses.get(0).actualAmount());
        org.mockito.Mockito.verify(travelPlans).insertPlan(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void approvesWeatherReplacementOnlyForCurrentUnvisitedPlan() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        String path = "/api/v1/ai/plan-suggestions/704/approve";
        var date = java.time.LocalDate.of(2026, 12, 20);
        when(aiSuggestions.lockOwned(101, 704)).thenReturn(
                new com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.DecisionRow(
                        201L, 4, "WEATHER_CHANGE", "PENDING", false, """
                        {"changes":[{"type":"REPLACE","itemId":401,"before":{"attractionId":42},
                        "after":{"attractionId":43}}]}
                        """));
        when(travelPlans.lockPlan(201)).thenReturn(
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.PlanWriteState(101, date, date, 4,
                        com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status.CONFIRMED));
        when(travelPlans.lockItem(201, 401)).thenReturn(
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.ItemPosition(301, 2));
        when(travelPlans.findItems(201)).thenReturn(java.util.List.of(
                new com.ssafy.myrealssafy.plan.dto.TravelPlanView.Item(401, 301, 42, "원본", "OUTDOOR",
                        2, null, null, null, null, null, "PLANNED")));
        when(travelPlans.hasVisitRecord(401)).thenReturn(true, false);
        when(travelPlans.replaceWithIndoorAttraction(401, 42, 43)).thenReturn(1);
        when(travelPlans.advanceVersion(201, 4)).thenReturn(1);
        when(aiSuggestions.approve(eq(101L), eq(704L), eq(201L), eq(5), org.mockito.ArgumentMatchers.any())).thenReturn(1);

        mvc.perform(post(path).header("Authorization", bearer))
                .andExpect(status().isBadRequest());
        mvc.perform(post(path).header("Authorization", bearer).contentType("application/json")
                        .content("""
                                {"expectedVersion":3}
                                """))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PLAN_VERSION_CONFLICT"));
        String request = """
                {"expectedVersion":4}
                """;
        mvc.perform(post(path).header("Authorization", bearer).contentType("application/json").content(request))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("AI_SUGGESTION_ITEM_STATE_CONFLICT"));
        mvc.perform(post(path).header("Authorization", bearer).contentType("application/json").content(request))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.planId").value(201))
                .andExpect(jsonPath("$.data.status").value("APPROVED")).andExpect(jsonPath("$.data.planVersion").value(5));
        org.mockito.Mockito.verify(travelPlans).replaceWithIndoorAttraction(401, 42, 43);
    }

    @Test
    void listsAndReadsOnlyOwnedSuggestions() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        var filter = new com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.Filter(null,
                com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.Status.PENDING, null, null);
        var now = java.time.Instant.EPOCH;
        when(aiSuggestions.countOwned(101, filter)).thenReturn(1L);
        when(aiSuggestions.listOwned(101, filter, true, 20, 0)).thenReturn(java.util.List.of(
                new com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.Summary(
                        701, null, "CREATE", "USER", "PENDING", null, now, null)));
        when(aiSuggestions.findOwned(101, 701)).thenReturn(
                new com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.DetailRow(
                        701, null, "CREATE", "USER", "PENDING", null, now, null, null, true, """
                        {"title":"부산 여행"}
                        """, null));

        mvc.perform(get("/api/v1/ai/plan-suggestions")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/ai/plan-suggestions").header("Authorization", bearer).param("status", "PENDING"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.content[0].suggestionId").value(701))
                .andExpect(jsonPath("$.data.totalElements").value(1));
        mvc.perform(get("/api/v1/ai/plan-suggestions/701").header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.applicable").value(true))
                .andExpect(jsonPath("$.data.proposedPlan.title").value("부산 여행"));
        mvc.perform(get("/api/v1/ai/plan-suggestions/702").header("Authorization", bearer))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("AI_SUGGESTION_NOT_FOUND"));
    }

    @Test
    void returnsSavedWeatherComparisonWithOriginalProposal() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        when(aiSuggestions.findOwned(101, 704)).thenReturn(
                new com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.DetailRow(
                        704, 201L, "WEATHER_CHANGE", "SCHEDULER", "PENDING", "비 예보",
                        java.time.Instant.EPOCH, null, 3, false, """
                        {"changes":[{"type":"REPLACE","itemId":9,"before":{"attractionId":42},
                        "after":{"attractionId":43},"travelDate":"2026-12-20","visitOrder":2}]}
                        """, """
                        [{"type":"WEATHER_FORECAST","precipitationProbability":80},
                         {"type":"ATTRACTION_DATABASE","resourceId":43}]
                        """));
        mvc.perform(get("/api/v1/ai/plan-suggestions/704").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.applicable").value(false))
                .andExpect(jsonPath("$.data.changes[0].before.attractionId").value(42))
                .andExpect(jsonPath("$.data.changes[0].after.attractionId").value(43))
                .andExpect(jsonPath("$.data.weatherEvidence.length()").value(1))
                .andExpect(jsonPath("$.data.weatherEvidence[0].precipitationProbability").value(80))
                .andExpect(jsonPath("$.data.proposedPlan.changes[0].itemId").value(9))
                .andExpect(jsonPath("$.data.sources.length()").value(2));
    }

    @Test
    void createsPendingSuggestionFromSavedConditionsAndRejectsUnknownAttraction() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        var time = java.time.Instant.EPOCH;
        when(aiConversations.lockOwned(101, 501)).thenReturn(501L);
        when(aiConversations.findOwned(101, 501)).thenReturn(
                new com.ssafy.myrealssafy.ai.dto.AiConversationView.Summary(501,
                        com.ssafy.myrealssafy.ai.dto.AiConversationView.Type.PLANNER, null, time, time));
        when(aiConversations.findLatestConditions(501)).thenReturn(
                new com.ssafy.myrealssafy.ai.mapper.AiConversationMapper.SavedConditions(601, """
                        {"regionId":26,"startDate":"2026-12-20","endDate":"2026-12-20","travelerCount":2}
                        """));
        when(catalogMapper.findRegions(null)).thenReturn(java.util.List.of(
                new AttractionCatalogMapper.Region(26, null, "26", "부산", 1)));
        when(catalogMapper.findRecommendations(26L, null, java.util.Map.of(), 200)).thenReturn(java.util.List.of(
                new AttractionCatalogMapper.RecommendationRow(42, "해운대해수욕장", 12, null,
                        new java.math.BigDecimal("35.159"), new java.math.BigDecimal("129.161"), 0, 0),
                new AttractionCatalogMapper.RecommendationRow(43, "감천문화마을", 12, null,
                        new java.math.BigDecimal("35.097"), new java.math.BigDecimal("129.011"), 0, 0),
                new AttractionCatalogMapper.RecommendationRow(44, "동백섬", 12, null,
                        new java.math.BigDecimal("35.153"), new java.math.BigDecimal("129.151"), 0, 0)));
        when(plannerModel.call(org.mockito.ArgumentMatchers.any(org.springframework.ai.chat.messages.SystemMessage.class),
                org.mockito.ArgumentMatchers.any(org.springframework.ai.chat.messages.UserMessage.class)))
                .thenReturn("[[42,43]]", "[[999]]", "모름");
        when(aiSuggestions.insert(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> {
            com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.PendingSuggestion row = invocation.getArgument(0);
            org.junit.jupiter.api.Assertions.assertEquals(101, row.memberId);
            row.suggestionId = 701L;
            return 1;
        });
        String request = """
                {"conversationId":501,"travelerCount":3}
                """;
        mvc.perform(post("/api/v1/ai/plan-suggestions").header("Authorization", bearer)
                        .contentType("application/json").content(request))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.suggestionId").value(701))
                .andExpect(jsonPath("$.data.triggerType").value("USER"))
                .andExpect(jsonPath("$.data.status").value("PENDING"))
                .andExpect(jsonPath("$.data.proposedPlan.travelerCount").value(3))
                .andExpect(jsonPath("$.data.proposedPlan.days[0].items[0].attractionId").value(42))
                .andExpect(jsonPath("$.data.proposedPlan.days[0].items[1].attractionId").value(44));
        mvc.perform(post("/api/v1/ai/plan-suggestions").header("Authorization", bearer)
                        .contentType("application/json").content(request))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.proposedPlan.days[0].items[0].attractionId").value(42));
        // 모델이 읽을 수 없는 답만 돌려줘도 인기 순위로 일정을 만든다.
        mvc.perform(post("/api/v1/ai/plan-suggestions").header("Authorization", bearer)
                        .contentType("application/json").content(request))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.proposedPlan.days[0].items[0].attractionId").value(42));
    }

    @Test
    void revisesPendingSuggestionThroughPlannerMessage() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        var time = java.time.Instant.EPOCH;
        when(aiConversations.findOwned(101, 501)).thenReturn(
                new com.ssafy.myrealssafy.ai.dto.AiConversationView.Summary(501,
                        com.ssafy.myrealssafy.ai.dto.AiConversationView.Type.PLANNER, null, time, time));
        when(aiConversations.lockOwned(101, 501)).thenReturn(501L);
        var source = new com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.DecisionRow(
                null, null, "CREATE", "PENDING", false, """
                {"title":"부산 여행","regionId":26,"startDate":"2026-12-20","endDate":"2026-12-20",
                 "travelerCount":2,"days":[{"travelDate":"2026-12-20","items":[{"attractionId":42,"name":"원본","visitOrder":1}]}]}
                """);
        when(aiSuggestions.findRevisionSource(101, 501, 701, false)).thenReturn(source);
        when(aiSuggestions.findRevisionSource(101, 501, 701, true)).thenReturn(source);
        when(catalogMapper.findRecommendations(26L, null, java.util.Map.of(), 200)).thenReturn(java.util.List.of(
                new AttractionCatalogMapper.RecommendationRow(42, "원본", 12, null,
                        java.math.BigDecimal.ONE, java.math.BigDecimal.ONE, 0, 0),
                new AttractionCatalogMapper.RecommendationRow(43, "수정", 12, null,
                        java.math.BigDecimal.ONE, java.math.BigDecimal.ONE, 0, 0)));
        when(plannerModel.call(org.mockito.ArgumentMatchers.any(org.springframework.ai.chat.messages.SystemMessage.class),
                org.mockito.ArgumentMatchers.any(org.springframework.ai.chat.messages.UserMessage.class)))
                .thenReturn("[[43]]");
        when(aiSuggestions.insert(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> {
            com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.PendingSuggestion row = invocation.getArgument(0);
            row.suggestionId = 702L;
            return 1;
        });
        var messageIds = new java.util.concurrent.atomic.AtomicLong(600);
        when(aiConversations.insertMessage(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> {
            com.ssafy.myrealssafy.ai.mapper.AiConversationMapper.InsertMessage row = invocation.getArgument(0);
            row.setMessageId(messageIds.incrementAndGet());
            return 1;
        });
        String path = "/api/v1/ai/conversations/501/messages";
        mvc.perform(post(path).header("Authorization", bearer).contentType("application/json")
                        .content("""
                                {"suggestionId":701,"message":"첫 관광지를 바꿔줘."}
                                """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.sourceSuggestionId").value(701))
                .andExpect(jsonPath("$.data.suggestion.suggestionId").value(702))
                .andExpect(jsonPath("$.data.suggestion.status").value("PENDING"))
                .andExpect(jsonPath("$.data.suggestion.proposedPlan.travelerCount").value(2))
                .andExpect(jsonPath("$.data.suggestion.proposedPlan.days[0].items[0].attractionId").value(43));
        mvc.perform(post(path).header("Authorization", bearer).contentType("application/json")
                        .content("""
                                {"suggestionId":999,"message":"첫 관광지를 바꿔줘."}
                                """))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("AI_SUGGESTION_NOT_FOUND"));
        org.mockito.Mockito.verify(aiSuggestions).insert(org.mockito.ArgumentMatchers.any());
    }

    @MockitoBean
    private org.springframework.ai.chat.model.ChatModel plannerModel;

    @Test
    void searchesAttractionsForOwnedChatbotAndLimitsRepeatedRequests() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        var now = java.time.Instant.EPOCH;
        var type = com.ssafy.myrealssafy.ai.dto.AiConversationView.Type.CHATBOT;
        when(aiConversations.findOwned(101, 501)).thenReturn(
                new com.ssafy.myrealssafy.ai.dto.AiConversationView.Summary(501, type, null, now, now));
        when(aiConversations.lockOwned(101, 501)).thenReturn(501L);
        var priorAnswer = new com.ssafy.myrealssafy.ai.dto.AiConversationView.Message(
                600, "ASSISTANT", "부산 여행을 이야기하고 있어요.", now);
        when(aiConversations.findRecentVisibleMessages(101, 501, 6)).thenReturn(java.util.List.of(priorAnswer));
        when(aiConversations.findRecentVisibleMessages(101, 501, 1)).thenReturn(java.util.List.of(priorAnswer));
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(),
                eq(java.util.List.of("myrealssafy:local:ai:chatbot-rate:101")))).thenReturn(1L, 11L);
        when(catalogMapper.findRegions(null)).thenReturn(java.util.List.of(
                new AttractionCatalogMapper.Region(26, null, "26", "부산광역시", 1)));
        var query = new com.ssafy.myrealssafy.attraction.dto.AttractionSearch(26L, null, null,
                com.ssafy.myrealssafy.attraction.dto.AttractionSearch.EnvironmentType.INDOOR, false, true, 5, 0);
        when(catalogMapper.count(query)).thenReturn(1L);
        when(catalogMapper.findPage(query, null)).thenReturn(java.util.List.of(
                new com.ssafy.myrealssafy.attraction.dto.AttractionSummary(
                        42, "실내 박물관", 14, "부산", null, null, "INDOOR", null, false)));
        var search = new org.springframework.ai.chat.messages.AssistantMessage.ToolCall(
                "call_1", "function", "searchAttractions", """
                        {"regionName":"부산","environmentType":"INDOOR"}
                        """);
        var toolRequest = org.springframework.ai.chat.messages.AssistantMessage.builder()
                .toolCalls(java.util.List.of(search)).build();
        var finalReply = new org.springframework.ai.chat.messages.AssistantMessage("실내 박물관을 추천해요.");
        when(plannerModel.call(ArgumentMatchers.any(org.springframework.ai.chat.prompt.Prompt.class)))
                .thenReturn(new org.springframework.ai.chat.model.ChatResponse(java.util.List.of(
                                new org.springframework.ai.chat.model.Generation(toolRequest))),
                        new org.springframework.ai.chat.model.ChatResponse(java.util.List.of(
                                new org.springframework.ai.chat.model.Generation(finalReply))));
        var ids = new java.util.concurrent.atomic.AtomicLong(600);
        when(aiConversations.insertMessage(ArgumentMatchers.any())).thenAnswer(invocation -> {
            com.ssafy.myrealssafy.ai.mapper.AiConversationMapper.InsertMessage row = invocation.getArgument(0);
            row.setMessageId(ids.incrementAndGet());
            return 1;
        });

        String path = "/api/v1/ai/conversations/501/messages";
        String request = """
                {"message":"부산에서 실내 관광지 추천해 줘."}
                """;
        mvc.perform(post(path).contentType("application/json").content(request)).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/ai/conversations/999/messages").header("Authorization", bearer)
                        .contentType("application/json").content(request))
                .andExpect(status().isNotFound());
        mvc.perform(post(path).header("Authorization", bearer).contentType("application/json").content(request))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.conversationType").value("CHATBOT"))
                .andExpect(jsonPath("$.data.messageId").value(602))
                .andExpect(jsonPath("$.data.content").value("실내 박물관을 추천해요."))
                .andExpect(jsonPath("$.data.recommendedAttractions[0].attractionId").value(42))
                .andExpect(jsonPath("$.data.sources[0].resourceId").value(42))
                .andExpect(jsonPath("$.data.actions[0].type").value("ADD_ATTRACTION_TO_PLAN"))
                .andExpect(jsonPath("$.data.actions[0].attractionId").value(42));
        mvc.perform(post(path).header("Authorization", bearer).contentType("application/json").content(request))
                .andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"));
        org.mockito.Mockito.verify(plannerModel, org.mockito.Mockito.times(2))
                .call(ArgumentMatchers.any(org.springframework.ai.chat.prompt.Prompt.class));
        org.mockito.Mockito.verify(catalogMapper).findPage(query, null);
        org.mockito.Mockito.verify(aiConversations, org.mockito.Mockito.times(2)).insertMessage(ArgumentMatchers.any());
    }

    @MockitoBean
    private com.ssafy.myrealssafy.weather.WeatherForecastService chatbotForecast;

    @Test
    void chainsAttractionSearchAndWeatherAndReturnsBothSources() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        var now = java.time.Instant.EPOCH;
        var type = com.ssafy.myrealssafy.ai.dto.AiConversationView.Type.CHATBOT;
        when(aiConversations.findOwned(101, 501)).thenReturn(
                new com.ssafy.myrealssafy.ai.dto.AiConversationView.Summary(501, type, null, now, now));
        when(aiConversations.lockOwned(101, 501)).thenReturn(501L);
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(),
                eq(java.util.List.of("myrealssafy:local:ai:chatbot-rate:101")))).thenReturn(1L);
        var query = new com.ssafy.myrealssafy.attraction.dto.AttractionSearch(null, null, "해운대해수욕장", null,
                false, true, 5, 0);
        var lat = new java.math.BigDecimal("35.16");
        var lon = new java.math.BigDecimal("129.16");
        var visitAt = java.time.Instant.parse("2026-12-20T03:00:00Z");
        var weatherQuery = new AttractionSearch(null, null, "해운대해수욕장", null, false, false, 5, 0);
        when(catalogMapper.count(query)).thenReturn(1L);
        when(catalogMapper.count(weatherQuery)).thenReturn(1L);
        var places = java.util.List.of(
                new com.ssafy.myrealssafy.attraction.dto.AttractionSummary(
                        42, "해운대해수욕장", 12, "부산", lat, lon, "OUTDOOR", null, false));
        when(catalogMapper.findPage(query, null)).thenReturn(places);
        when(catalogMapper.findPage(weatherQuery, null)).thenReturn(places);
        when(chatbotForecast.forecast(lat, lon, visitAt)).thenReturn(java.util.Optional.of(
                new com.ssafy.myrealssafy.weather.WeatherForecastService.Reading(visitAt, now, "Rain",
                        java.math.BigDecimal.TEN, java.math.BigDecimal.valueOf(80))));
        var attractionCall = new org.springframework.ai.chat.messages.AssistantMessage.ToolCall(
                "call_attraction", "function", "searchAttractions", """
                        {"keyword":"해운대해수욕장"}
                        """);
        var firstTool = org.springframework.ai.chat.messages.AssistantMessage.builder()
                .toolCalls(java.util.List.of(attractionCall)).build();
        var search = new org.springframework.ai.chat.messages.AssistantMessage.ToolCall(
                "call_weather", "function", "getAttractionForecast", """
                        {"attractionName":"해운대해수욕장","visitDate":"2026-12-20"}
                        """);
        var toolRequest = org.springframework.ai.chat.messages.AssistantMessage.builder()
                .toolCalls(java.util.List.of(search)).build();
        var reply = new org.springframework.ai.chat.messages.AssistantMessage("강수확률은 80%예요.");
        when(plannerModel.call(ArgumentMatchers.any(org.springframework.ai.chat.prompt.Prompt.class)))
                .thenReturn(new org.springframework.ai.chat.model.ChatResponse(java.util.List.of(
                                new org.springframework.ai.chat.model.Generation(firstTool))),
                        new org.springframework.ai.chat.model.ChatResponse(java.util.List.of(
                                new org.springframework.ai.chat.model.Generation(toolRequest))),
                        new org.springframework.ai.chat.model.ChatResponse(java.util.List.of(
                                new org.springframework.ai.chat.model.Generation(reply))));
        var ids = new java.util.concurrent.atomic.AtomicLong(600);
        when(aiConversations.insertMessage(ArgumentMatchers.any())).thenAnswer(invocation -> {
            com.ssafy.myrealssafy.ai.mapper.AiConversationMapper.InsertMessage row = invocation.getArgument(0);
            row.setMessageId(ids.incrementAndGet());
            return 1;
        });
        mvc.perform(post("/api/v1/ai/conversations/501/messages").header("Authorization", bearer)
                        .contentType("application/json").content("""
                                {"message":"해운대해수욕장을 찾아서 12월 20일 날씨도 알려줘."}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.sources[0].type").value("ATTRACTION_DATABASE"))
                .andExpect(jsonPath("$.data.sources[1].type").value("WEATHER_FORECAST"))
                .andExpect(jsonPath("$.data.recommendedAttractions[0].attractionId").value(42))
                .andExpect(jsonPath("$.data.weatherEvidence.attractionId").value(42))
                .andExpect(jsonPath("$.data.weatherEvidence.forecast.precipitationProbability").value(80));
        var prompts = org.mockito.ArgumentCaptor.forClass(org.springframework.ai.chat.prompt.Prompt.class);
        org.mockito.Mockito.verify(plannerModel, org.mockito.Mockito.times(3)).call(prompts.capture());
        assertTrue(prompts.getAllValues().get(1).getInstructions().stream().anyMatch(
                message -> message instanceof org.springframework.ai.chat.messages.ToolResponseMessage));
        org.mockito.Mockito.verify(chatbotForecast).forecast(lat, lon, visitAt);
    }

    @Test
    void rejectsRepeatedToolCallsWithoutSavingAnIncompleteAnswer() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        var now = java.time.Instant.EPOCH;
        when(aiConversations.findOwned(101, 501)).thenReturn(
                new com.ssafy.myrealssafy.ai.dto.AiConversationView.Summary(501,
                        com.ssafy.myrealssafy.ai.dto.AiConversationView.Type.CHATBOT, null, now, now));
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(),
                eq(java.util.List.of("myrealssafy:local:ai:chatbot-rate:101")))).thenReturn(1L);
        var tool = new org.springframework.ai.chat.messages.AssistantMessage.ToolCall(
                "call_repeat", "function", "searchAttractions", """
                        {"regionName":"부산"}
                        """);
        var toolRequest = org.springframework.ai.chat.messages.AssistantMessage.builder()
                .toolCalls(java.util.List.of(tool)).build();
        when(plannerModel.call(ArgumentMatchers.any(org.springframework.ai.chat.prompt.Prompt.class)))
                .thenReturn(new org.springframework.ai.chat.model.ChatResponse(java.util.List.of(
                        new org.springframework.ai.chat.model.Generation(toolRequest))));

        mvc.perform(post("/api/v1/ai/conversations/501/messages").header("Authorization", bearer)
                        .contentType("application/json").content("""
                                {"message":"부산 관광지를 찾아 줘."}
                                """))
                .andExpect(status().isBadGateway())
                .andExpect(jsonPath("$.code").value("AI_RESPONSE_INVALID"));
        org.mockito.Mockito.verify(catalogMapper).findRegions(null);
        org.mockito.Mockito.verify(aiConversations, org.mockito.Mockito.never()).insertMessage(ArgumentMatchers.any());
    }

    @Test
    void deletesOnlyOwnedAiConversationAndDetachesSuggestionsFirst() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        when(aiConversations.lockOwned(101, 501)).thenReturn(501L, (Long) null);
        when(aiConversations.lockOwned(101, 502)).thenReturn(null);
        when(aiConversations.deleteOwned(101, 501)).thenReturn(1);

        mvc.perform(delete("/api/v1/ai/conversations/501")).andExpect(status().isUnauthorized());
        mvc.perform(delete("/api/v1/ai/conversations/502").header("Authorization", bearer))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("AI_CONVERSATION_NOT_FOUND"));
        mvc.perform(delete("/api/v1/ai/conversations/501").header("Authorization", bearer))
                .andExpect(status().isNoContent());
        mvc.perform(delete("/api/v1/ai/conversations/501").header("Authorization", bearer))
                .andExpect(status().isNotFound());

        var operations = org.mockito.Mockito.inOrder(aiConversations);
        operations.verify(aiConversations).detachSuggestions(101, 501);
        operations.verify(aiConversations).deleteOwned(101, 501);
        org.mockito.Mockito.verify(aiConversations, org.mockito.Mockito.never()).detachSuggestions(101, 502);
    }

    @Test
    void restoresChatbotEvidenceFromNewAndLegacyHistoryRows() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        var now = java.time.Instant.EPOCH;
        var type = com.ssafy.myrealssafy.ai.dto.AiConversationView.Type.CHATBOT;
        when(aiConversations.findOwned(101, 501)).thenReturn(
                new com.ssafy.myrealssafy.ai.dto.AiConversationView.Summary(501, type, null, now, now));
        when(aiConversations.findVisibleMessages(101, 501)).thenReturn(java.util.List.of(
                new com.ssafy.myrealssafy.ai.mapper.AiConversationMapper.HistoryRow(601, "USER", "추천해줘", now, null),
                new com.ssafy.myrealssafy.ai.mapper.AiConversationMapper.HistoryRow(602, "ASSISTANT", "박물관", now, """
                        [{"type":"ATTRACTION_DATABASE","resourceId":42,"title":"박물관"}]
                        """),
                new com.ssafy.myrealssafy.ai.mapper.AiConversationMapper.HistoryRow(603, "ASSISTANT", "해변", now, """
                        {"recommendedAttractions":[{"attractionId":43,"name":"해변"}],
                         "sources":[{"type":"WEATHER_FORECAST","resourceId":43}],
                         "weatherEvidence":{"attractionId":43,"forecast":{"precipitationProbability":80}},
                         "privateMetadata":"hidden"}
                        """)));
        mvc.perform(get("/api/v1/ai/conversations/501").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.messages[0].sources.length()").value(0))
                .andExpect(jsonPath("$.data.messages[1].sources[0].resourceId").value(42))
                .andExpect(jsonPath("$.data.messages[2].recommendedAttractions[0].attractionId").value(43))
                .andExpect(jsonPath("$.data.messages[2].weatherEvidence.forecast.precipitationProbability").value(80))
                .andExpect(jsonPath("$.data.messages[2].privateMetadata").doesNotExist());
    }

    @Test
    void chatbotHandsConfirmedConditionsToPlannerWithoutWritingPlan() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        var now = java.time.Instant.EPOCH;
        when(aiConversations.findOwned(101, 501)).thenReturn(
                new com.ssafy.myrealssafy.ai.dto.AiConversationView.Summary(501,
                        com.ssafy.myrealssafy.ai.dto.AiConversationView.Type.CHATBOT, null, now, now));
        when(aiConversations.lockOwned(101, 501)).thenReturn(501L);
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(),
                eq(java.util.List.of("myrealssafy:local:ai:chatbot-rate:101")))).thenReturn(1L);
        when(catalogMapper.findRegions(null)).thenReturn(java.util.List.of(
                new AttractionCatalogMapper.Region(26, null, "26", "부산광역시", 1)));
        var call = new org.springframework.ai.chat.messages.AssistantMessage.ToolCall(
                "call_planner", "function", "preparePlanner", """
                        {"regionName":"부산","startDate":"2026-12-20","travelerCount":2}
                        """);
        var toolRequest = org.springframework.ai.chat.messages.AssistantMessage.builder()
                .toolCalls(java.util.List.of(call)).build();
        when(plannerModel.call(ArgumentMatchers.any(org.springframework.ai.chat.prompt.Prompt.class)))
                .thenReturn(new org.springframework.ai.chat.model.ChatResponse(java.util.List.of(
                                new org.springframework.ai.chat.model.Generation(toolRequest))),
                        new org.springframework.ai.chat.model.ChatResponse(java.util.List.of(
                                new org.springframework.ai.chat.model.Generation(
                                        new org.springframework.ai.chat.messages.AssistantMessage("플래너에서 이어서 진행해요.")))));
        var ids = new java.util.concurrent.atomic.AtomicLong(600);
        when(aiConversations.insertMessage(ArgumentMatchers.any())).thenAnswer(invocation -> {
            com.ssafy.myrealssafy.ai.mapper.AiConversationMapper.InsertMessage row = invocation.getArgument(0);
            row.setMessageId(ids.incrementAndGet());
            return 1;
        });

        mvc.perform(post("/api/v1/ai/conversations/501/messages").header("Authorization", bearer)
                        .contentType("application/json").content("""
                                {"message":"12월 20일부터 두 명이 부산 여행할 일정을 만들어 줘."}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.actions[0].type").value("OPEN_PLANNER"))
                .andExpect(jsonPath("$.data.actions[0].conditions.regionId").value(26))
                .andExpect(jsonPath("$.data.actions[0].conditions.startDate").value("2026-12-20"))
                .andExpect(jsonPath("$.data.actions[0].conditions.travelerCount").value(2));
        org.mockito.Mockito.verifyNoInteractions(travelPlans, aiSuggestions);
    }

    @Test
    void accumulatesPlannerConditionsAndAsksForMissingFields() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        var now = java.time.Instant.parse("2026-12-08T00:00:00Z");
        var type = com.ssafy.myrealssafy.ai.dto.AiConversationView.Type.PLANNER;
        when(aiConversations.findOwned(101, 501)).thenReturn(
                new com.ssafy.myrealssafy.ai.dto.AiConversationView.Summary(501, type, "부산 여행", now, now));
        when(aiConversations.lockOwned(101, 501)).thenReturn(501L);
        var saved = new com.ssafy.myrealssafy.ai.mapper.AiConversationMapper.SavedConditions(602, """
                {"regionId":26,"startDate":"%s","endDate":"%s"}
                """.formatted(java.time.LocalDate.now().plusDays(10), java.time.LocalDate.now().plusDays(12)));
        when(aiConversations.findLatestConditions(501)).thenReturn(null, null, saved, saved);
        when(catalogMapper.findRegions(null)).thenReturn(java.util.List.of(
                new AttractionCatalogMapper.Region(26, null, "26", "부산광역시", 1)));
        when(plannerModel.call(org.mockito.ArgumentMatchers.any(org.springframework.ai.chat.messages.SystemMessage.class),
                org.mockito.ArgumentMatchers.any(org.springframework.ai.chat.messages.UserMessage.class)))
                .thenReturn(saved.conditionsJson(), """
                        {"travelerCount":2,"budget":500000,"transportType":"PUBLIC_TRANSPORT","origin":"수원시"}
                        """);
        var ids = new java.util.concurrent.atomic.AtomicLong(600);
        when(aiConversations.insertMessage(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> {
            com.ssafy.myrealssafy.ai.mapper.AiConversationMapper.InsertMessage insert = invocation.getArgument(0);
            insert.setMessageId(ids.incrementAndGet());
            return 1;
        });

        mvc.perform(post("/api/v1/ai/conversations/501/messages").header("Authorization", bearer)
                        .contentType("application/json").content("""
                                {"message":"12월 20일부터 22일까지 부산으로 가"}
                                """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.ready").value(false))
                .andExpect(jsonPath("$.data.missingFields").value(org.hamcrest.Matchers.contains(
                        "travelerCount", "budget", "transportType", "origin")));
        mvc.perform(post("/api/v1/ai/conversations/501/messages").header("Authorization", bearer)
                        .contentType("application/json").content("""
                                {"message":"수원에서 두 명이 기차로 가고 예산은 50만원이야"}
                                """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.ready").value(true))
                .andExpect(jsonPath("$.data.conditions.regionId").value(26))
                .andExpect(jsonPath("$.data.conditions.travelerCount").value(2))
                .andExpect(jsonPath("$.data.conditions.origin").value("수원시"))
                .andExpect(jsonPath("$.data.content").value(org.hamcrest.Matchers.containsString("예산 500,000원")));
        org.mockito.Mockito.verify(aiConversations, org.mockito.Mockito.times(4))
                .insertMessage(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void createsTypedConversationsAndLimitsReadsToOwner() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        var now = java.time.Instant.parse("2026-12-08T00:00:00Z");
        var type = com.ssafy.myrealssafy.ai.dto.AiConversationView.Type.PLANNER;
        var summary = new com.ssafy.myrealssafy.ai.dto.AiConversationView.Summary(501, type, "부산 여행", now, now);
        when(aiConversations.insert(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> {
            com.ssafy.myrealssafy.ai.mapper.AiConversationMapper.InsertConversation insert = invocation.getArgument(0);
            org.junit.jupiter.api.Assertions.assertEquals(101L, insert.getMemberId());
            org.junit.jupiter.api.Assertions.assertEquals(type, insert.getRequest().conversationType());
            insert.setConversationId(501L);
            return 1;
        });
        when(aiConversations.findOwned(101, 501)).thenReturn(summary);
        when(aiConversations.countOwned(101, type)).thenReturn(1L);
        when(aiConversations.listOwned(101, type, true, 20, 0)).thenReturn(java.util.List.of(summary));

        mvc.perform(get("/api/v1/ai/conversations")).andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/ai/conversations").header("Authorization", bearer)
                        .contentType("application/json").content("{}"))
                .andExpect(status().isBadRequest());
        mvc.perform(post("/api/v1/ai/conversations").header("Authorization", bearer)
                        .contentType("application/json").content("""
                                {"conversationType":"PLANNER","title":"부산 여행","memberId":999}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.conversationId").value(501))
                .andExpect(jsonPath("$.data.conversationType").value("PLANNER"));
        mvc.perform(get("/api/v1/ai/conversations").header("Authorization", bearer)
                        .param("conversationType", "PLANNER"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.content[0].conversationId").value(501));
        mvc.perform(get("/api/v1/ai/conversations/501").header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.messages").isEmpty());
        mvc.perform(get("/api/v1/ai/conversations/502").header("Authorization", bearer))
                .andExpect(status().isNotFound()).andExpect(jsonPath("$.code").value("AI_CONVERSATION_NOT_FOUND"));
        org.mockito.Mockito.verify(aiConversations, org.mockito.Mockito.never()).findVisibleMessages(101, 502);
    }

    @Test
    void sharesOwnedPlanAndCopiesOnlyAllowedContent() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        var date = java.time.LocalDate.of(2026, 12, 20);
        var status = com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status.DRAFT;
        when(travelPlans.lockPlan(201)).thenReturn(
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.PlanWriteState(101, date, date, 0, status));
        when(travelPlans.changeVisibility(201, true, 0)).thenReturn(1);
        when(travelPlans.lockPlan(202)).thenReturn(
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.PlanWriteState(999, date, date, 1, status));
        when(travelPlans.findPlan(202)).thenReturn(
                new com.ssafy.myrealssafy.plan.dto.TravelPlanView.Summary(
                        202, "공개 작성자", 26, "부산", "공개 계획", "비공개 메모", date, date, 2, java.math.BigDecimal.TEN,
                        "WALK", true, status, 1),
                new com.ssafy.myrealssafy.plan.dto.TravelPlanView.Summary(
                        202, "공개 작성자", 26, "부산", "비공개 계획", null, date, date, 2, null, "WALK", false, status, 1));
        when(travelPlans.findDays(202)).thenReturn(java.util.List.of(
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.DayRow(301, 1, date, "일차 메모")));
        when(travelPlans.insertDays(203, java.util.List.of(
                new com.ssafy.myrealssafy.plan.dto.PlanCreatedResponse.TravelDay(1, date)))).thenReturn(1);
        org.mockito.Mockito.doAnswer(invocation -> {
            com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.PlanInsert insert = invocation.getArgument(0);
            org.junit.jupiter.api.Assertions.assertEquals(101L, insert.getMemberId());
            org.junit.jupiter.api.Assertions.assertNull(insert.getRequest().budget());
            org.junit.jupiter.api.Assertions.assertNull(insert.getRequest().description());
            org.junit.jupiter.api.Assertions.assertFalse(insert.getRequest().isPublic());
            insert.setPlanId(203L);
            return null;
        }).when(travelPlans).insertPlan(org.mockito.ArgumentMatchers.any());

        mvc.perform(patch("/api/v1/plans/201/visibility").header("Authorization", bearer).contentType("application/json")
                        .content("""
                                {"expectedVersion":0,"isPublic":true}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.version").value(1))
                .andExpect(jsonPath("$.data.detailPath").value("/api/v1/plans/201"));
        mvc.perform(post("/api/v1/plans/202/copy").header("Authorization", bearer))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.planId").value(203))
                .andExpect(jsonPath("$.data.status").value("DRAFT")).andExpect(jsonPath("$.data.isPublic").value(false));
        mvc.perform(post("/api/v1/plans/202/copy").header("Authorization", bearer))
                .andExpect(status().isForbidden());
        org.mockito.Mockito.verify(travelPlans).copyItems(202, 203);
    }

    @Test
    void changesPlanStatusAndRejectsEarlyStartOrGenericPatchBypass() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        var past = java.time.LocalDate.of(2000, 1, 1);
        var future = java.time.LocalDate.of(2099, 1, 1);
        var draft = com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status.DRAFT;
        var confirmed = com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status.CONFIRMED;
        var inProgress = com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status.IN_PROGRESS;
        var completed = com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status.COMPLETED;
        when(travelPlans.lockPlan(201)).thenReturn(
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.PlanWriteState(101, past, past, 0, draft),
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.PlanWriteState(101, future, future, 1, confirmed),
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.PlanWriteState(101, past, past, 1, confirmed),
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.PlanWriteState(101, past, past, 2, inProgress));
        when(travelPlans.changeStatus(201, confirmed, 0)).thenReturn(1);
        when(travelPlans.changeStatus(201, inProgress, 1)).thenReturn(1);
        when(travelPlans.changeStatus(201, completed, 2)).thenReturn(1);

        mvc.perform(patch("/api/v1/plans/201/status").header("Authorization", bearer).contentType("application/json")
                        .content("""
                                {"expectedVersion":0,"status":"CONFIRMED"}
                                """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.version").value(1));
        mvc.perform(patch("/api/v1/plans/201").header("Authorization", bearer).contentType("application/json")
                        .content("""
                                {"expectedVersion":1,"status":"IN_PROGRESS"}
                                """))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PLAN_STATUS_CONFLICT"));
        mvc.perform(patch("/api/v1/plans/201/status").header("Authorization", bearer).contentType("application/json")
                        .content("""
                                {"expectedVersion":1,"status":"IN_PROGRESS"}
                                """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.version").value(2));
        mvc.perform(patch("/api/v1/plans/201/status").header("Authorization", bearer).contentType("application/json")
                        .content("""
                                {"expectedVersion":2,"status":"COMPLETED"}
                                """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.status").value("COMPLETED"));
        org.mockito.Mockito.verify(travelPlans, org.mockito.Mockito.never()).findItems(201);
    }

    @MockitoBean
    private com.ssafy.myrealssafy.plan.mapper.TravelExpenseMapper travelExpenses;

    @Test
    void managesOwnedExpensesAndReportsRemainingBudget() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        var date = java.time.LocalDate.of(2026, 12, 20);
        var expense = new com.ssafy.myrealssafy.plan.mapper.TravelExpenseMapper.Expense(
                501, null, "FOOD", "점심", new java.math.BigDecimal("30"), new java.math.BigDecimal("120"), date, "메모");
        when(travelPlans.lockPlan(201)).thenReturn(
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.PlanWriteState(101, date, date, 0, com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status.DRAFT));
        when(travelPlans.findPlan(201)).thenReturn(new com.ssafy.myrealssafy.plan.dto.TravelPlanView.Summary(
                201, "여행자", 26, "부산", "내 계획", null, date, date, 2, new java.math.BigDecimal("100"),
                "CAR", true, com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status.DRAFT, 0));
        when(travelPlans.isOwner(201, 101)).thenReturn(true, false);
        when(travelExpenses.findAll(201)).thenReturn(java.util.List.of(expense));
        when(travelExpenses.find(201, 501)).thenReturn(expense);
        when(travelExpenses.insert(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> {
            com.ssafy.myrealssafy.plan.mapper.TravelExpenseMapper.ExpenseInsert insert = invocation.getArgument(0);
            insert.setExpenseId(501L);
            return 1;
        });
        when(travelExpenses.delete(201, 501)).thenReturn(1);

        mvc.perform(post("/api/v1/plans/201/expenses").header("Authorization", bearer)
                        .contentType("application/json").content("""
                                {"category":"FOOD","title":"점심","actualAmount":120}
                                """))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.expenseId").value(501));
        mvc.perform(get("/api/v1/plans/201/expenses").header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.estimatedTotal").value(30))
                .andExpect(jsonPath("$.data.remainingBudget").value(-20));
        mvc.perform(get("/api/v1/plans/201/expenses").header("Authorization", bearer))
                .andExpect(status().isForbidden());
        mvc.perform(patch("/api/v1/plans/201/expenses/501").header("Authorization", bearer)
                        .contentType("application/json").content("""
                                {"actualAmount":70,"memo":null}
                                """))
                .andExpect(status().isOk());
        org.mockito.Mockito.verify(travelExpenses).update(201, 501,
                new com.ssafy.myrealssafy.plan.dto.ExpenseWriteRequest(
                        null, "FOOD", "점심", new java.math.BigDecimal("30"), new java.math.BigDecimal("70"), date, null));
        mvc.perform(delete("/api/v1/plans/201/expenses/501").header("Authorization", bearer))
                .andExpect(status().isNoContent());
    }

    @Test
    void previewsShorterRouteWithoutWritingPlanOrder() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        var date = java.time.LocalDate.of(2026, 12, 20);
        when(travelPlans.findPlan(201)).thenReturn(new com.ssafy.myrealssafy.plan.dto.TravelPlanView.Summary(
                201, "여행자", 26, "부산", "내 계획", null, date, date, 2, null, "CAR", false,
                com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status.DRAFT, 2));
        when(travelPlans.isOwner(201, 101)).thenReturn(true);
        when(travelPlans.containsDay(201, 301)).thenReturn(true);
        when(travelPlans.findRouteStops(301)).thenReturn(java.util.List.of(
                routeStop(401, "129.0"), routeStop(402, "129.3"), routeStop(403, "129.1")));

        mvc.perform(get("/api/v1/plans/201/route").param("dayId", "301").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.stops[1].itemId").value(402))
                .andExpect(jsonPath("$.data.distanceType").value("STRAIGHT_LINE"));
        mvc.perform(post("/api/v1/plans/201/route-optimization").header("Authorization", bearer)
                        .contentType("application/json").content("""
                                {"dayId":301,"expectedVersion":2,"transportType":"WALK"}
                                """))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.baseVersion").value(2))
                .andExpect(jsonPath("$.data.optimizedOrder[0]").value(401))
                .andExpect(jsonPath("$.data.optimizedOrder[1]").value(403))
                .andExpect(jsonPath("$.data.optimizedOrder[2]").value(402))
                .andExpect(jsonPath("$.data.savedDistanceMeters").value(org.hamcrest.Matchers.greaterThan(0)));
        mvc.perform(post("/api/v1/plans/201/route-optimization").header("Authorization", bearer)
                        .contentType("application/json").content("""
                                {"dayId":301,"expectedVersion":1}
                                """))
                .andExpect(status().isConflict());
        org.mockito.Mockito.verify(travelPlans, org.mockito.Mockito.never()).advanceVersion(201, 2);
    }

    private com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.RouteStop routeStop(long itemId, String longitude) {
        return new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.RouteStop(itemId, itemId, "관광지",
                new java.math.BigDecimal("35.16"), new java.math.BigDecimal(longitude), false);
    }

    @Test
    void reordersOnlyCompleteDaysAndPreservesVisitedPositions() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        var date = java.time.LocalDate.of(2026, 12, 20);
        when(travelPlans.lockPlan(201)).thenReturn(
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.PlanWriteState(101, date, date, 2, com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status.DRAFT));
        when(travelPlans.containsDay(201, 301)).thenReturn(true);
        when(travelPlans.lockOrderedItems(301)).thenReturn(java.util.List.of(
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.OrderedItem(401, 1, false),
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.OrderedItem(402, 2, false),
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.OrderedItem(403, 3, true)));
        var changes = java.util.List.of(
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.OrderChange(402, 1),
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.OrderChange(401, 2));
        when(travelPlans.moveItemOrdersTemporarily(301, 3, changes)).thenReturn(2);
        when(travelPlans.applyItemOrders(301, changes)).thenReturn(2);
        when(travelPlans.advanceVersion(201, 2)).thenReturn(1);

        mvc.perform(put("/api/v1/plans/201/items/order").header("Authorization", bearer)
                        .contentType("application/json").content("""
                                {"expectedVersion":2,"days":[{"dayId":301,"itemIds":[402,401,403]}]}
                                """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.version").value(3));
        mvc.perform(put("/api/v1/plans/201/items/order").header("Authorization", bearer)
                        .contentType("application/json").content("""
                                {"expectedVersion":2,"days":[{"dayId":301,"itemIds":[402,401,401]}]}
                                """))
                .andExpect(status().is(422)).andExpect(jsonPath("$.code").value("INVALID_VISIT_ORDER"));
        mvc.perform(put("/api/v1/plans/201/items/order").header("Authorization", bearer)
                        .contentType("application/json").content("""
                                {"expectedVersion":2,"days":[{"dayId":301,"itemIds":[403,401,402]}]}
                                """))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PLAN_ITEM_HAS_VISIT"));
        mvc.perform(put("/api/v1/plans/201/items/order").header("Authorization", bearer)
                        .contentType("application/json").content("""
                                {"expectedVersion":2,"days":[{"dayId":301,"itemIds":[401,402,403]}]}
                                """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.version").value(2));
        org.mockito.Mockito.verify(travelPlans).advanceVersion(201, 2);
    }

    @Test
    void addsAndDeletesPlanItemsWithVersionAndProtectsLinkedVisits() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        var date = java.time.LocalDate.of(2026, 12, 20);
        when(travelPlans.lockPlan(201)).thenReturn(
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.PlanWriteState(101, date, date, 2, com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status.DRAFT),
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.PlanWriteState(101, date, date, 3, com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status.DRAFT));
        when(travelPlans.containsDay(201, 301)).thenReturn(true);
        when(travelPlans.activeAttractionExists(42)).thenReturn(true);
        when(travelPlans.lastVisitOrder(301)).thenReturn(2);
        when(travelPlans.insertItem(org.mockito.ArgumentMatchers.any())).thenAnswer(invocation -> {
            com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.ItemInsert item = invocation.getArgument(0);
            item.setItemId(401L);
            return 1;
        });
        when(travelPlans.advanceVersion(201, 2)).thenReturn(1);
        when(travelPlans.advanceVersion(201, 3)).thenReturn(1);
        when(travelPlans.lockItem(201, 401)).thenReturn(
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.ItemPosition(301, 2));
        when(travelPlans.hasVisitRecord(401)).thenReturn(true, false);
        when(travelPlans.deleteItem(401)).thenReturn(1);

        mvc.perform(post("/api/v1/plans/201/days/301/items").header("Authorization", bearer)
                        .contentType("application/json").content("""
                                {"attractionId":42,"visitOrder":2,"startTime":"14:00","endTime":"15:00","expectedVersion":2}
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.itemId").value(401))
                .andExpect(jsonPath("$.data.version").value(3));
        org.mockito.Mockito.verify(travelPlans).shiftOrdersForInsert(301, 2);

        mvc.perform(delete("/api/v1/plans/201/items/401").header("Authorization", bearer)
                        .param("expectedVersion", "3"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PLAN_ITEM_HAS_VISIT"));
        org.mockito.Mockito.verify(travelPlans, org.mockito.Mockito.never()).deleteItem(401);
        mvc.perform(delete("/api/v1/plans/201/items/401").header("Authorization", bearer)
                        .param("expectedVersion", "3"))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.version").value(4));
        org.mockito.Mockito.verify(travelPlans).shiftOrdersAfterDelete(301, 2);
    }

    @Test
    void updatesPlanWithVersionAndPreservesRetainedDays() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        var start = java.time.LocalDate.of(2026, 12, 20);
        var end = start.plusDays(2);
        var adjustedStart = start.plusDays(1);
        var state = new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.PlanWriteState(101, start, end, 2, com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status.DRAFT);
        when(travelPlans.lockPlan(201)).thenReturn(state);
        when(travelPlans.findDays(201)).thenReturn(java.util.List.of(
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.DayRow(302, 2, adjustedStart, null)));
        var added = java.util.List.of(new com.ssafy.myrealssafy.plan.dto.PlanCreatedResponse.TravelDay(2, end));
        when(travelPlans.insertDays(201, added)).thenReturn(1);
        when(travelPlans.patchPlan(org.mockito.ArgumentMatchers.eq(201L), org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.eq(adjustedStart), org.mockito.ArgumentMatchers.eq(end))).thenReturn(1);

        mvc.perform(patch("/api/v1/plans/201").header("Authorization", bearer).contentType("application/json")
                        .content("""
                                {"expectedVersion":1,"title":"이전 버전"}
                                """))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("PLAN_VERSION_CONFLICT"));
        mvc.perform(patch("/api/v1/plans/201").header("Authorization", bearer).contentType("application/json")
                        .content("""
                                {"expectedVersion":2,"startDate":"2026-12-21"}
                                """))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.version").value(3));
        org.mockito.Mockito.verify(travelPlans).renumberDays(201, adjustedStart);
        org.mockito.Mockito.verify(travelPlans).insertDays(201, added);

        when(travelPlans.hasOccupiedDaysOutside(201, adjustedStart, end)).thenReturn(true);
        mvc.perform(patch("/api/v1/plans/201").header("Authorization", bearer).contentType("application/json")
                        .content("""
                                {"expectedVersion":2,"startDate":"2026-12-21"}
                                """))
                .andExpect(status().isConflict()).andExpect(jsonPath("$.code").value("PLAN_DATE_CONFLICT"));
        org.mockito.Mockito.verify(travelPlans).deleteDaysOutside(201, adjustedStart, end);

        mvc.perform(delete("/api/v1/plans/201").header("Authorization", bearer))
                .andExpect(status().isNoContent());
        org.mockito.Mockito.verify(travelPlans).hidePlan(201);
        when(travelPlans.lockPlan(202)).thenReturn(
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.PlanWriteState(999, start, end, 2, com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status.DRAFT));
        mvc.perform(delete("/api/v1/plans/202").header("Authorization", bearer))
                .andExpect(status().isForbidden());
        org.mockito.Mockito.verify(travelPlans, org.mockito.Mockito.never()).hidePlan(202);
    }

    @Test
    void listsOwnedPlansAndChecksDetailVisibility() throws Exception {
        var status = com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status.DRAFT;
        var date = java.time.LocalDate.of(2026, 12, 20);
        var owned = new com.ssafy.myrealssafy.plan.dto.TravelPlanView.Summary(
                201, "여행자", 26, "부산", "내 계획", null, date, date, 2, null, "CAR", false, status, 0);
        var shared = new com.ssafy.myrealssafy.plan.dto.TravelPlanView.Summary(
                202, "공개 작성자", 26, "부산", "공개 계획", null, date, date, 2, null, "CAR", true, status, 0);
        when(travelPlans.countOwnedPlans(101, status)).thenReturn(1L);
        when(travelPlans.findOwnedPlans(101, status, true, 20, 0)).thenReturn(java.util.List.of(owned));
        when(travelPlans.findPlan(201)).thenReturn(owned);
        when(travelPlans.findPlan(202)).thenReturn(shared);
        when(travelPlans.isOwner(201, 101)).thenReturn(true, false);
        when(travelPlans.findDays(201)).thenReturn(java.util.List.of(
                new com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.DayRow(301, 1, date, null)));
        when(travelPlans.sumExpenses(201)).thenReturn(new com.ssafy.myrealssafy.plan.dto.TravelPlanView.ExpenseTotals(
                java.math.BigDecimal.TEN, java.math.BigDecimal.ZERO));
        String bearer = "Bearer " + activeAccessToken();

        mvc.perform(get("/api/v1/plans")).andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/plans").header("Authorization", bearer)
                        .param("memberId", "999").param("status", "DRAFT"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].planId").value(201))
                .andExpect(jsonPath("$.data.content[0].authorNickname").value("여행자"))
                .andExpect(jsonPath("$.data.totalElements").value(1));
        mvc.perform(get("/api/v1/plans/201").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.authorNickname").value("여행자"))
                .andExpect(jsonPath("$.data.days[0].dayId").value(301))
                .andExpect(jsonPath("$.data.days[0].items").isEmpty())
                .andExpect(jsonPath("$.data.expenseTotals.estimatedTotal").value(10));
        mvc.perform(get("/api/v1/plans/201").header("Authorization", bearer))
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.code").value("PLAN_FORBIDDEN"));
        mvc.perform(get("/api/v1/plans/202").header("Authorization", bearer))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.isPublic").value(true))
                .andExpect(jsonPath("$.data.authorNickname").value("공개 작성자"));
        mvc.perform(get("/api/v1/plans/202"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.canEdit").value(false));
        mvc.perform(get("/api/v1/plans/201"))
                .andExpect(status().isForbidden());
        mvc.perform(get("/api/v1/plans/203").header("Authorization", bearer))
                .andExpect(status().isNotFound());
        org.mockito.Mockito.verify(travelPlans).findDays(201);
    }

    @Test
    void createsDraftAndAllTravelDaysForAuthenticatedMember() throws Exception {
        String request = """
                {"title":"부산 여행","regionId":26,"startDate":"2026-12-20","endDate":"2026-12-22",
                 "travelerCount":2,"budget":300000,"memberId":999}
                """;
        String bearer = "Bearer " + activeAccessToken();
        var first = java.time.LocalDate.of(2026, 12, 20);
        var days = java.util.stream.IntStream.range(0, 3).mapToObj(index ->
                new com.ssafy.myrealssafy.plan.dto.PlanCreatedResponse.TravelDay(index + 1, first.plusDays(index)))
                .toList();
        when(travelPlans.regionExists(26L)).thenReturn(true);
        org.mockito.Mockito.doAnswer(invocation -> {
            com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.PlanInsert plan = invocation.getArgument(0);
            org.junit.jupiter.api.Assertions.assertEquals(101L, plan.getMemberId());
            plan.setPlanId(201L);
            return null;
        }).when(travelPlans).insertPlan(org.mockito.ArgumentMatchers.any());
        when(travelPlans.insertDays(201L, days)).thenReturn(3);

        mvc.perform(post("/api/v1/plans").contentType("application/json").content(request))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/plans").header("Authorization", bearer)
                        .contentType("application/json").content(request))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.planId").value(201))
                .andExpect(jsonPath("$.data.regionId").value(26))
                .andExpect(jsonPath("$.data.status").value("DRAFT"))
                .andExpect(jsonPath("$.data.version").value(0))
                .andExpect(jsonPath("$.data.isPublic").value(false))
                .andExpect(jsonPath("$.data.days[2].dayNumber").value(3))
                .andExpect(jsonPath("$.data.days[2].travelDate").value("2026-12-22"));
        mvc.perform(post("/api/v1/plans").header("Authorization", bearer)
                        .contentType("application/json").content(request.replace("2026-12-22", "2026-12-19")))
                .andExpect(status().is(422))
                .andExpect(jsonPath("$.code").value("INVALID_PLAN_DATE_RANGE"));
        mvc.perform(post("/api/v1/plans").header("Authorization", bearer)
                        .contentType("application/json").content(request.replace(":26,", ":99,")))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("REGION_NOT_FOUND"));
        org.mockito.Mockito.verify(travelPlans).insertDays(201L, days);
    }

    @Test
    void recommendsWithStoredPreferencesAndFallsBackToPopularity() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        when(preferencesMapper.findAll(101L)).thenReturn(java.util.List.of(
                new TravelPreference("TRAVEL_GOAL", "FOOD"), new TravelPreference("PRIORITY_1", "FOOD")),
                java.util.List.of());
        var candidate = new AttractionCatalogMapper.RecommendationRow(
                42L, "테스트 식당", 39, null, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, 8, 0);
        when(catalogMapper.findRecommendations(26L, 39, java.util.Map.of(39, 8), 10))
                .thenReturn(java.util.List.of(candidate));
        when(catalogMapper.findRecommendations(null, null, java.util.Map.of(), 10))
                .thenReturn(java.util.List.of(new AttractionCatalogMapper.RecommendationRow(
                        43L, "일반 추천", 12, null, java.math.BigDecimal.ZERO, java.math.BigDecimal.ZERO, 0, 3)));

        mvc.perform(get("/api/v1/attractions/recommendations"))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/api/v1/attractions/recommendations").header("Authorization", bearer)
                        .param("regionId", "26").param("typeId", "39"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].score").value(8))
                .andExpect(jsonPath("$.data[0].reason").value("저장한 여행 취향과 관광지 유형이 일치해요."));
        mvc.perform(get("/api/v1/attractions/recommendations").header("Authorization", bearer))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].attractionId").value(43))
                .andExpect(jsonPath("$.data[0].reason").value("회원의 찜과 방문 기록을 기준으로 추천해요."));
    }

    @Test
    void managesBookmarksOnlyForAuthenticatedMember() throws Exception {
        String bearer = "Bearer " + activeAccessToken();
        when(catalogMapper.insertBookmark(101L, 42L)).thenReturn(1)
                .thenThrow(new org.springframework.dao.DuplicateKeyException("duplicate"));
        when(catalogMapper.countBookmarks(101L)).thenReturn(1L);
        when(catalogMapper.findBookmarks(101L, 20, 0, true)).thenReturn(java.util.List.of(
                new AttractionSummary(42L, "테스트 관광지", 14, null, java.math.BigDecimal.ZERO,
                        java.math.BigDecimal.ZERO, "UNKNOWN", null, true)));

        mvc.perform(post("/api/v1/attractions/42/bookmark"))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/attractions/42/bookmark").header("Authorization", bearer))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.bookmarked").value(true));
        mvc.perform(post("/api/v1/attractions/42/bookmark").header("Authorization", bearer))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("BOOKMARK_ALREADY_EXISTS"));
        mvc.perform(post("/api/v1/attractions/43/bookmark").header("Authorization", bearer))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ATTRACTION_NOT_FOUND"));
        mvc.perform(get("/api/v1/bookmarks").header("Authorization", bearer).param("memberId", "999"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].attractionId").value(42));
        mvc.perform(delete("/api/v1/attractions/42/bookmark").header("Authorization", bearer)
                        .param("memberId", "999"))
                .andExpect(status().isNoContent());
        org.mockito.Mockito.verify(catalogMapper).deleteBookmark(101L, 42L);
    }

    @Test
    void returnsNearbyAttractionsInDistanceOrderWithSeparateVisitRadius() throws Exception {
        when(catalogMapper.findNearbyCandidates(org.mockito.ArgumentMatchers.anyDouble(),
                org.mockito.ArgumentMatchers.anyDouble(), org.mockito.ArgumentMatchers.eq(14L)))
                .thenReturn(java.util.List.of(
                        nearbyCandidate(2, "35.163"), nearbyCandidate(3, "35.180"), nearbyCandidate(1, "35.160")));
        mvc.perform(get("/api/v1/attractions/nearby").param("latitude", "35.160")
                        .param("longitude", "129.160").param("typeId", "14").param("page", "0").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].attractionId").value(1))
                .andExpect(jsonPath("$.data.content[0].distanceMeters").value(0.0))
                .andExpect(jsonPath("$.data.content[0].withinVisitRadius").value(true))
                .andExpect(jsonPath("$.data.totalElements").value(2))
                .andExpect(jsonPath("$.data.hasNext").value(true));
        mvc.perform(get("/api/v1/attractions/nearby").param("latitude", "35.160")
                        .param("longitude", "129.160").param("typeId", "14").param("page", "1").param("size", "1"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].attractionId").value(2))
                .andExpect(jsonPath("$.data.content[0].withinVisitRadius").value(false));
        mvc.perform(get("/api/v1/attractions/nearby").param("latitude", "35.160")
                        .param("longitude", "129.160").param("radius", "50001"))
                .andExpect(status().isBadRequest());
    }

    private AttractionCatalogMapper.NearbyCandidate nearbyCandidate(long id, String latitude) {
        return new AttractionCatalogMapper.NearbyCandidate(id, "테스트 관광지",
                new java.math.BigDecimal(latitude), new java.math.BigDecimal("129.160"));
    }

    @Test
    void returnsPublicAttractionDetailAndRejectsMissingAttraction() throws Exception {
        when(catalogMapper.findDetail(42L, null)).thenReturn(new AttractionCatalogMapper.DetailRow(
                42L, "검증 미술관", 26L, "부산", 14, "문화시설", "부산", null,
                new java.math.BigDecimal("35.16"), new java.math.BigDecimal("129.16"),
                null, null, null, "INDOOR", false, 0L));
        when(catalogMapper.findImageUrls(42L)).thenReturn(java.util.List.of("https://example.com/test.png"));

        mvc.perform(get("/api/v1/attractions/42"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.name").value("검증 미술관"))
                .andExpect(jsonPath("$.data.environmentType").value("INDOOR"))
                .andExpect(jsonPath("$.data.imageUrls[0]").value("https://example.com/test.png"))
                .andExpect(jsonPath("$.data.bookmarked").value(false));
        mvc.perform(get("/api/v1/attractions/43"))
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("ATTRACTION_NOT_FOUND"));
        mvc.perform(get("/api/v1/attractions/0"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void defaultsPublicAttractionSearchToPopularityAndAllowsExplicitNameOrder() throws Exception {
        mvc.perform(get("/api/v1/attractions")).andExpect(status().isOk());
        org.mockito.Mockito.verify(catalogMapper).count(new AttractionSearch(null, null, null, null, false, true, 24, 0L));

        mvc.perform(get("/api/v1/attractions").param("sort", "name,asc")).andExpect(status().isOk());
        org.mockito.Mockito.verify(catalogMapper).count(new AttractionSearch(null, null, null, null, false, false, 24, 0L));
    }

    @Test
    void searchesPublicAttractionsWithV11EnvironmentFilter() throws Exception {
        var query = new AttractionSearch(26L, 14, "미술관", EnvironmentType.INDOOR, true, false, 2, 2L);
        when(catalogMapper.count(query)).thenReturn(5L);
        when(catalogMapper.findPage(query, null)).thenReturn(java.util.List.of(new AttractionSummary(
                101L, "시립미술관", 14, "부산", new java.math.BigDecimal("35.168"),
                new java.math.BigDecimal("129.137"), "INDOOR", null, false)));

        mvc.perform(get("/api/v1/attractions").param("regionId", "26").param("typeId", "14")
                        .param("keyword", " 미술관 ").param("environmentType", "INDOOR")
                        .param("sort", "name,desc").param("page", "1").param("size", "2"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data.content[0].environmentType").value("INDOOR"))
                .andExpect(jsonPath("$.data.content[0].bookmarked").value(false))
                .andExpect(jsonPath("$.data.totalPages").value(3))
                .andExpect(jsonPath("$.data.hasNext").value(true));
    }

    @Test
    void servesRegionAndAttractionTypeOptionsWithoutLogin() throws Exception {
        when(catalogMapper.findRegions(26L)).thenReturn(java.util.List.of(
                new AttractionCatalogMapper.Region(27L, 26L, "TEST-27", "하위 지역", 2)));
        when(catalogMapper.findTypes()).thenReturn(java.util.List.of(
                new AttractionCatalogMapper.AttractionType(14, "문화시설", null)));
        mvc.perform(get("/api/v1/regions").param("parentRegionId", "26"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].parentRegionId").value(26));
        mvc.perform(get("/api/v1/attraction-types"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.data[0].typeId").value(14));
    }

    @Test
    void rejectsInvalidAttractionSearchParametersBeforeQuerying() throws Exception {
        mvc.perform(get("/api/v1/attractions").param("size", "101"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/attractions").param("environmentType", "INVALID"))
                .andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/attractions").param("sort", "unknown,asc"))
                .andExpect(status().isBadRequest());
        verifyNoInteractions(catalogMapper);
    }

    private void stubActiveLoginMember() {
        when(loginMapper.findByLoginId("traveluser")).thenReturn(
                new LoginMember(101, "여행자", "USER", "ACTIVE", passwordEncoder.encode("Example1234!")));
    }

    private static final String SIGNUP_REQUEST = """
            {
              "loginId": "traveluser",
              "password": "Example1234!",
              "passwordConfirm": "Example1234!",
              "email": "traveluser@example.com",
              "nickname": "여행자",
              "termsAgreed": true,
              "emailVerificationCode": "0123456789abcdef0123456789abcdef"
            }
            """;

    @Test
    void signsUpWithHashedPasswordAndPrivateDefaultIsland() throws Exception {
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(), anyList(), anyString())).thenReturn(1L);
        when(signupMapper.markEmailVerified(101L)).thenReturn(1);
        when(signupMapper.insertMember(anyMap())).thenAnswer(call -> {
            Map<String, Object> row = call.getArgument(0);
            assertTrue(passwordEncoder.matches("Example1234!", (String) row.get("passwordHash")));
            row.put("memberId", 101L);
            return 1;
        });
        when(signupMapper.insertDefaultIsland(anyMap())).thenAnswer(call -> {
            Map<String, Object> row = call.getArgument(0);
            assertEquals(101L, row.get("memberId"));
            assertEquals(10, row.get("width"));
            assertEquals(10, row.get("height"));
            row.put("islandId", 201L);
            return 1;
        });

        mvc.perform(post("/api/v1/auth/signup").contentType("application/json").content(SIGNUP_REQUEST))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.data.memberId").value(101))
                .andExpect(jsonPath("$.data.island.islandId").value(201))
                .andExpect(jsonPath("$.data.island.visibility").value("PRIVATE"))
                .andExpect(jsonPath("$.data.island.version").value(0));
    }

    @Test
    void rejectsSignupWithoutTermsConsent() throws Exception {
        mvc.perform(post("/api/v1/auth/signup").contentType("application/json")
                        .content(SIGNUP_REQUEST.replace("\"termsAgreed\": true", "\"termsAgreed\": false")))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("TERMS_NOT_AGREED"));
        verifyNoInteractions(signupMapper);
    }

    @Test
    void returnsConflictForDuplicateLoginId() throws Exception {
        when(signupMapper.insertMember(anyMap())).thenThrow(new DuplicateKeyException("duplicate",
                new SQLIntegrityConstraintViolationException("Duplicate entry 'traveluser' for key 'members.login_id'")));

        mvc.perform(post("/api/v1/auth/signup").contentType("application/json").content(SIGNUP_REQUEST))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("DUPLICATE_LOGIN_ID"));
    }

    @Test
    void servesOpenApiContract() throws Exception {
        mvc.perform(get("/openapi.yaml"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.openapi").value("3.0.3"))
                .andExpect(jsonPath("$.servers[0].url").value("/api/v1"));
    }

    @Test
    void servesSwaggerUi() throws Exception {
        mvc.perform(get("/swagger-ui.html"))
                .andExpect(status().is3xxRedirection())
                .andExpect(redirectedUrl("/swagger-ui/index.html"));
        mvc.perform(get("/swagger-ui/index.html"))
                .andExpect(status().isOk())
                .andExpect(content().string(containsString("Swagger UI")));
        mvc.perform(get("/swagger-ui/swagger-ui-bundle.js"))
                .andExpect(status().isOk());
    }

    @Test
    void swaggerUiUsesRepositoryContract() throws Exception {
        mvc.perform(get("/v3/api-docs/swagger-config"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.url").value("/openapi.yaml"));
    }

    @Test
    void healthEndpointIsPublic() throws Exception {
        mvc.perform(get("/actuator/health"))
                .andExpect(status().isOk());
    }

    @Test
    void privateApiRequiresAuthentication() throws Exception {
        mvc.perform(get("/api/v1/members/me"))
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.code").value("UNAUTHORIZED"));
    }

    @Test
    void allowsPreflightForConfiguredFrontend() throws Exception {
        mvc.perform(options("/api/v1/members/me")
                        .header("Origin", "http://localhost:5173")
                        .header("Access-Control-Request-Method", "GET"))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "http://localhost:5173"));
    }

    @Test
    void rejectsNoticeCreationForUnauthenticatedAndNonAdminRequests() throws Exception {
        var payload = """
                {"title":"공지","content":"본문"}
                """;
        mvc.perform(post("/api/v1/admin/notices").contentType("application/json").content(payload))
                .andExpect(status().isUnauthorized());
        mvc.perform(post("/api/v1/admin/notices").header("Authorization", "Bearer " + activeAccessToken())
                        .contentType("application/json").content(payload))
                .andExpect(status().isForbidden());
    }

    @Test
    void memberModerationRequiresAdmin() throws Exception {
        String path = "/api/v1/admin/members/7/status";
        String payload = """
                {"status":"SUSPENDED"}
                """;
        mvc.perform(patch(path).contentType("application/json").content(payload))
                .andExpect(status().isUnauthorized());
        mvc.perform(patch(path).header("Authorization", "Bearer " + activeAccessToken())
                        .contentType("application/json").content(payload))
                .andExpect(status().isForbidden());
    }

    @Test
    void guestCanReadKoreanWeatherWithinRateLimit() throws Exception {
        String path = "/api/v1/external/weather";
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(), anyList())).thenReturn(1L, 31L);
        mvc.perform(get(path).param("latitude", "35.16").param("longitude", "129.16")).andExpect(status().isOk());
        mvc.perform(get(path).param("latitude", "35.16").param("longitude", "129.16"))
                .andExpect(status().isTooManyRequests()).andExpect(jsonPath("$.code").value("RATE_LIMIT_EXCEEDED"));
        mvc.perform(get(path).param("latitude", "48.85").param("longitude", "2.35")).andExpect(status().isBadRequest());
        mvc.perform(get("/api/v1/transport/ktx")).andExpect(status().isUnauthorized());
    }

    @Test
    void imageImportRequiresLoginAndRejectsInternalAddresses() throws Exception {
        String path = "/api/v1/media/images/from-url";
        String payload = "{\"url\":\"%s\",\"visibility\":\"PUBLIC\"}";
        mvc.perform(post(path).contentType("application/json").content(payload.formatted("https://example.com/a.png")))
                .andExpect(status().isUnauthorized());
        String bearer = "Bearer " + activeAccessToken();
        for (String url : java.util.List.of("http://127.0.0.1/a.png", "http://169.254.169.254/latest/meta-data", "file:///etc/passwd",
                "http://[::1]/a.png", "http://2130706433/a.png", "https://example.com:6379/a.png")) {
            mvc.perform(post(path).header("Authorization", bearer).contentType("application/json").content(payload.formatted(url)))
                    .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_IMAGE_URL"));
        }
        mvc.perform(post(path).header("Authorization", bearer).contentType("application/json").content(payload.formatted("http://localhost/a.png")))
                .andExpect(status().isUnprocessableContent()).andExpect(jsonPath("$.code").value("IMAGE_DOWNLOAD_FAILED"));
    }

    @Test
    void transportRecommendationRequiresLoginAndValidLocationAndTime() throws Exception {
        String path = "/api/v1/transport/recommendations";
        String payload = """
                {"origin":{"latitude":%s,"longitude":126.9707},"destination":{"latitude":35.1151,"longitude":129.0414},
                 "date":"2020-01-01","time":"09:00","mode":"DEPART_AFTER"}
                """;
        mvc.perform(post(path).contentType("application/json").content(payload.formatted("37.5547")))
                .andExpect(status().isUnauthorized());
        String bearer = "Bearer " + activeAccessToken();
        mvc.perform(post(path).header("Authorization", bearer).contentType("application/json").content(payload.formatted("0")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("VALIDATION_FAILED"));
        mvc.perform(post(path).header("Authorization", bearer).contentType("application/json").content(payload.formatted("37.5547")))
                .andExpect(status().isBadRequest()).andExpect(jsonPath("$.code").value("INVALID_TRANSPORT_QUERY"));
    }
}
