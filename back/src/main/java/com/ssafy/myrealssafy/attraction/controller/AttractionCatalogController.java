package com.ssafy.myrealssafy.attraction.controller;

import com.ssafy.myrealssafy.attraction.dto.AttractionDetail;
import com.ssafy.myrealssafy.attraction.dto.AttractionSearch.EnvironmentType;
import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper.AttractionType;
import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper.Region;
import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService;
import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService.AttractionPage;
import com.ssafy.myrealssafy.attraction.service.AttractionRecommendationService;
import com.ssafy.myrealssafy.attraction.service.AttractionRecommendationService.Recommendation;
import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import java.util.List;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AttractionCatalogController {

    private final AttractionCatalogService catalog;

    private final AttractionRecommendationService recommendations;

    public AttractionCatalogController(AttractionCatalogService catalog, AttractionRecommendationService recommendations) {
        this.catalog = catalog;
        this.recommendations = recommendations;
    }

    @GetMapping("/api/v1/regions")
    public ApiResponse<List<Region>> regions(@RequestParam(name = "parentRegionId", required = false)
                                             @Positive Long parentRegionId) {
        return ApiResponse.success("지역 목록 조회 완료", catalog.regions(parentRegionId));
    }

    @GetMapping("/api/v1/attraction-types")
    public ApiResponse<List<AttractionType>> types() {
        return ApiResponse.success("관광지 유형 조회 완료", catalog.types());
    }

    @GetMapping("/api/v1/attractions")
    public ResponseEntity<ApiResponse<AttractionPage>> search(
            @RequestParam(name = "regionId", required = false) @Positive Long regionId,
            @RequestParam(name = "typeId", required = false) @Positive Integer typeId,
            @RequestParam(name = "keyword", required = false) @Size(max = 100) String keyword,
            @RequestParam(name = "environmentType", required = false) EnvironmentType environmentType,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "24") @Min(1) @Max(100) int size,
            @RequestParam(name = "sort", defaultValue = "popularity,desc") String sort,
            @AuthenticationPrincipal AccessSession session) {
        Long memberId = session == null ? null : session.memberId();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success("관광지 검색 완료",
                catalog.search(regionId, typeId, keyword, environmentType, page, size, sort, memberId)));
    }
    @GetMapping("/api/v1/attractions/nearby")
    public ApiResponse<AttractionCatalogService.NearbyPage> nearby(
            @RequestParam("latitude") @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
            @RequestParam("longitude") @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
            @RequestParam(name = "radius", defaultValue = "1000") @Min(1) @Max(50000) int radius,
            @RequestParam(name = "typeId", required = false) @Positive Long typeId,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.success("주변 관광지 조회 완료",
                catalog.nearby(latitude.doubleValue(), longitude.doubleValue(), radius, typeId, page, size));
    }

    @GetMapping("/api/v1/attractions/recommendations")
    public ResponseEntity<ApiResponse<List<Recommendation>>> recommendations(
            @AuthenticationPrincipal AccessSession session,
            @RequestParam(name = "regionId", required = false) @Positive Long regionId,
            @RequestParam(name = "typeId", required = false) @Positive Integer typeId,
            @RequestParam(name = "size", defaultValue = "10") @Min(1) @Max(100) int size) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("관광지 추천 완료",
                        recommendations.recommend(session.memberId(), regionId, typeId, size)));
    }

    @GetMapping("/api/v1/attractions/{attractionId}")
    public ResponseEntity<ApiResponse<AttractionDetail>> detail(
            @PathVariable("attractionId") @Positive long attractionId,
            @AuthenticationPrincipal AccessSession session) {
        Long memberId = session == null ? null : session.memberId();
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("관광지 상세 조회 완료", catalog.detail(attractionId, memberId)));
    }
}
