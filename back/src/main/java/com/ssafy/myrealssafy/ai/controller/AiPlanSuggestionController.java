package com.ssafy.myrealssafy.ai.controller;

import com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.Filter;
import com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.Status;
import com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.SuggestionType;
import com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.TriggerType;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Detail;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Page;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Request;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Result;
import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import com.ssafy.myrealssafy.ai.service.AiSuggestionDecisionService;
import com.ssafy.myrealssafy.ai.service.AiSuggestionDecisionService.Approval;
import com.ssafy.myrealssafy.ai.service.AiSuggestionDecisionService.Rejection;
import jakarta.validation.Valid;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Positive;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AiPlanSuggestionController {
    private final AiPlanSuggestionService suggestions;

    private final AiSuggestionDecisionService decisions;

    public AiPlanSuggestionController(AiPlanSuggestionService suggestions, AiSuggestionDecisionService decisions) {
        this.decisions = decisions;
        this.suggestions = suggestions;
    }

    @PostMapping("/api/v1/ai/plan-suggestions")
    public ResponseEntity<ApiResponse<Result>> create(@AuthenticationPrincipal AccessSession session,
            @Valid @RequestBody Request request) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("AI 여행 일정 제안 생성 완료", suggestions.create(session.memberId(), request)));
    }

    @GetMapping("/api/v1/ai/plan-suggestions")
    public ResponseEntity<ApiResponse<Page>> list(@AuthenticationPrincipal AccessSession session,
            @RequestParam(name = "planId", required = false) @Positive Long planId,
            @RequestParam(name = "status", required = false) Status status,
            @RequestParam(name = "triggerType", required = false) TriggerType triggerType,
            @RequestParam(name = "suggestionType", required = false) SuggestionType suggestionType,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "sort", defaultValue = "createdAt,desc") String sort) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success("AI 일정 제안 목록 조회 완료",
                suggestions.list(session.memberId(), new Filter(planId, status, triggerType, suggestionType), page, size, sort)));
    }

    @GetMapping("/api/v1/ai/plan-suggestions/{suggestionId}")
    public ResponseEntity<ApiResponse<Detail>> detail(@AuthenticationPrincipal AccessSession session,
            @PathVariable("suggestionId") @Positive long suggestionId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success("AI 일정 제안 상세 조회 완료",
                suggestions.detail(session.memberId(), suggestionId)));
    }

    @PostMapping("/api/v1/ai/plan-suggestions/{suggestionId}/approve")
    public ApiResponse<Approval> approve(@AuthenticationPrincipal AccessSession session,
            @PathVariable("suggestionId") @Positive long suggestionId,
            @Valid @RequestBody(required = false) ApproveRequest request) {
        return ApiResponse.success("AI 일정 제안 승인 완료",
                decisions.approve(session.memberId(), suggestionId, request == null ? null : request.expectedVersion()));
    }

    @PostMapping("/api/v1/ai/plan-suggestions/{suggestionId}/reject")
    public ApiResponse<Rejection> reject(@AuthenticationPrincipal AccessSession session,
            @PathVariable("suggestionId") @Positive long suggestionId) {
        return ApiResponse.success("AI 일정 제안 거절 완료", decisions.reject(session.memberId(), suggestionId));
    }

    public record ApproveRequest(@PositiveOrZero Integer expectedVersion) {}
}
