package com.ssafy.myrealssafy;

import com.ssafy.myrealssafy.auth.dto.ChangePasswordRequest;
import com.ssafy.myrealssafy.auth.dto.LoginRequest;
import com.ssafy.myrealssafy.auth.dto.SignupRequest;
import com.ssafy.myrealssafy.auth.service.LoginService;
import com.ssafy.myrealssafy.auth.service.LoginTokenService;
import com.ssafy.myrealssafy.auth.service.PasswordChangeService;
import com.ssafy.myrealssafy.auth.service.SignupService;
import com.ssafy.myrealssafy.auth.service.SignupEmailVerificationService;
import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.member.service.MemberWithdrawalService;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

@SpringBootTest(properties = {
        "app.auth.jwt-secret=synthetic-test-secret-0123456789abcdef",
        "app.auth.redis-key-prefix=myrealssafy:test:refresh"
})
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "RUN_AUTH_INTEGRATION_TESTS", matches = "true")
@Transactional
class RefreshRedisIntegrationTests {
    private static final String EMAIL_CODE = "0123456789abcdef0123456789abcdef";

    @MockitoBean
    private SignupEmailVerificationService verification;

    @Autowired
    private SignupService signup;

    @Autowired
    private LoginService login;

    @Autowired
    private LoginTokenService tokens;

    @Autowired
    private StringRedisTemplate redis;

    @Autowired
    private JsonMapper json;

    @Autowired
    private PasswordChangeService passwords;

    @Test
    void withdrawsSocialOnlyMemberAndRevokesSession() {
        String nickname = "social-test-" + UUID.randomUUID().toString().substring(0, 12);
        jdbc.update("INSERT INTO members (email, nickname) VALUES (?, ?)", nickname + "@example.com", nickname);
        long memberId = jdbc.queryForObject("SELECT member_id FROM members WHERE nickname = ?", Long.class, nickname);
        jdbc.update("INSERT INTO social_accounts (member_id, provider, provider_user_id) VALUES (?, 'NAVER', ?)",
                memberId, nickname);
        var issued = tokens.issue(memberId, "USER");
        try {
            org.junit.jupiter.api.Assertions.assertDoesNotThrow(() -> tokens.authenticateAccessToken(issued.accessToken()));
            // 확인된 소셜 계정 식별자를 조건으로 회원 정보와 세션을 정리한다.
            withdrawals.withdrawSocial(memberId, "NAVER", nickname);
            assertEquals("WITHDRAWN", jdbc.queryForObject("SELECT status FROM members WHERE member_id = ?", String.class, memberId));
            assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM social_accounts WHERE member_id = ?", Integer.class, memberId));
            assertThrows(ApiException.class, () -> tokens.refresh(issued.refreshToken()));
        } finally {
            tokens.revokeAll(memberId);
        }
    }

    @Test
    void rotatesTokenOnceAndPreservesRedisTtl() {
        String loginId = "refresh-" + UUID.randomUUID().toString().substring(0, 12);
        String password = "Example1234!";
        var member = signup.signup(new SignupRequest(
                loginId, password, password, loginId + "@example.com", loginId, true, EMAIL_CODE));
        String original = login.login(new LoginRequest(loginId, password)).refreshToken();
        String sessionId = json.readTree(Base64.getUrlDecoder().decode(original.split("\\.")[1]))
                .get("sid").asString();

        String memberKey = "myrealssafy:test:refresh:auth:sessions:" + member.memberId();
        String sessionKey = "myrealssafy:test:refresh:auth:refresh:" + member.memberId() + ":" + sessionId;
        try {
            long before = redis.getExpire(sessionKey, TimeUnit.MILLISECONDS);
            assertTrue(before > 0);
            var replacement = tokens.refresh(original);
            long after = redis.getExpire(sessionKey, TimeUnit.MILLISECONDS);
            assertTrue(after > 0 && after <= before);
            assertNotEquals(original, replacement.refreshToken());
            assertEquals("REFRESH_TOKEN_REVOKED",
                    assertThrows(ApiException.class, () -> tokens.refresh(original)).code());
            assertNotEquals(replacement.refreshToken(), tokens.refresh(replacement.refreshToken()).refreshToken());
        } finally {
            // 테스트 세션만 정리하고 회원 데이터는 테스트 트랜잭션이 롤백한다.
            redis.delete(List.of(sessionKey, memberKey));
        }
    }
    @Test
    void logoutRevokesOnlyTheCurrentSession() {
        String loginId = "logout-" + UUID.randomUUID().toString().substring(0, 12);
        String password = "Example1234!";
        var member = signup.signup(new SignupRequest(
                loginId, password, password, loginId + "@example.com", loginId, true, EMAIL_CODE));

        var first = login.login(new LoginRequest(loginId, password));
        var second = login.login(new LoginRequest(loginId, password));
        String firstAccess = first.response().accessToken();
        String secondAccess = second.response().accessToken();
        var firstSession = tokens.authenticateAccessToken(firstAccess);
        var secondSession = tokens.authenticateAccessToken(secondAccess);
        String prefix = "myrealssafy:test:refresh:auth:";
        String memberKey = prefix + "sessions:" + member.memberId();
        String firstKey = prefix + "refresh:" + member.memberId() + ":" + firstSession.sessionId();
        String secondKey = prefix + "refresh:" + member.memberId() + ":" + secondSession.sessionId();
        try {
            tokens.revoke(firstSession);
            assertEquals(false, redis.hasKey(firstKey));
            assertEquals(false, redis.opsForSet().isMember(memberKey, firstSession.sessionId()));
            assertEquals("SESSION_REVOKED",
                    assertThrows(ApiException.class, () -> tokens.authenticateAccessToken(firstAccess)).code());
            assertEquals("REFRESH_TOKEN_REVOKED",
                    assertThrows(ApiException.class, () -> tokens.refresh(first.refreshToken())).code());
            assertEquals(secondSession, tokens.authenticateAccessToken(secondAccess));
        } finally {
            redis.delete(List.of(firstKey, secondKey, memberKey));
        }
    }

