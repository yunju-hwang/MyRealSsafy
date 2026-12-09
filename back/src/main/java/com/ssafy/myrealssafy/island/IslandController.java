package com.ssafy.myrealssafy.island;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/islands")
class IslandController {
    private final IslandService islands;

    IslandController(IslandService islands) {
        this.islands = islands;
    }

    @GetMapping("/me")
    ApiResponse<IslandService.Detail> getMine(@AuthenticationPrincipal AccessSession session) {
        return ApiResponse.success("여행섬 조회 완료", islands.getMine(session.memberId()));
    }
}
