package com.ssafy.myrealssafy.island;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class IslandController {
    private final IslandService islands;

    IslandController(IslandService islands) {
        this.islands = islands;
    }

    @GetMapping("/islands/me")
    ApiResponse<IslandService.Detail> getMine(@AuthenticationPrincipal AccessSession session) {
        return ApiResponse.success("여행섬 조회 완료", islands.getMine(session.memberId()));
    }

    @PutMapping("/islands/me/placements")
    ApiResponse<IslandService.SavedPlacements> savePlacements(@AuthenticationPrincipal AccessSession session,
            @Valid @RequestBody PlacementSaveRequest request) {
        return ApiResponse.success("여행섬 배치 저장 완료", islands.savePlacements(session.memberId(), request));
    }

    @PatchMapping("/islands/me")
    ApiResponse<IslandService.UpdatedInfo> update(@AuthenticationPrincipal AccessSession session,
            @Valid @RequestBody IslandPatchRequest request) {
        return ApiResponse.success("여행섬 정보 수정 완료", islands.updateInfo(session.memberId(), request));
    }

    @GetMapping("/islands/{islandId}")
    ApiResponse<IslandService.SharedDetail> getById(@AuthenticationPrincipal AccessSession viewer,
            @PathVariable("islandId") @Positive long islandId) {
        return ApiResponse.success("여행섬 조회 완료", islands.getById(islandId, viewer == null ? null : viewer.memberId()));
    }

    @GetMapping("/members/{memberId}/island")
    ApiResponse<IslandService.SharedDetail> getByMember(@AuthenticationPrincipal AccessSession viewer,
            @PathVariable("memberId") @Positive long memberId) {
        return ApiResponse.success("여행섬 조회 완료", islands.getByMember(memberId, viewer == null ? null : viewer.memberId()));
    }

    @PostMapping("/islands/{islandId}/likes")
    ApiResponse<IslandMapper.Likes> addLike(@AuthenticationPrincipal AccessSession session,
            @PathVariable("islandId") @Positive long islandId) {
        return ApiResponse.success("여행섬 좋아요 등록 완료", islands.setLike(islandId, session.memberId(), true));
    }

    @DeleteMapping("/islands/{islandId}/likes")
    ApiResponse<IslandMapper.Likes> removeLike(@AuthenticationPrincipal AccessSession session,
            @PathVariable("islandId") @Positive long islandId) {
        return ApiResponse.success("여행섬 좋아요 취소 완료", islands.setLike(islandId, session.memberId(), false));
    }
}
