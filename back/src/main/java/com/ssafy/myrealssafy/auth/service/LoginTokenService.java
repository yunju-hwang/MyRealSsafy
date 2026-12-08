package com.ssafy.myrealssafy.auth.service;

import com.ssafy.myrealssafy.auth.mapper.LoginMapper;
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

    private static final RedisScript<Long> ROTATE_SESSION = RedisScript.of("""
            local stored = redis.call('GET', KEYS[1])
            if not stored or redis.call('PTTL', KEYS[1]) <= 0 then return 0 end
            local session = cjson.decode(stored)
            if session.tokenHash ~= ARGV[1] then return 0 end
            session.tokenHash = ARGV[2]
            redis.call('SET', KEYS[1], cjson.encode(session), 'KEEPTTL')
            return 1
            """, Long.class);

    private static final RedisScript<Long> REVOKE_SESSION = RedisScript.of("""
            redis.call('DEL', KEYS[1])
            return redis.call('SREM', KEYS[2], ARGV[1])
            """, Long.class);

    private static final RedisScript<Long> REVOKE_ALL_SESSIONS = RedisScript.of("""
            for _, sessionId in ipairs(redis.call('SMEMBERS', KEYS[1])) do
                redis.call('DEL', ARGV[1] .. sessionId)
            end
            redis.call('DEL', KEYS[1])
            return 1
            """, Long.class);

    private final StringRedisTemplate redis;
    private final JsonMapper json;
    private final LoginMapper mapper;
    private final byte[] secret;
    private final String prefix;

    public LoginTokenService(StringRedisTemplate redis, JsonMapper json, LoginMapper mapper,
                             @Value("${app.auth.jwt-secret}") String secret,
                             @Value("${app.auth.redis-key-prefix}") String prefix) {
        this.redis = redis;
        this.json = json;
        this.mapper = mapper;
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
                    sessionKey(memberId, sessionId),
                    memberSessionsKey(memberId)),
                    storedSession, String.valueOf(REFRESH_TTL.toSeconds()), sessionId);
            if (!Long.valueOf(1).equals(saved)) {
                throw unavailable();
            }
        } catch (DataAccessException exception) {
            throw unavailable();
        }
        return new Tokens(access, refresh);
    }

    public RefreshedTokens refresh(String presentedToken) {
        if (secret.length < 32) {
            throw unavailable();
        }
        Instant now = Instant.ofEpochSecond(Instant.now().getEpochSecond());
        VerifiedClaims claims = verifyToken(presentedToken, "refresh", now);
        String role = mapper.findActiveRole(claims.memberId());
        if (role == null) {
            throw revoked();
        }

        // 기존 세션의 만료 시각을 유지하고, 세션 종료 직전이면 Access Token도 함께 만료시킨다.
        Duration remaining = Duration.between(now, claims.expiresAt());
        Duration accessTtl = remaining.compareTo(ACCESS_TTL) < 0 ? remaining : ACCESS_TTL;
        String access = sign(claims.memberId(), role, claims.sessionId(), "access", now, accessTtl);
        String refresh = sign(claims.memberId(), role, claims.sessionId(), "refresh", now, remaining);

        // 같은 쿠키로 동시에 요청해도 해시 비교와 교체를 통과하는 요청은 하나뿐이다.
        try {
            Long updated = redis.execute(ROTATE_SESSION, List.of(sessionKey(claims.memberId(), claims.sessionId())),
                    sha256(presentedToken), sha256(refresh));
            if (!Long.valueOf(1).equals(updated)) {
                throw revoked();
            }
        } catch (DataAccessException exception) {
            throw unavailable();
        }
        return new RefreshedTokens(access, refresh, accessTtl, remaining);
    }

    public AccessSession authenticateAccessToken(String token) {
        if (secret.length < 32) {
            throw unavailable();
        }
        VerifiedClaims claims = verifyToken(token, "access", Instant.now());
        try {
            if (!Boolean.TRUE.equals(redis.hasKey(sessionKey(claims.memberId(), claims.sessionId())))) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "SESSION_REVOKED", "로그인 세션이 종료되었습니다.");
            }
        } catch (DataAccessException exception) {
            throw unavailable();
        }
        String role = mapper.findActiveRole(claims.memberId());
        if (role == null) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, "SESSION_REVOKED", "로그인 세션이 종료되었습니다.");
        }
        return new AccessSession(claims.memberId(), claims.sessionId(), role);
    }

    public void revoke(AccessSession session) {
        // 현재 Access Token에 묶인 세션만 삭제하고 회원별 목록에서도 제거한다.
        try {
            redis.execute(REVOKE_SESSION, List.of(sessionKey(session.memberId(), session.sessionId()),
                    memberSessionsKey(session.memberId())), session.sessionId());
        } catch (DataAccessException exception) {
            throw unavailable();
        }
    }

    public void revokeAll(long memberId) {
        try {
            Long result = redis.execute(REVOKE_ALL_SESSIONS, List.of(memberSessionsKey(memberId)),
                    sessionKey(memberId, ""));
            if (!Long.valueOf(1).equals(result)) {
                throw unavailable();
            }
        } catch (DataAccessException exception) {
            throw unavailable();
        }
    }

    private VerifiedClaims verifyToken(String token, String purpose, Instant now) {
        if (token == null || token.length() > 4096) {
            throw invalidToken();
        }
        String[] parts = token.split("\\.", -1);
        if (parts.length != 3 || !HEADER.equals(parts[0])) {
            throw invalidToken();
        }

        try {
            var decoder = Base64.getUrlDecoder();
            if (!MessageDigest.isEqual(signature(parts[0] + "." + parts[1]), decoder.decode(parts[2]))) {
                throw invalidToken();
            }
            var claims = json.readTree(decoder.decode(parts[1]));
            if (!"myrealssafy".equals(claims.path("iss").asString())
                    || !purpose.equals(claims.path("tokenType").asString())
                    || !claims.path("exp").isIntegralNumber()) {
                throw invalidToken();
            }
            long memberId = Long.parseLong(claims.path("sub").asString());
            String sessionId = UUID.fromString(claims.path("sid").asString()).toString();
            Instant expiresAt = Instant.ofEpochSecond(claims.path("exp").asLong());
            if (memberId <= 0) {
                throw invalidToken();
            }
            if (!expiresAt.isAfter(now)) {
                throw new ApiException(HttpStatus.UNAUTHORIZED, "TOKEN_EXPIRED", "토큰이 만료되었습니다.");
            }
            return new VerifiedClaims(memberId, sessionId, expiresAt);
        } catch (IllegalArgumentException | java.time.DateTimeException | tools.jackson.core.JacksonException exception) {
            throw invalidToken();
        }
    }

    private String sessionKey(long memberId, String sessionId) {
        return prefix + ":auth:refresh:" + memberId + ":" + sessionId;
    }

    private String memberSessionsKey(long memberId) {
        return prefix + ":auth:sessions:" + memberId;
    }

    private static ApiException invalidToken() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_TOKEN", "유효하지 않은 인증 토큰입니다.");
    }

    private static ApiException revoked() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "REFRESH_TOKEN_REVOKED", "로그인 세션이 종료되었습니다.");
    }

    private String sign(long memberId, String role, String sessionId, String purpose, Instant issuedAt, Duration ttl) {
        String payload = encode(json.writeValueAsString(Map.of(
                "iss", "myrealssafy", "sub", Long.toString(memberId), "sid", sessionId,
                "role", role, "tokenType", purpose, "jti", UUID.randomUUID().toString(), "iat", issuedAt.getEpochSecond(),
                "exp", issuedAt.plus(ttl).getEpochSecond())));
        String unsigned = HEADER + "." + payload;
        return unsigned + "." + BASE64_URL.encodeToString(signature(unsigned));
    }

    private byte[] signature(String unsigned) {
        try {
            Mac signer = Mac.getInstance("HmacSHA256");
            signer.init(new SecretKeySpec(secret, "HmacSHA256"));
            return signer.doFinal(unsigned.getBytes(StandardCharsets.UTF_8));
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
                "인증 서비스를 이용할 수 없습니다. 잠시 후 다시 시도해 주세요.");
    }

    private record VerifiedClaims(long memberId, String sessionId, Instant expiresAt) {}

    public record AccessSession(long memberId, String sessionId, String role) {}

    public record RefreshedTokens(String accessToken, String refreshToken, Duration accessTtl, Duration refreshTtl) {}

    public record Tokens(String accessToken, String refreshToken) {}
}
