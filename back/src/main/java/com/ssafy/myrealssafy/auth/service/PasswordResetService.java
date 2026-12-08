package com.ssafy.myrealssafy.auth.service;

import com.ssafy.myrealssafy.auth.mapper.LoginMapper;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
public class PasswordResetService {

    private static final Duration TOKEN_TTL = Duration.ofMinutes(10);
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final RedisScript<Long> COUNT_REQUEST = RedisScript.of("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then redis.call('EXPIRE', KEYS[1], 60) end
            return count
            """, Long.class);

    private final LoginMapper mapper;
    private final StringRedisTemplate redis;
    private final PasswordEncoder encoder;
    private final LoginTokenService sessions;
    private final PasswordResetMail mail;
    private final JsonMapper json;
    private final String prefix;

    public PasswordResetService(LoginMapper mapper, StringRedisTemplate redis, PasswordEncoder encoder,
                                LoginTokenService sessions, PasswordResetMail mail, JsonMapper json,
                                @Value("${app.auth.redis-key-prefix}") String prefix) {
        this.mapper = mapper;
        this.redis = redis;
        this.encoder = encoder;
        this.sessions = sessions;
        this.mail = mail;
        this.json = json;
        this.prefix = prefix;
    }

    public void request(String email, String address) {
        mail.requireConfigured();
        try {
            Long count = redis.execute(COUNT_REQUEST, List.of(prefix + ":auth:reset-rate:" + address));
            if (count == null) {
                throw unavailable();
            }
            if (count > 5) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED", "잠시 후 다시 시도해 주세요.");
            }

            var account = mapper.findResetAccount(email);
            if (account == null || !Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(
                    prefix + ":auth:reset-cooldown:" + account.memberId(), "1", Duration.ofMinutes(1)))) {
                return;
            }
            byte[] bytes = new byte[32];
            RANDOM.nextBytes(bytes);
            String token = Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
            // 원본 토큰은 이메일로만 전달하고 Redis에는 토큰 해시로 조회할 정보만 저장한다.
            redis.opsForValue().set(tokenKey(token), json.writeValueAsString(
                    new ResetGrant(account.memberId(), digest(account.passwordHash()))), TOKEN_TTL);
            mail.send(account.email(), token);
        } catch (DataAccessException exception) {
            throw unavailable();
        }
    }

    @Transactional
    public void reset(String token, String password, String confirmation) {
        if (!password.equals(confirmation)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_MISMATCH", "새 비밀번호 확인이 일치하지 않습니다.");
        }
        if (password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "비밀번호는 UTF-8 기준 72바이트 이하여야 합니다.");
        }

        String stored;
        try {
            // 조회와 제거를 원자적으로 수행해 동시에 제출해도 한 요청만 토큰을 소비한다.
            stored = redis.opsForValue().getAndDelete(tokenKey(token));
        } catch (DataAccessException exception) {
            throw unavailable();
        }
        if (stored == null) {
            throw invalidToken();
        }
        var grant = json.readValue(stored, ResetGrant.class);
        String currentHash = mapper.findActivePasswordHash(grant.memberId());
        // 발급 이후 이미 비밀번호를 변경했다면 남아 있는 재설정 링크도 거부한다.
        if (currentHash == null || !digest(currentHash).equals(grant.passwordFingerprint())
                || mapper.updatePassword(grant.memberId(), currentHash, encoder.encode(password)) != 1) {
            throw invalidToken();
        }
        sessions.revokeAll(grant.memberId());
    }

    private String tokenKey(String token) {
        return prefix + ":auth:reset:" + digest(token);
    }

    private static String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    private static ApiException invalidToken() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_RESET_TOKEN", "만료되었거나 사용할 수 없는 재설정 링크입니다.");
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "잠시 후 다시 시도해 주세요.");
    }

    private record ResetGrant(long memberId, String passwordFingerprint) {}
}
