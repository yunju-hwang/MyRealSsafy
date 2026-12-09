package com.ssafy.myrealssafy.ai.controller;

import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Request;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Result;
import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
public class AiPlanSuggestionController {
    private final AiPlanSuggestionService suggestions;

    public AiPlanSuggestionController(AiPlanSuggestionService suggestions) {
        this.suggestions = suggestions;
    }

    @PostMapping("/api/v1/ai/plan-suggestions")
    public ResponseEntity<ApiResponse<Result>> create(@AuthenticationPrincipal AccessSession session,
            @Valid @RequestBody Request request) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("AI 여행 일정 제안 생성 완료", suggestions.create(session.memberId(), request)));
    }
}
