package com.ssafy.myrealssafy.visit;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class RegionArrivalController {
    private final RegionArrivalService arrivals;

    RegionArrivalController(RegionArrivalService arrivals) {
        this.arrivals = arrivals;
    }

    @PostMapping("/api/v1/visits/region-arrivals")
    ResponseEntity<ApiResponse<RegionArrivalService.Result>> verify(@AuthenticationPrincipal AccessSession session,
            @Valid @RequestBody Request request) {
        var result = arrivals.verify(session.memberId(), request.latitude(), request.longitude(),
                request.accuracy(), request.measuredAt());
        String message = result.rewardGranted() ? "지역 도착 인증 및 랜드마크 지급 완료" : "이미 받은 지역 랜드마크입니다.";
        return ResponseEntity.status(result.rewardGranted() ? HttpStatus.CREATED : HttpStatus.OK)
                .body(ApiResponse.success(message, result));
    }

    @PostMapping("/api/v1/visits/region-arrivals/availability")
    ApiResponse<RegionArrivalService.Availability> availability(@AuthenticationPrincipal AccessSession session,
            @Valid @RequestBody Request request) {
        return ApiResponse.success("현재 지역의 랜드마크 확인 완료", arrivals.check(session.memberId(), request.latitude(),
                request.longitude(), request.accuracy(), request.measuredAt()));
    }

    record Request(@NotNull BigDecimal latitude, @NotNull BigDecimal longitude, @NotNull BigDecimal accuracy,
                   @NotNull Instant measuredAt) {}
}
