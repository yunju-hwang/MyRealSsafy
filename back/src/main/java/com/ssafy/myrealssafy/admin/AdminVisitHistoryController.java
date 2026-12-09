package com.ssafy.myrealssafy.admin;

import com.ssafy.myrealssafy.admin.AdminVisitHistoryMapper.Filter;
import com.ssafy.myrealssafy.admin.AdminVisitHistoryMapper.Reward;
import com.ssafy.myrealssafy.admin.AdminVisitHistoryMapper.Visit;
import com.ssafy.myrealssafy.admin.AdminVisitHistoryService.Page;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import java.time.Instant;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin")
class AdminVisitHistoryController {
    private final AdminVisitHistoryService service;

    AdminVisitHistoryController(AdminVisitHistoryService service) {
        this.service = service;
    }

    @GetMapping("/visits")
    ApiResponse<Page<Visit>> visits(
            @RequestParam(name = "memberId", required = false) @Positive Long memberId,
            @RequestParam(name = "attractionId", required = false) @Positive Long attractionId,
            @RequestParam(name = "from", required = false) Instant from,
            @RequestParam(name = "to", required = false) Instant to,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.success("관리자 방문 인증 이력 조회 완료",
                service.visits(new Filter(memberId, attractionId, from, to), page, size));
    }

    @GetMapping("/reward-histories")
    ApiResponse<Page<Reward>> rewards(
            @RequestParam(name = "memberId", required = false) @Positive Long memberId,
            @RequestParam(name = "attractionId", required = false) @Positive Long attractionId,
            @RequestParam(name = "from", required = false) Instant from,
            @RequestParam(name = "to", required = false) Instant to,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.success("관리자 보상 지급 이력 조회 완료",
                service.rewards(new Filter(memberId, attractionId, from, to), page, size));
    }
}
