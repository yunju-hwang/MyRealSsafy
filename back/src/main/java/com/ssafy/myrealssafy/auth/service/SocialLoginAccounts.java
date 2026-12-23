package com.ssafy.myrealssafy.auth.service;

import com.ssafy.myrealssafy.auth.mapper.SignupMapper;
import com.ssafy.myrealssafy.auth.mapper.SocialLoginMapper;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class SocialLoginAccounts {
    private final SocialLoginMapper social;
    private final SignupMapper signup;
    private final LoginTokenService tokens;

    SocialLoginAccounts(SocialLoginMapper social, SignupMapper signup, LoginTokenService tokens) {
        this.social = social;
        this.signup = signup;
        this.tokens = tokens;
    }

    @Transactional
    public void link(long memberId, String provider, String subject) {
        if (social.lockActiveMemberForLink(memberId) == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "이용할 수 없는 계정입니다.");
        }
        String existing = social.findSubject(memberId, provider);
        if (subject.equals(existing)) return;
        if (existing != null || social.findMemberId(provider, subject) != null) throw linkConflict();
        try {
            if (social.insertAccount(memberId, provider, subject) != 1) {
                throw new IllegalStateException("소셜 계정을 연결하지 못했습니다.");
            }
        } catch (DuplicateKeyException ex) {
            throw linkConflict();
        }
    }

    private static ApiException linkConflict() {
        return new ApiException(HttpStatus.CONFLICT, "SOCIAL_LINK_CONFLICT", "현재 회원 또는 다른 회원에게 이미 연결된 소셜 계정입니다.");
    }

    @Transactional
    public String login(String provider, SocialOAuthClient.Identity identity, boolean termsAgreed) {
        Long memberId = social.findMemberId(provider, identity.subject());
        if (memberId == null) {
            if (identity.email() == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "SOCIAL_EMAIL_REQUIRED", "이메일 제공에 동의해 주세요.");
            }
            if (signup.existsByEmail(identity.email())) {
                throw emailConflict();
            }
            if (!termsAgreed) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "TERMS_NOT_AGREED", "가입하려면 필수 약관에 동의해 주세요.");
            }
            memberId = register(provider, identity);
        }

        // 정지, 탈퇴와 세션 발급의 순서를 회원 행 잠금으로 맞춘다.
        var member = social.lockMember(memberId);
        if (member == null || !"ACTIVE".equals(member.status())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "이용할 수 없는 계정입니다.");
        }
        return tokens.issue(member.memberId(), member.role()).refreshToken();
    }

    private long register(String provider, SocialOAuthClient.Identity identity) {
        Map<String, Object> member = new HashMap<>(Map.of(
                "email", identity.email(), "emailVerified", identity.emailVerified(),
                "nickname", "여행자" + UUID.randomUUID().toString().replace("-", "").substring(0, 20)));
        try {
            social.insertMember(member);
        } catch (DuplicateKeyException ex) {
            // 동시 가입도 UNIQUE 제약으로 차단하고 기존 계정에 자동 연결하지 않는다.
            throw emailConflict();
        }
        long memberId = ((Number) member.get("memberId")).longValue();
        try {
            social.insertAccount(memberId, provider, identity.subject());
        } catch (DuplicateKeyException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "SOCIAL_ACCOUNT_CONFLICT", "이미 등록된 계정입니다. 다시 로그인해 주세요.");
        }
        signup.insertDefaultIsland(new HashMap<>(Map.of("memberId", memberId, "name", "나의 여행섬",
                "width", 10, "height", 10, "version", 0)));
        return memberId;
    }

    private static ApiException emailConflict() {
        return new ApiException(HttpStatus.CONFLICT, "SOCIAL_EMAIL_CONFLICT", "이미 등록된 이메일입니다. 기존 방식으로 로그인해 주세요.");
    }
}
