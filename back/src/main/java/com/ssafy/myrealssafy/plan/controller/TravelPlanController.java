package com.ssafy.myrealssafy.plan.controller;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import com.ssafy.myrealssafy.plan.dto.PlanCreateRequest;
import com.ssafy.myrealssafy.plan.dto.PlanCreatedResponse;
import com.ssafy.myrealssafy.plan.service.TravelPlanService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class TravelPlanController {
    private final TravelPlanService plans;

    public TravelPlanController(TravelPlanService plans) {
        this.plans = plans;
    }

    @PostMapping("/api/v1/plans")
    public ResponseEntity<ApiResponse<PlanCreatedResponse>> create(@AuthenticationPrincipal AccessSession session,
            @Valid @RequestBody PlanCreateRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("여행 계획 생성 완료", plans.create(session.memberId(), request)));
    }
}
