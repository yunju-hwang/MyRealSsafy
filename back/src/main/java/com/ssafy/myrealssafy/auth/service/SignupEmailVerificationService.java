package com.ssafy.myrealssafy.auth.service;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.util.HexFormat;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class SignupEmailVerificationService {
    private static final Duration CODE_TTL = Duration.ofMinutes(10);
    private static final Duration RESEND_INTERVAL = Duration.ofMinutes(1);
    private static final RedisScript<Long> RATE_LIMIT = RedisScript.of("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then redis.call('EXPIRE', KEYS[1], 60) end
            return count
            """, Long.class);
    private static final RedisScript<Long> CONSUME_CODE = RedisScript.of("""
            if redis.call('GET', KEYS[1]) == ARGV[1] then
                return redis.call('DEL', KEYS[1])
            end
            return 0
            """, Long.class);

    private final StringRedisTemplate redis;
    private final PasswordResetMail mail;
    private final String prefix;

    SignupEmailVerificationService(StringRedisTemplate redis, PasswordResetMail mail,
                                   @Value("${app.auth.redis-key-prefix}") String prefix) {
        this.redis = redis;
        this.mail = mail;
        this.prefix = prefix;
    }

    public void request(String email, String address) {
        mail.requireConfigured();
        String key = codeKey(email);
        try {
            Long count = redis.execute(RATE_LIMIT, List.of(prefix + ":auth:signup-email-rate:" + address));
            if (count == null) throw unavailable();
            if (count > 5) throw rateLimited();
            if (!Boolean.TRUE.equals(redis.opsForValue().setIfAbsent(key + ":cooldown", "1", RESEND_INTERVAL))) {
                throw rateLimited();
            }
            String code = UUID.randomUUID().toString().replace("-", "");
            // 원본 코드는 메일로만 전달하고, Redis에는 이메일과 코드의 해시를 남긴다.
            redis.opsForValue().set(key, digest(code), CODE_TTL);
            try {
                mail.sendSignupVerification(email, code);
            } catch (ApiException ex) {
                // 받지 못한 코드를 지우고, 1분을 기다리지 않고 바로 다시 요청할 수 있게 한다.
                redis.delete(List.of(key, key + ":cooldown"));
                throw ex;
            }
        } catch (DataAccessException ex) {
            throw unavailable();
        }
    }

    void verify(String email, String code) {
        Long consumed;
        try {
            consumed = redis.execute(CONSUME_CODE, List.of(codeKey(email)), digest(code));
        } catch (DataAccessException ex) {
            throw unavailable();
        }
        if (consumed == null) throw unavailable();
        if (consumed != 1L) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_EMAIL_VERIFICATION_CODE", "이메일 인증 코드가 올바르지 않거나 만료되었습니다.");
        }
    }

    private String codeKey(String email) {
        return prefix + ":auth:signup-email:" + digest(email.toLowerCase(Locale.ROOT));
    }

    private static String digest(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static ApiException rateLimited() {
        return new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED", "잠시 후 다시 시도해 주세요.");
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "이메일 인증 서비스를 이용할 수 없습니다.");
    }
}
