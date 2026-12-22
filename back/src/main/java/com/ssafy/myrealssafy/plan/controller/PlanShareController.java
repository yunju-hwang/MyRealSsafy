package com.ssafy.myrealssafy.plan.controller;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import com.ssafy.myrealssafy.plan.service.PlanShareService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class PlanShareController {
    private final PlanShareService shares;

    PlanShareController(PlanShareService shares) { this.shares = shares; }

    @PostMapping("/api/v1/plans/{planId}/shares")
    ResponseEntity<ApiResponse<PlanShareService.Created>> create(@AuthenticationPrincipal AccessSession session,
            @PathVariable("planId") @Positive long planId, @Valid @RequestBody Create request) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("여행 공유 링크를 만들었습니다.", shares.create(session.memberId(), planId, request.role())));
    }

    @PostMapping("/api/v1/plans/shares/accept")
    ApiResponse<PlanShareService.Accepted> accept(@AuthenticationPrincipal AccessSession session,
            @Valid @RequestBody Accept request) {
        return ApiResponse.success("공유 여행 일정에 참여했습니다.", shares.accept(session.memberId(), request.token()));
    }

    @DeleteMapping("/api/v1/plans/{planId}/shares/{shareId}")
    ResponseEntity<Void> revoke(@AuthenticationPrincipal AccessSession session, @PathVariable("planId") @Positive long planId,
            @PathVariable("shareId") @Positive long shareId) {
        shares.revoke(session.memberId(), planId, shareId);
        return ResponseEntity.noContent().build();
    }

    record Create(@NotNull PlanShareService.Role role) {}
    record Accept(@NotNull @Pattern(regexp = "[A-Za-z0-9_-]{43}") String token) {}
}
