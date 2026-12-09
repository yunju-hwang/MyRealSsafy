package com.ssafy.myrealssafy.hotplace;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/hot-places")
class HotPlaceController {
    private final HotPlaceService places;

    HotPlaceController(HotPlaceService places) { this.places = places; }

    @PostMapping
    @ResponseStatus(HttpStatus.CREATED)
    ApiResponse<HotPlaceMapper.Place> create(@AuthenticationPrincipal AccessSession session,
            @Valid @RequestBody HotPlaceRequest request) {
        return ApiResponse.success("핫플레이스 등록 완료", places.create(session.memberId(), request));
    }

    @GetMapping
    ApiResponse<HotPlaceService.Page> list(@AuthenticationPrincipal AccessSession session,
            @RequestParam(name = "memberId", required = false) @Positive Long memberId,
            @RequestParam(name = "isPublic", required = false) Boolean isPublic,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "sort", defaultValue = "createdAt,desc") String sort) {
        return ApiResponse.success("핫플레이스 목록 조회 완료",
                places.list(session == null ? null : session.memberId(), memberId, isPublic, page, size, sort));
    }

    @GetMapping("/{hotPlaceId}")
    ApiResponse<HotPlaceMapper.Place> detail(@AuthenticationPrincipal AccessSession session,
            @PathVariable("hotPlaceId") @Positive long id) {
        return ApiResponse.success("핫플레이스 조회 완료", places.get(session == null ? null : session.memberId(), id));
    }

    @PatchMapping("/{hotPlaceId}")
    ApiResponse<HotPlaceMapper.Place> update(@AuthenticationPrincipal AccessSession session,
            @PathVariable("hotPlaceId") @Positive long id, @Valid @RequestBody HotPlaceRequest request) {
        return ApiResponse.success("핫플레이스 수정 완료", places.update(session.memberId(), id, request));
    }

    @DeleteMapping("/{hotPlaceId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AccessSession session, @PathVariable("hotPlaceId") @Positive long id) {
        places.delete(session.memberId(), id);
    }
}
