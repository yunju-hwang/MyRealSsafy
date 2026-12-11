package com.ssafy.myrealssafy.auth.service;

import com.ssafy.myrealssafy.auth.dto.SignupRequest;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest(properties = {
        "spring.ai.model.embedding=none",
        "app.auth.jwt-secret=synthetic-test-secret-0123456789abcdef",
        "app.auth.redis-key-prefix=myrealssafy:test:signup-email"
})
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
@EnabledIfEnvironmentVariable(named = "RUN_AUTH_INTEGRATION_TESTS", matches = "true")
class SignupEmailVerificationIntegrationTests {
    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JsonMapper json;
    @Autowired private SignupService signup;
    @Autowired private SignupEmailVerificationService verification;
    @MockitoBean private PasswordResetMail mail;

    @Test
    void consumesCodeOnceAndMarksTheMatchingEmailAsVerified() throws Exception {
        String login = "mailtest-" + UUID.randomUUID().toString().substring(0, 12);
        String email = login + "@example.com";
        mvc.perform(post("/api/v1/auth/signup/email-verification")
                        .with(request -> {
                            request.setRemoteAddr(login);
                            return request;
                        })
                        .contentType("application/json")
                        .content(json.writeValueAsString(new Email(email))))
                .andExpect(status().isAccepted());

        var sent = ArgumentCaptor.forClass(String.class);
        verify(mail).sendSignupVerification(eq(email), sent.capture());
        String code = sent.getValue();
        assertTrue(code.matches("[a-f0-9]{32}"));
        assertThrows(ApiException.class, () -> verification.verify("different-" + email, code));

        String password = "TestPassword123!";
        var member = signup.signup(new SignupRequest(login, password, password, email, login, true, code));
        assertEquals(Boolean.TRUE, jdbc.queryForObject("SELECT email_verified FROM members WHERE member_id = ?",
                Boolean.class, member.memberId()));
        assertThrows(ApiException.class, () -> verification.verify(email, code));
    }

    private record Email(String email) {}
}
