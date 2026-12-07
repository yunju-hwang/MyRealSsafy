package com.ssafy.myrealssafy.auth.service;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import javax.crypto.Mac;
import javax.crypto.spec.SecretKeySpec;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

@Service
public class LoginTokenService {

    public static final Duration ACCESS_TTL = Duration.ofMinutes(30);
    public static final Duration REFRESH_TTL = Duration.ofDays(7);

    private static final Base64.Encoder BASE64_URL = Base64.getUrlEncoder().withoutPadding();
    private static final String HEADER = encode("{\"alg\":\"HS256\",\"typ\":\"JWT\"}");
    private static final RedisScript<Long> SAVE_SESSION = RedisScript.of("""
            redis.call('SADD', KEYS[2], ARGV[3])
            redis.call('EXPIRE', KEYS[2], ARGV[2])
            return redis.call('SET', KEYS[1], ARGV[1], 'EX', ARGV[2]) and 1
            """, Long.class);

    private final StringRedisTemplate redis;
    private final JsonMapper json;
    private final byte[] secret;
    private final String prefix;

    public LoginTokenService(StringRedisTemplate redis, JsonMapper json,
                             @Value("${app.auth.jwt-secret}") String secret,
                             @Value("${app.auth.redis-key-prefix}") String prefix) {
        this.redis = redis;
        this.json = json;
        this.secret = secret.getBytes(StandardCharsets.UTF_8);
        this.prefix = prefix;
    }

    public Tokens issue(long memberId, String role) {
        if (secret.length < 32) {
            throw unavailable();
        }

        Instant issuedAt = Instant.now();
        String sessionId = UUID.randomUUID().toString();
        String access = sign(memberId, role, sessionId, "access", issuedAt, ACCESS_TTL);
        String refresh = sign(memberId, role, sessionId, "refresh", issuedAt, REFRESH_TTL);
        String storedSession = json.writeValueAsString(Map.of(
                "memberId", memberId, "sessionId", sessionId, "tokenHash", sha256(refresh),
                "issuedAt", issuedAt.toString(), "expiresAt", issuedAt.plus(REFRESH_TTL).toString()));

        // 한 스크립트에서 세션과 회원별 목록을 등록하고, 저장 성공 후에만 토큰을 반환한다.
        try {
            Long saved = redis.execute(SAVE_SESSION, List.of(
                    prefix + ":auth:refresh:" + memberId + ":" + sessionId,
                    prefix + ":auth:sessions:" + memberId),
                    storedSession, String.valueOf(REFRESH_TTL.toSeconds()), sessionId);
            if (!Long.valueOf(1).equals(saved)) {
                throw unavailable();
            }
        } catch (DataAccessException exception) {
            throw unavailable();
        }
        return new Tokens(access, refresh);
    }

    private String sign(long memberId, String role, String sessionId, String purpose, Instant issuedAt, Duration ttl) {
        String payload = encode(json.writeValueAsString(Map.of(
                "iss", "myrealssafy", "sub", Long.toString(memberId), "sid", sessionId,
                "role", role, "tokenType", purpose, "iat", issuedAt.getEpochSecond(),
                "exp", issuedAt.plus(ttl).getEpochSecond())));
        String unsigned = HEADER + "." + payload;
        try {
            Mac signer = Mac.getInstance("HmacSHA256");
            signer.init(new SecretKeySpec(secret, "HmacSHA256"));
            return unsigned + "." + BASE64_URL.encodeToString(signer.doFinal(unsigned.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("JWT 서명을 생성할 수 없습니다.", exception);
        }
    }

    private static String encode(String value) {
        return BASE64_URL.encodeToString(value.getBytes(StandardCharsets.UTF_8));
    }

    private static String sha256(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException exception) {
            throw new IllegalStateException("토큰 해시를 생성할 수 없습니다.", exception);
        }
    }

    private static ApiException unavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE",
                "지금은 로그인할 수 없습니다. 잠시 후 다시 시도해 주세요.");
    }

    public record Tokens(String accessToken, String refreshToken) {}
}
