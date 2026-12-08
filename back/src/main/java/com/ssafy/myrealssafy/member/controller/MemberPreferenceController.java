package com.ssafy.myrealssafy.member.controller;

import com.ssafy.myrealssafy.auth.service.LoginTokenService;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import com.ssafy.myrealssafy.member.dto.TravelPreference;
import com.ssafy.myrealssafy.member.service.MemberPreferenceService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class MemberPreferenceController {

    private final MemberPreferenceService preferences;

    public MemberPreferenceController(MemberPreferenceService preferences) {
        this.preferences = preferences;
    }

    @GetMapping("/api/v1/members/me/preferences")
    public ResponseEntity<ApiResponse<PreferencesResponse>> get(
            @AuthenticationPrincipal LoginTokenService.AccessSession session) {
        return response("여행 취향 조회 완료", preferences.get(session.memberId()));
    }

    @PutMapping(path = "/api/v1/members/me/preferences", consumes = MediaType.APPLICATION_JSON_VALUE)
    public ResponseEntity<ApiResponse<PreferencesResponse>> replace(
            @AuthenticationPrincipal LoginTokenService.AccessSession session,
            @Valid @RequestBody ReplacePreferencesRequest request) {
        return response("여행 취향 저장 완료", preferences.replace(session.memberId(), request.preferences()));
    }

    private ResponseEntity<ApiResponse<PreferencesResponse>> response(String message, List<TravelPreference> values) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success(message, new PreferencesResponse(values)));
    }

    public record ReplacePreferencesRequest(@NotNull @Size(max = 50) List<@NotNull @Valid TravelPreference> preferences) {}

    public record PreferencesResponse(List<TravelPreference> preferences) {}
}
