package com.ssafy.myrealssafy.plan.controller;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import com.ssafy.myrealssafy.plan.dto.PlanCreateRequest;
import com.ssafy.myrealssafy.plan.dto.PlanCreatedResponse;
import com.ssafy.myrealssafy.plan.dto.TravelPlanView.Detail;
import com.ssafy.myrealssafy.plan.dto.TravelPlanView.Page;
import com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status;
import com.ssafy.myrealssafy.plan.dto.PlanPatchRequest;
import com.ssafy.myrealssafy.plan.dto.PlanStatusRequest;
import com.ssafy.myrealssafy.plan.dto.PlanVisibilityRequest;
import com.ssafy.myrealssafy.plan.dto.PlanItemCreateRequest;
import com.ssafy.myrealssafy.plan.dto.PlanItemOrderRequest;
import com.ssafy.myrealssafy.plan.dto.RouteOptimizationRequest;
import com.ssafy.myrealssafy.plan.service.TravelRouteService;
import com.ssafy.myrealssafy.plan.service.TravelRouteService.Route;
import com.ssafy.myrealssafy.plan.service.TravelRouteService.Optimization;
import com.ssafy.myrealssafy.plan.service.TravelPlanService;
import com.ssafy.myrealssafy.plan.service.TravelPlanService.PlanVersion;
import com.ssafy.myrealssafy.plan.service.TravelPlanService.PlanStatusChanged;
import com.ssafy.myrealssafy.plan.service.TravelPlanService.PlanCopied;
import com.ssafy.myrealssafy.plan.service.TravelPlanService.PlanVisibility;
import com.ssafy.myrealssafy.plan.service.TravelPlanService.ItemCreated;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.PositiveOrZero;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TravelPlanController {
    private final TravelPlanService plans;

    private final TravelRouteService routes;

    public TravelPlanController(TravelPlanService plans, TravelRouteService routes) {
        this.plans = plans;
        this.routes = routes;
    }

    @PostMapping("/api/v1/plans")
    public ResponseEntity<ApiResponse<PlanCreatedResponse>> create(@AuthenticationPrincipal AccessSession session,
            @Valid @RequestBody PlanCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("여행 계획 생성 완료", plans.create(session.memberId(), request)));
    }

    @GetMapping("/api/v1/plans")
    public ResponseEntity<ApiResponse<Page>> list(@AuthenticationPrincipal AccessSession session,
            @RequestParam(name = "status", required = false) Status status,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "sort", defaultValue = "startDate,desc") String sort) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("여행 계획 목록 조회 완료", plans.list(session.memberId(), status, page, size, sort)));
    }

    @GetMapping("/api/v1/plans/{planId}")
    public ResponseEntity<ApiResponse<Detail>> detail(@AuthenticationPrincipal AccessSession session,
            @PathVariable("planId") @Positive long planId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("여행 계획 상세 조회 완료", plans.detail(session == null ? null : session.memberId(), planId)));
    }

    @PatchMapping("/api/v1/plans/{planId}")
    public ApiResponse<PlanVersion> patch(@AuthenticationPrincipal AccessSession session,
            @PathVariable("planId") @Positive long planId, @Valid @RequestBody PlanPatchRequest request) {
        return ApiResponse.success("여행 계획 수정 완료", plans.patch(session.memberId(), planId, request));
    }

    @DeleteMapping("/api/v1/plans/{planId}")
    public ResponseEntity<Void> remove(@AuthenticationPrincipal AccessSession session,
            @PathVariable("planId") @Positive long planId) {
        plans.remove(session.memberId(), planId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/api/v1/plans/{planId}/days/{dayId}/items")
    public ResponseEntity<ApiResponse<ItemCreated>> addItem(@AuthenticationPrincipal AccessSession session,
            @PathVariable("planId") @Positive long planId, @PathVariable("dayId") @Positive long dayId,
            @Valid @RequestBody PlanItemCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(ApiResponse.success("세부 일정 추가 완료",
                plans.addItem(session.memberId(), planId, dayId, request)));
    }

    @DeleteMapping("/api/v1/plans/{planId}/items/{itemId}")
    public ApiResponse<PlanVersion> removeItem(@AuthenticationPrincipal AccessSession session,
            @PathVariable("planId") @Positive long planId, @PathVariable("itemId") @Positive long itemId,
            @RequestParam("expectedVersion") @PositiveOrZero int expectedVersion) {
        return ApiResponse.success("세부 일정 삭제 완료",
                plans.removeItem(session.memberId(), planId, itemId, expectedVersion));
    }

    @PutMapping("/api/v1/plans/{planId}/items/order")
    public ApiResponse<PlanVersion> reorderItems(@AuthenticationPrincipal AccessSession session,
            @PathVariable("planId") @Positive long planId, @Valid @RequestBody PlanItemOrderRequest request) {
        return ApiResponse.success("세부 일정 순서 변경 완료", plans.reorderItems(session.memberId(), planId, request));
    }

    @GetMapping("/api/v1/plans/{planId}/route")
    public ResponseEntity<ApiResponse<Route>> route(@AuthenticationPrincipal AccessSession session,
            @PathVariable("planId") @Positive long planId, @RequestParam("dayId") @Positive long dayId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("여행 경로 조회 완료", routes.route(session.memberId(), planId, dayId)));
    }

    @PostMapping("/api/v1/plans/{planId}/route-optimization")
    public ResponseEntity<ApiResponse<Optimization>> optimize(@AuthenticationPrincipal AccessSession session,
            @PathVariable("planId") @Positive long planId, @Valid @RequestBody RouteOptimizationRequest request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("여행 동선 추천 완료", routes.optimize(session.memberId(), planId, request)));
    }

    @PatchMapping("/api/v1/plans/{planId}/status")
    public ApiResponse<PlanStatusChanged> changeStatus(@AuthenticationPrincipal AccessSession session,
            @PathVariable("planId") @Positive long planId, @Valid @RequestBody PlanStatusRequest request) {
        return ApiResponse.success("여행 상태 변경 완료", plans.changeStatus(session.memberId(), planId, request));
    }

    @PatchMapping("/api/v1/plans/{planId}/visibility")
    public ApiResponse<PlanVisibility> changeVisibility(@AuthenticationPrincipal AccessSession session,
            @PathVariable("planId") @Positive long planId, @Valid @RequestBody PlanVisibilityRequest request) {
        return ApiResponse.success("여행 계획 공개 설정 완료", plans.changeVisibility(session.memberId(), planId, request));
    }

    @PostMapping("/api/v1/plans/{planId}/copy")
    public ResponseEntity<ApiResponse<PlanCopied>> copy(@AuthenticationPrincipal AccessSession session,
            @PathVariable("planId") @Positive long planId) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("여행 계획 복제 완료", plans.copy(session.memberId(), planId)));
    }
}
