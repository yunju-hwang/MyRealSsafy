package com.ssafy.myrealssafy.visit;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.constraints.Positive;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RestController;

@RestController
class RewardPreviewController {
    private final VisitService visits;

    RewardPreviewController(VisitService visits) {
        this.visits = visits;
    }

    @GetMapping("/api/v1/attractions/{attractionId}/reward")
    ApiResponse<VisitService.RewardPreview> preview(@AuthenticationPrincipal AccessSession session,
            @PathVariable("attractionId") @Positive long attractionId) {
        return ApiResponse.success("관광지 보상 미리보기 조회 완료", visits.rewardPreview(session.memberId(), attractionId));
    }
}
