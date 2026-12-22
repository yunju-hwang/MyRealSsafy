package com.ssafy.myrealssafy.plan.service;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.plan.mapper.PlanShareMapper;
import com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.util.UriComponentsBuilder;

@Service
public class PlanShareService {
    private final SecureRandom random = new SecureRandom();
    private final PlanShareMapper shares;
    private final TravelPlanMapper plans;
    private final String frontendUrl;

    public PlanShareService(PlanShareMapper shares, TravelPlanMapper plans,
                            @Value("${app.frontend-url}") String frontendUrl) {
        this.shares = shares;
        this.plans = plans;
        this.frontendUrl = frontendUrl;
    }

    @Transactional
    public Created create(long memberId, long planId, Role role) {
        requireOwner(memberId, planId);
        byte[] nonce = new byte[32];
        random.nextBytes(nonce);
        String token = Base64.getUrlEncoder().withoutPadding().encodeToString(nonce);
        String hash = digest(token);
        shares.create(planId, hash, role.name());
        var link = shares.findActive(hash);
        String url = UriComponentsBuilder.fromUriString(frontendUrl).pathSegment("planner")
                .fragment("invite=" + token).build().toUriString();
        return new Created(link.shareId(), link.planId(), role, url, 7);
    }

    @Transactional
    public Accepted accept(long memberId, String token) {
        String hash = digest(token);
        var lookup = shares.findActive(hash);
        if (lookup == null) throw missing();
        var plan = plans.lockPlan(lookup.planId());
        if (plan == null) throw missing();
        var link = shares.lockActive(hash);
        if (link == null) throw missing();
        if (plan.memberId() != memberId) shares.addMember(link.shareId(), memberId);
        String role = plan.memberId() == memberId ? "OWNER" : plans.findSharedRole(link.planId(), memberId);
        return new Accepted(link.planId(), role);
    }

    @Transactional
    public void revoke(long memberId, long planId, long shareId) {
        requireOwner(memberId, planId);
        if (shares.delete(planId, shareId) != 1) throw missing();
    }

    private void requireOwner(long memberId, long planId) {
        var plan = plans.lockPlan(planId);
        if (plan == null) throw new ApiException(HttpStatus.NOT_FOUND, "PLAN_NOT_FOUND", "여행 계획을 찾을 수 없습니다.");
        if (plan.memberId() != memberId) {
            throw new ApiException(HttpStatus.FORBIDDEN, "PLAN_FORBIDDEN", "여행 계획의 소유자만 공유 링크를 관리할 수 있습니다.");
        }
    }

    private static ApiException missing() {
        return new ApiException(HttpStatus.NOT_FOUND, "PLAN_SHARE_NOT_FOUND", "사용할 수 없는 여행 일정 공유 링크입니다.");
    }

    private static String digest(String token) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(token.getBytes(StandardCharsets.US_ASCII)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException(exception);
        }
    }

    public enum Role { VIEWER, EDITOR }
    public record Created(long shareId, long planId, Role role, String shareUrl, int invitationValidityDays) {}
    public record Accepted(long planId, String role) {}
}
