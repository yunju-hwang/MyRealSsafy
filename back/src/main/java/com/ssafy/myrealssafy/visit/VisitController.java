package com.ssafy.myrealssafy.visit;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/visits")
class VisitController {
    private final VisitService visits;

    VisitController(VisitService visits) {
        this.visits = visits;
    }

    @GetMapping
    ApiResponse<VisitService.HistoryPage> history(@AuthenticationPrincipal AccessSession session,
            @RequestParam(name = "regionId", required = false) @Positive Long regionId,
            @RequestParam(name = "attractionId", required = false) @Positive Long attractionId,
            @RequestParam(name = "startDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(name = "endDate", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "sort", defaultValue = "visitedAt,desc") String sort) {
        return ApiResponse.success("방문 기록 목록 조회 완료",
                visits.history(session.memberId(), regionId, attractionId, startDate, endDate, page, size, sort));
    }

    @GetMapping("/statistics")
    ApiResponse<VisitService.Statistics> statistics(@AuthenticationPrincipal AccessSession session) {
        return ApiResponse.success("방문 통계 조회 완료", visits.statistics(session.memberId()));
    }

    @GetMapping("/{visitId}")
    ApiResponse<VisitService.History> detail(@AuthenticationPrincipal AccessSession session,
            @PathVariable("visitId") @Positive long visitId) {
        return ApiResponse.success("방문 기록 상세 조회 완료", visits.detail(session.memberId(), visitId));
    }

    @PostMapping
    ResponseEntity<ApiResponse<VisitService.Result>> verify(@AuthenticationPrincipal AccessSession session,
            @Valid @RequestBody VisitRequest request) {
        var outcome = visits.verify(session.memberId(), request);
        String message = outcome.result().rewardGranted() ? "방문 인증 및 보상 지급이 완료되었습니다." : "방문 인증이 완료되었습니다.";
        return ResponseEntity.status(outcome.replayed() ? HttpStatus.OK : HttpStatus.CREATED)
                .body(ApiResponse.success(message, outcome.result()));
    }
}
