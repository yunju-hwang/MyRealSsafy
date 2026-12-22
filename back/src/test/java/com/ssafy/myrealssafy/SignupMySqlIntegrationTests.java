package com.ssafy.myrealssafy;

import com.ssafy.myrealssafy.auth.dto.SignupRequest;
import com.ssafy.myrealssafy.auth.service.SignupService;
import com.ssafy.myrealssafy.auth.service.SignupEmailVerificationService;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_TESTS", matches = "true")
@Transactional
class SignupMySqlIntegrationTests {

    @Autowired
    private SignupService signupService;

    @MockitoBean
    private SignupEmailVerificationService verification;

    @Autowired
    private JdbcTemplate jdbc;

    @Test
    void storesMemberAndPrivateDefaultIslandTogether() {
        // 테스트가 끝나면 테스트 트랜잭션을 롤백해 개발 DB에 회원을 남기지 않는다.
        String suffix = UUID.randomUUID().toString().substring(0, 12);
        String loginId = "signup-" + suffix;
        var result = signupService.signup(new SignupRequest(
                loginId, "Example1234!", "Example1234!",
                loginId + "@example.com", loginId, true, "0123456789abcdef0123456789abcdef"));

        assertEquals(loginId, jdbc.queryForObject(
                "SELECT login_id FROM members WHERE member_id = ?", String.class, result.memberId()));
        assertEquals(1, jdbc.queryForObject("""
                SELECT COUNT(*) FROM islands
                WHERE island_id = ? AND member_id = ?
                  AND grid_width = 10 AND grid_height = 10 AND is_public = FALSE
                """, Integer.class, result.island().islandId(), result.memberId()));
    }
}
