package com.ssafy.myrealssafy;

import com.ssafy.myrealssafy.auth.dto.LoginRequest;
import com.ssafy.myrealssafy.auth.dto.SignupRequest;
import com.ssafy.myrealssafy.auth.service.LoginService;
import com.ssafy.myrealssafy.auth.service.LoginTokenService;
import com.ssafy.myrealssafy.auth.service.SignupService;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.util.Base64;
import java.util.List;
import java.util.UUID;
import java.util.concurrent.TimeUnit;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.ActiveProfiles;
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

    @Test
    void rotatesTokenOnceAndPreservesRedisTtl() {
        String loginId = "refresh-" + UUID.randomUUID().toString().substring(0, 12);
        String password = "Example1234!";
        var member = signup.signup(new SignupRequest(
                loginId, password, password, loginId + "@example.com", loginId, true));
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
}
