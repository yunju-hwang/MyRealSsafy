package com.ssafy.myrealssafy.member.controller;

import com.ssafy.myrealssafy.auth.service.LoginTokenService;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import com.ssafy.myrealssafy.member.dto.MemberProfileResponse;
import com.ssafy.myrealssafy.member.service.MemberProfileService;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MemberProfileController {

    private final MemberProfileService profiles;

    public MemberProfileController(MemberProfileService profiles) {
        this.profiles = profiles;
    }

    @GetMapping("/api/v1/members/me")
    public ResponseEntity<ApiResponse<MemberProfileResponse>> me(
            @AuthenticationPrincipal LoginTokenService.AccessSession session) {
        // 요청자가 전달한 ID 대신 검증된 Access Token의 회원 ID로 조회한다.
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("회원 정보 조회 완료", profiles.getProfile(session.memberId())));
    }
}
