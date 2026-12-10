package com.ssafy.myrealssafy.attraction.news;

import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class TourismNewsController {
    private final TourismNewsService news;

    TourismNewsController(TourismNewsService news) {
        this.news = news;
    }

    @GetMapping("/api/v1/tourism-news")
    ApiResponse<TourismNewsService.Page> list(
            @RequestParam(name = "regionId", required = false) @Positive Long regionId,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.success("관광 뉴스 목록 조회 완료", news.list(regionId, page, size));
    }
}