    @Test
    void passwordChangeRevokesEverySessionAndRequiresNewPassword() {
        String loginId = "change-" + UUID.randomUUID().toString().substring(0, 12);
        String oldPassword = "Example1234!";
        String newPassword = "Replacement1234!";
        var member = signup.signup(new SignupRequest(
                loginId, oldPassword, oldPassword, loginId + "@example.com", loginId, true, EMAIL_CODE));

        try {
            var first = login.login(new LoginRequest(loginId, oldPassword));
            var second = login.login(new LoginRequest(loginId, oldPassword));
            passwords.change(member.memberId(), new ChangePasswordRequest(oldPassword, newPassword, newPassword));

            assertEquals("SESSION_REVOKED", assertThrows(ApiException.class,
                    () -> tokens.authenticateAccessToken(first.response().accessToken())).code());
            assertEquals("REFRESH_TOKEN_REVOKED", assertThrows(ApiException.class,
                    () -> tokens.refresh(second.refreshToken())).code());
            assertEquals("INVALID_CREDENTIALS", assertThrows(ApiException.class,
                    () -> login.login(new LoginRequest(loginId, oldPassword))).code());
            assertEquals(member.memberId(), login.login(new LoginRequest(loginId, newPassword)).response().member().memberId());
        } finally {
            tokens.revokeAll(member.memberId());
        }
    }

    @Autowired
    private MemberWithdrawalService withdrawals;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void withdrawalErasesAccountDetailsAndPreservesPrivateIsland() {
        String loginId = "withdraw-" + UUID.randomUUID().toString().substring(0, 12);
        String password = "Example1234!";
        String email = loginId + "@example.com";
        var result = signup.signup(new SignupRequest(loginId, password, password, email, loginId, true, EMAIL_CODE));
        long memberId = result.memberId();

        try {
            jdbc.update("UPDATE islands SET is_public = TRUE WHERE member_id = ?", memberId);
            jdbc.update("""
                    INSERT INTO posts (member_id, board_type, title, content)
                    VALUES (?, 'FREE', 'Test post', 'Test content')
                    """, memberId);
            var session = login.login(new LoginRequest(loginId, password));
            withdrawals.withdraw(memberId, password);

            assertEquals(1, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM members
                    WHERE member_id = ? AND status = 'WITHDRAWN' AND deleted_at IS NOT NULL
                      AND login_id IS NULL AND password_hash IS NULL AND email != ? AND nickname != ?
                    """, Integer.class, memberId, email, loginId));
            assertEquals(1, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM islands WHERE member_id = ? AND is_public = FALSE
                    """, Integer.class, memberId));
            assertEquals(1, jdbc.queryForObject("""
                    SELECT COUNT(*) FROM posts WHERE member_id = ? AND status = 'ACTIVE'
                    """, Integer.class, memberId));
            assertEquals("SESSION_REVOKED", assertThrows(ApiException.class,
                    () -> tokens.authenticateAccessToken(session.response().accessToken())).code());
            assertEquals("INVALID_CREDENTIALS", assertThrows(ApiException.class,
                    () -> login.login(new LoginRequest(loginId, password))).code());
        } finally {
            tokens.revokeAll(memberId);
        }
    }
}
