package com.ssafy.myrealssafy.admin;

import com.ssafy.myrealssafy.attraction.tour.TourSyncService;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.math.BigDecimal;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/admin/attractions")
class AdminAttractionController {
    private final AdminAttractionService attractions;
    private final TourSyncService sync;

    AdminAttractionController(AdminAttractionService attractions, TourSyncService sync) {
        this.attractions = attractions;
        this.sync = sync;
    }

    @GetMapping
    ApiResponse<AdminAttractionService.Page> list(
            @RequestParam(name = "isActive", required = false) Boolean active,
            @RequestParam(name = "keyword", required = false) @Size(max = 100) String keyword,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "sort", defaultValue = "createdAt,desc") String sort) {
        return ApiResponse.success("관리자 관광지 목록 조회 완료", attractions.list(active, keyword, page, size, sort));
    }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ApiResponse<AdminAttractionMapper.Row> create(@Valid @RequestBody Write request) {
        return ApiResponse.success("관광지 등록 완료", attractions.create(request));
    }

    @PatchMapping("/{attractionId}")
    ApiResponse<AdminAttractionMapper.Row> update(@PathVariable("attractionId") @Positive long id,
            @Valid @RequestBody Write request) {
        return ApiResponse.success("관광지 수정 완료", attractions.update(id, request));
    }

    @PatchMapping("/{attractionId}/active")
    ApiResponse<AdminAttractionMapper.Row> active(@PathVariable("attractionId") @Positive long id,
            @Valid @RequestBody ActiveRequest request) {
        return ApiResponse.success("관광지 활성 상태 변경 완료", attractions.changeActive(id, request.status() == Status.ACTIVE));
    }

    @PostMapping("/sync")
    ApiResponse<TourSyncService.Result> sync(@Valid @RequestBody SyncRequest request) {
        return ApiResponse.success("TourAPI 관광지 수집 결과", sync.sync(request.province(), request.typeId(),
                request.page() == null ? 1 : request.page(), request.size() == null ? 20 : request.size()));
    }

    enum Indoor { INDOOR, OUTDOOR, MIXED, UNKNOWN }
    enum Status { ACTIVE, INACTIVE }

    record Write(@Positive Long contentId, @Positive Long regionId, @Positive Integer typeId, @Size(max = 255) String title,
                 @Size(max = 500) String address, @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
                 @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
                 @Size(max = 10000) String description, Indoor indoorType, Boolean isActive) {
        boolean emptyPatch() {
            return regionId == null && typeId == null && title == null && address == null && latitude == null
                    && longitude == null && description == null && indoorType == null && isActive == null;
        }
    }

    record ActiveRequest(@NotNull Status status) {}
    record SyncRequest(@NotNull @Pattern(regexp = "[0-9]{2}") String province, @Positive Integer typeId,
                       @Positive Integer page, @Min(1) @Max(100) Integer size) {}
}
