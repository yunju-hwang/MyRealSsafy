package com.ssafy.myrealssafy.reward;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/rewards/history")
class RewardHistoryController {
    private final RewardHistoryService history;

    RewardHistoryController(RewardHistoryService history) {
        this.history = history;
    }

    @GetMapping
    ApiResponse<RewardHistoryService.Page> list(@AuthenticationPrincipal AccessSession session,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "sort", defaultValue = "grantedAt,desc") String sort) {
        return ApiResponse.success("보상 이력 조회 완료", history.list(session.memberId(), page, size, sort));
    }
}
