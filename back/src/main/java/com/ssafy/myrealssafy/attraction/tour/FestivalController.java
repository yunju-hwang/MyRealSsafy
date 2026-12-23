package com.ssafy.myrealssafy.attraction.tour;

import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class FestivalController {
    private final FestivalService festivals;

    FestivalController(FestivalService festivals) {
        this.festivals = festivals;
    }

    @GetMapping("/api/v1/festivals")
    ApiResponse<FestivalService.FestivalPage> list(
            @RequestParam(name = "regionId", required = false) @Positive Long regionId,
            @RequestParam("startDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam("endDate") @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate,
            @RequestParam(name = "keyword", required = false) String keyword,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) @Max(9999) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.success("지역 축제 조회 완료", festivals.list(regionId, startDate, endDate, keyword, page, size));
    }
}
