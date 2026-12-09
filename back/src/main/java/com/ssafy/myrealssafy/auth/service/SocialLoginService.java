package com.ssafy.myrealssafy.auth.service;

import com.ssafy.myrealssafy.auth.service.SocialOAuthClient.Provider;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.net.URI;
import java.time.Duration;
import java.util.UUID;
import java.util.regex.Pattern;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class SocialLoginService {
    public static final Duration STATE_TTL = Duration.ofMinutes(5);
    private static final Pattern NONCE = Pattern.compile("[a-f0-9]{32}");

    private final SocialOAuthClient client;
    private final SocialLoginAccounts accounts;
    private final StringRedisTemplate redis;
    private final String prefix;

    SocialLoginService(SocialOAuthClient client, SocialLoginAccounts accounts, StringRedisTemplate redis,
                       @Value("${app.auth.redis-key-prefix}") String prefix) {
        this.client = client;
        this.accounts = accounts;
        this.redis = redis;
        this.prefix = prefix;
    }

    public Authorization authorize(String providerName, boolean termsAgreed) {
        Provider provider = provider(providerName);
        String state = nonce();
        String browserKey = nonce();
        URI url = client.authorize(provider, state);
        try {
            redis.opsForValue().set(redisKey(provider, state, browserKey), Boolean.toString(termsAgreed), STATE_TTL);
        } catch (DataAccessException ex) {
            throw sessionUnavailable();
        }
        return new Authorization(url, browserKey);
    }

    public String callback(String providerName, String state, String browserKey, String code, String error) {
        Provider provider = provider(providerName);
        if (!validNonce(state) || !validNonce(browserKey)) throw invalidState();
        String terms;
        try {
            // 원래 브라우저에만 있는 쿠키를 조합하고, 한 번 사용한 state는 즉시 폐기한다.
            terms = redis.opsForValue().getAndDelete(redisKey(provider, state, browserKey));
        } catch (DataAccessException ex) {
            throw sessionUnavailable();
        }
        if (terms == null) throw invalidState();
        if (error != null || code == null || code.isBlank() || code.length() > 2048) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SOCIAL_AUTH_CANCELLED", "소셜 인증을 완료하지 못했습니다.");
        }
        return accounts.login(provider.name(), client.exchange(provider, code, state), Boolean.parseBoolean(terms));
    }

    private String redisKey(Provider provider, String state, String browserKey) {
        return prefix + ":social:state:" + provider + ":" + state + ":" + browserKey;
    }

    private static Provider provider(String name) {
        try {
            return Provider.valueOf(name);
        } catch (IllegalArgumentException ex) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "지원하지 않는 소셜 로그인 제공자입니다.");
        }
    }

    private static boolean validNonce(String value) {
        return value != null && NONCE.matcher(value).matches();
    }

    private static String nonce() {
        return UUID.randomUUID().toString().replace("-", "");
    }

    private static ApiException invalidState() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_OAUTH_STATE", "소셜 인증 요청이 유효하지 않습니다. 다시 로그인해 주세요.");
    }

    private static ApiException sessionUnavailable() {
        return new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "인증 서비스를 이용할 수 없습니다.");
    }

    public record Authorization(URI authorizationUrl, String browserKey) {}
}
