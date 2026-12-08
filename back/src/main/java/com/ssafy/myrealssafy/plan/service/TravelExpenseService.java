package com.ssafy.myrealssafy.plan.service;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.plan.dto.ExpenseWriteRequest;
import com.ssafy.myrealssafy.plan.mapper.TravelExpenseMapper;
import com.ssafy.myrealssafy.plan.mapper.TravelExpenseMapper.Expense;
import com.ssafy.myrealssafy.plan.mapper.TravelExpenseMapper.ExpenseInsert;
import com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper;
import jakarta.validation.Validator;
import java.math.BigDecimal;
import java.util.List;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class TravelExpenseService {
    private static final Set<String> FIELDS =
            Set.of("itemId", "category", "title", "estimatedAmount", "actualAmount", "expenseDate", "memo");

    private final TravelPlanMapper plans;
    private final TravelExpenseMapper expenses;
    private final JsonMapper json;
    private final Validator validator;

    public TravelExpenseService(TravelPlanMapper plans, TravelExpenseMapper expenses, JsonMapper json, Validator validator) {
        this.plans = plans;
        this.expenses = expenses;
        this.json = json;
        this.validator = validator;
    }

    @Transactional(readOnly = true)
    public ExpenseOverview list(long memberId, long planId) {
        var plan = plans.findPlan(planId);
        if (plan == null) {
            throw planNotFound();
        }
        if (!plans.isOwner(planId, memberId)) {
            throw forbidden();
        }
        var items = expenses.findAll(planId);
        // 목록과 같은 행을 합산해 등록·수정 직후에도 목록과 합계가 서로 일치하게 한다.
        BigDecimal estimated = BigDecimal.ZERO;
        BigDecimal actual = BigDecimal.ZERO;
        for (Expense item : items) {
            if (item.estimatedAmount() != null) {
                estimated = estimated.add(item.estimatedAmount());
            }
            if (item.actualAmount() != null) {
                actual = actual.add(item.actualAmount());
            }
        }
        BigDecimal remaining = plan.budget() == null ? null : plan.budget().subtract(actual);
        return new ExpenseOverview(planId, plan.budget(), estimated, actual, remaining, items);
    }

    @Transactional
    public Expense create(long memberId, long planId, ExpenseWriteRequest request) {
        lockOwnedPlan(memberId, planId);
        var values = validateAndNormalize(planId, request);
        var insert = new ExpenseInsert(planId, values);
        if (expenses.insert(insert) != 1 || insert.getExpenseId() == null) {
            throw new IllegalStateException("여행 경비를 저장하지 못했습니다.");
        }
        return findExpense(planId, insert.getExpenseId());
    }

    @Transactional
    public Expense patch(long memberId, long planId, long expenseId, JsonNode changes) {
        lockOwnedPlan(memberId, planId);
        Expense current = findExpense(planId, expenseId);
        if (!changes.isObject() || changes.isEmpty() || !FIELDS.containsAll(changes.propertyNames())) {
            throw invalid();
        }
        ExpenseWriteRequest patch;
        try {
            patch = json.treeToValue(changes, ExpenseWriteRequest.class);
        } catch (JacksonException ex) {
            throw invalid();
        }
        // 누락된 항목은 유지하고, 명시적인 null은 선택 항목의 값을 해제한다.
        var merged = new ExpenseWriteRequest(
                changes.has("itemId") ? patch.itemId() : current.itemId(),
                changes.has("category") ? patch.category() : current.category(),
                changes.has("title") ? patch.title() : current.title(),
                changes.has("estimatedAmount") ? patch.estimatedAmount() : current.estimatedAmount(),
                changes.has("actualAmount") ? patch.actualAmount() : current.actualAmount(),
                changes.has("expenseDate") ? patch.expenseDate() : current.expenseDate(),
                changes.has("memo") ? patch.memo() : current.memo());
        expenses.update(planId, expenseId, validateAndNormalize(planId, merged));
        return findExpense(planId, expenseId);
    }

    @Transactional
    public void remove(long memberId, long planId, long expenseId) {
        lockOwnedPlan(memberId, planId);
        if (expenses.delete(planId, expenseId) == 0) {
            throw expenseNotFound();
        }
    }

    private ExpenseWriteRequest validateAndNormalize(long planId, ExpenseWriteRequest request) {
        if (!validator.validate(request).isEmpty() || request.category() == null || request.category().isBlank()
                || request.title() == null || request.title().isBlank()
                || request.expenseDate() != null
                    && (request.expenseDate().getYear() < 1000 || request.expenseDate().getYear() > 9999)) {
            throw invalid();
        }
        if (request.itemId() != null && plans.lockItem(planId, request.itemId()) == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "PLAN_ITEM_NOT_FOUND", "해당 계획의 세부 일정을 찾을 수 없습니다.");
        }
        return new ExpenseWriteRequest(request.itemId(), request.category().strip(), request.title().strip(),
                request.estimatedAmount(), request.actualAmount(), request.expenseDate(), request.memo());
    }

    private Expense findExpense(long planId, long expenseId) {
        var expense = expenses.find(planId, expenseId);
        if (expense == null) {
            throw expenseNotFound();
        }
        return expense;
    }

    private void lockOwnedPlan(long memberId, long planId) {
        var plan = plans.lockPlan(planId);
        if (plan == null) {
            throw planNotFound();
        }
        if (plan.memberId() != memberId) {
            throw forbidden();
        }
    }

    private static ApiException invalid() {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "경비 입력값을 확인해 주세요.");
    }

    private static ApiException planNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "PLAN_NOT_FOUND", "여행 계획을 찾을 수 없습니다.");
    }

    private static ApiException expenseNotFound() {
        return new ApiException(HttpStatus.NOT_FOUND, "EXPENSE_NOT_FOUND", "해당 계획의 경비를 찾을 수 없습니다.");
    }

    private static ApiException forbidden() {
        return new ApiException(HttpStatus.FORBIDDEN, "PLAN_FORBIDDEN", "여행 계획 소유자만 경비를 관리할 수 있습니다.");
    }

    public record ExpenseOverview(long planId, BigDecimal budget, BigDecimal estimatedTotal, BigDecimal actualTotal,
                                  BigDecimal remainingBudget, List<Expense> expenses) {}
}
