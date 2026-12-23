package com.ssafy.myrealssafy.auth.service;

import com.ssafy.myrealssafy.auth.mapper.SocialLoginMapper;
import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.auth.service.SocialOAuthClient.Provider;
import com.ssafy.myrealssafy.member.service.MemberWithdrawalService;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.net.URI;
import java.time.Duration;
import java.util.List;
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
    private final SocialLoginMapper social;
    private final MemberWithdrawalService withdrawals;

    SocialLoginService(SocialOAuthClient client, SocialLoginAccounts accounts, StringRedisTemplate redis,
                       SocialLoginMapper social, MemberWithdrawalService withdrawals,
                       @Value("${app.auth.redis-key-prefix}") String prefix) {
        this.client = client;
        this.accounts = accounts;
        this.redis = redis;
        this.prefix = prefix;
        this.social = social;
        this.withdrawals = withdrawals;
    }

    public Authorization authorize(String providerName, boolean termsAgreed) {
        Provider provider = provider(providerName);
        return begin(provider, Boolean.toString(termsAgreed), false);
    }

    public Authorization authorizeWithdrawal(String providerName, AccessSession session) {
        Provider provider = provider(providerName);
        if (!social.canWithdraw(session.memberId(), provider.name())) throw accountMismatch();
        return begin(provider, "withdraw:" + session.memberId() + ":" + session.sessionId(), true);
    }

    public Authorization authorizeLink(String providerName, AccessSession session) {
        return begin(provider(providerName), "link:" + session.memberId() + ":" + session.sessionId(), false);
    }

    public Connections connections(AccessSession session) {
        return new Connections(social.findProviders(session.memberId()));
    }

    public Connections confirmLink(AccessSession session, String proof) {
        if (!validNonce(proof)) throw invalidLinkProof();
        String identity = consume(linkKey(session.memberId(), session.sessionId(), proof));
        if (identity == null) throw invalidLinkProof();
        // 배포 전에 발급된 네이버 증표도 기존 5분 유효기간 동안 처리한다.
        String[] binding = identity.split(":", 2);
        String providerName = binding.length == 1 ? Provider.NAVER.name() : provider(binding[0]).name();
        String subject = binding.length == 1 ? binding[0] : binding[1];
        accounts.link(session.memberId(), providerName, subject);
        return connections(session);
    }

    private Authorization begin(Provider provider, String payload, boolean withdrawal) {
        String state = nonce();
        String browserKey = nonce();
        URI url = withdrawal ? client.authorize(provider, state, true) : client.authorize(provider, state);
        store(redisKey(provider, state, browserKey), payload);
        return new Authorization(url, browserKey);
    }

    public Callback callback(String providerName, String state, String browserKey, String code, String error) {
        Provider provider = provider(providerName);
        if (!validNonce(state) || !validNonce(browserKey)) throw invalidState();
        // 브라우저와 제공자가 일치하는 state만 1회 소비한다.
        String payload = consume(redisKey(provider, state, browserKey));
        if (payload == null) throw invalidState();
        if (payload.startsWith("link:")) return callbackLink(provider, state, payload, code, error);
        if (error != null || code == null || code.isBlank() || code.length() > 2048) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "SOCIAL_AUTH_CANCELLED", "소셜 인증을 완료하지 못했습니다.");
        }
        var identity = client.exchange(provider, code, state);
        if (payload.startsWith("withdraw:")) {
            String[] binding = payload.split(":", 3);
            long memberId = Long.parseLong(binding[1]);
            if (!Long.valueOf(memberId).equals(social.findMemberId(provider.name(), identity.subject()))) {
                throw accountMismatch();
            }
            // 콜백에서는 삭제하지 않고 최초 요청 세션에 묶인 탈퇴 확인 증표만 발급한다.
            String proof = nonce();
            store(proofKey(memberId, binding[2], proof), provider.name() + ":" + identity.subject());
            return new Callback(null, proof, null, null);
        }
        return new Callback(accounts.login(provider.name(), identity, Boolean.parseBoolean(payload)), null, null, null);
    }

    private Callback callbackLink(Provider provider, String state, String payload, String code, String error) {
        if (error != null || code == null || code.isBlank() || code.length() > 2048) {
            return new Callback(null, null, null, "SOCIAL_AUTH_CANCELLED");
        }
        try {
            var identity = client.exchange(provider, code, state);
            String[] binding = payload.split(":", 3);
            String proof = nonce();
            store(linkKey(Long.parseLong(binding[1]), binding[2], proof), provider.name() + ":" + identity.subject());
            return new Callback(null, null, proof, null);
        } catch (ApiException ex) {
            return new Callback(null, null, null, ex.code());
        }
    }

    public void confirmWithdrawal(AccessSession session, String proof) {
        if (!validNonce(proof)) throw invalidProof();
        String boundIdentity = consume(proofKey(session.memberId(), session.sessionId(), proof));
        if (boundIdentity == null) throw invalidProof();
        String[] identity = boundIdentity.split(":", 2);
        withdrawals.withdrawSocial(session.memberId(), identity[0], identity[1]);
    }

    private void store(String key, String value) {
        try {
            redis.opsForValue().set(key, value, STATE_TTL);
        } catch (DataAccessException ex) {
            throw sessionUnavailable();
        }
    }

    private String consume(String key) {
        try {
            return redis.opsForValue().getAndDelete(key);
        } catch (DataAccessException ex) {
            throw sessionUnavailable();
        }
    }

    private String proofKey(long memberId, String sessionId, String proof) {
        return prefix + ":social:withdraw:" + memberId + ":" + sessionId + ":" + proof;
    }

    private String linkKey(long memberId, String sessionId, String proof) {
        return prefix + ":social:link:" + memberId + ":" + sessionId + ":" + proof;
    }

    private static ApiException invalidLinkProof() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_SOCIAL_LINK_PROOF", "같은 로그인 세션에서 소셜 계정 연결을 다시 시작해 주세요.");
    }

    private static ApiException invalidProof() {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_WITHDRAWAL_PROOF", "소셜 계정을 다시 확인해 주세요.");
    }

    private static ApiException accountMismatch() {
        return new ApiException(HttpStatus.FORBIDDEN, "SOCIAL_ACCOUNT_MISMATCH", "이 회원의 연동된 소셜 계정으로 진행해 주세요.");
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

    public record Callback(String refreshToken, String withdrawalProof, String linkProof, String linkError) {}

    public record Connections(List<String> providers) {}

    public record Authorization(URI authorizationUrl, String browserKey) {}
}
