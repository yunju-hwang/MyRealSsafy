package com.ssafy.myrealssafy.plan.controller;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import com.ssafy.myrealssafy.plan.dto.ExpenseWriteRequest;
import com.ssafy.myrealssafy.plan.mapper.TravelExpenseMapper.Expense;
import com.ssafy.myrealssafy.plan.service.TravelExpenseService;
import com.ssafy.myrealssafy.plan.service.TravelExpenseService.ExpenseOverview;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Positive;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;
import tools.jackson.databind.JsonNode;

@RestController
@RequestMapping("/api/v1/plans/{planId}/expenses")
public class TravelExpenseController {
    private final TravelExpenseService expenses;

    public TravelExpenseController(TravelExpenseService expenses) {
        this.expenses = expenses;
    }

    @GetMapping
    public ResponseEntity<ApiResponse<ExpenseOverview>> list(@AuthenticationPrincipal AccessSession session,
            @PathVariable("planId") @Positive long planId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("여행 경비 조회 완료", expenses.list(session.memberId(), planId)));
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Expense>> create(@AuthenticationPrincipal AccessSession session,
            @PathVariable("planId") @Positive long planId, @Valid @RequestBody ExpenseWriteRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("여행 경비 등록 완료", expenses.create(session.memberId(), planId, request)));
    }

    @PatchMapping("/{expenseId}")
    public ApiResponse<Expense> patch(@AuthenticationPrincipal AccessSession session,
            @PathVariable("planId") @Positive long planId, @PathVariable("expenseId") @Positive long expenseId,
            @RequestBody JsonNode request) {
        return ApiResponse.success("여행 경비 수정 완료", expenses.patch(session.memberId(), planId, expenseId, request));
    }

    @DeleteMapping("/{expenseId}")
    public ResponseEntity<Void> remove(@AuthenticationPrincipal AccessSession session,
            @PathVariable("planId") @Positive long planId, @PathVariable("expenseId") @Positive long expenseId) {
        expenses.remove(session.memberId(), planId, expenseId);
        return ResponseEntity.noContent().build();
    }
}
