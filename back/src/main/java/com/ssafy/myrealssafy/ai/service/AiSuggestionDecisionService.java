package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper;
import com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.DecisionRow;
import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.plan.dto.ExpenseWriteRequest;
import com.ssafy.myrealssafy.plan.dto.PlanCreateRequest;
import com.ssafy.myrealssafy.plan.mapper.TravelExpenseMapper;
import com.ssafy.myrealssafy.plan.dto.PlanItemCreateRequest;
import com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status;
import com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper;
import com.ssafy.myrealssafy.plan.service.TravelPlanService;
import jakarta.validation.Validator;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class AiSuggestionDecisionService {
    private final AiPlanSuggestionMapper suggestions;
    private final TravelPlanService plans;
    private final TravelPlanMapper planMapper;
    private final JsonMapper json;
    private final Validator validator;
    private final TravelExpenseMapper expenses;

    public AiSuggestionDecisionService(AiPlanSuggestionMapper suggestions, TravelPlanService plans,
            TravelPlanMapper planMapper, JsonMapper json, Validator validator, TravelExpenseMapper expenses) {
        this.suggestions = suggestions;
        this.plans = plans;
        this.planMapper = planMapper;
        this.json = json;
        this.validator = validator;
        this.expenses = expenses;
    }

    @Transactional
    public Approval approve(long memberId, long suggestionId, Integer expectedVersion) {
        var row = lockPending(memberId, suggestionId);
        if ("WEATHER_CHANGE".equals(row.suggestionType())) {
            return approveWeatherChange(memberId, suggestionId, expectedVersion, row);
        }
        if (!"CREATE".equals(row.suggestionType()) || row.planId() != null || row.baseVersion() != null) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "AI_SUGGESTION_TYPE_UNSUPPORTED",
                    "신규 여행 일정 또는 날씨 변경 제안만 승인할 수 있습니다.");
        }
        if (expectedVersion != null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "새 여행 계획에는 expectedVersion이 필요하지 않습니다.");
        }
        var proposal = readValidProposal(row.proposedPlan());
        var train = proposal.train();
        var bus = proposal.bus();
        String description = bus != null ? "%s 버스 · %s %s 출발 → %s %s 도착 (TAGO 시간표)".formatted(
                bus.grade(), bus.originName(), bus.departureAt(), bus.destinationName(), bus.arrivalAt())
                : train == null ? null : "%s %s편 · %s %s 출발 → %s %s 도착 (TAGO 시간표)".formatted(
                train.grade(), train.trainNumber(), train.origin().label + "역", train.departureAt(),
                train.destination().label + "역", train.arrivalAt());
        if (proposal.returnTrain() != null) {
            var back = proposal.returnTrain();
            description += "\n돌아오는 편: %s %s편 · %s역 %s 출발 → %s역 %s 도착".formatted(back.grade(), back.trainNumber(),
                    back.origin().label, back.departureAt(), back.destination().label, back.arrivalAt());
        } else if (proposal.returnBus() != null) {
            var back = proposal.returnBus();
            description += "\n돌아오는 편: %s 버스 · %s %s 출발 → %s %s 도착".formatted(back.grade(),
                    back.originName(), back.departureAt(), back.destinationName(), back.arrivalAt());
        }
        if (proposal.flight() != null) {
            description = flight("가는 편", proposal.flight()) + (proposal.returnFlight() == null ? "" : "\n" + flight("돌아오는 편", proposal.returnFlight()));
        }
        var input = new PlanCreateRequest(proposal.title(), proposal.regionId(), proposal.startDate(), proposal.endDate(),
                proposal.travelerCount(), proposal.budget(), description, proposal.transportType(), false);
        var created = plans.create(memberId, input);
        var days = planMapper.findDays(created.planId());
        if (days.size() != proposal.days().size()) {
            throw new IllegalStateException("새 계획의 날짜별 일정이 생성되지 않았습니다.");
        }

        // 기존 계획 API의 관광지 검증과 버전 갱신을 같은 트랜잭션에서 재사용한다.
        int version = created.version();
        for (int i = 0; i < days.size(); i++) {
            var day = days.get(i);
            var proposedDay = proposal.days().get(i);
            if (!day.travelDate().equals(proposedDay.travelDate())) {
                throw new IllegalStateException("새 계획과 제안의 여행 날짜가 일치하지 않습니다.");
            }
            for (var item : proposedDay.items()) {
                version = plans.addItem(memberId, created.planId(), day.dayId(),
                        new PlanItemCreateRequest(item.attractionId(), item.visitOrder(), item.startTime(), item.endTime(), null,
                                item.estimatedCost() == null ? null : java.math.BigDecimal.valueOf(item.estimatedCost()),
                                null, version)).version();
            }
        }
        saveExpenses(created.planId(), proposal.budgetDetail());
        return markApproved(memberId, suggestionId, created.planId(), version);
    }

    /** 제안의 항목별 예산을 여행 경비의 예상 금액으로 옮긴다. 실제 지출은 사용자가 입력한다. */
    private void saveExpenses(long planId, PlannerBudget.Detail budget) {
        if (budget == null || budget.lines() == null) return;
        var items = planMapper.findItems(planId).stream().collect(java.util.stream.Collectors.toMap(
                item -> item.attractionId(), item -> item.itemId(), (first, second) -> first));
        for (var line : budget.lines()) {
            String title = line.title().length() > 100 ? line.title().substring(0, 100) : line.title();
            String memo = switch (line.source()) {
                case "TAGO" -> "시간표 기준 요금";
                case "TOUR_API" -> "비수기 주중 최저 요금 기준";
                case "GOOD_PRICE" -> "등록된 메뉴 가격 기준";
                case "AVERAGE" -> "전국 평균 외식비 기준";
                default -> "추정 금액";
            };
            var row = new TravelExpenseMapper.ExpenseInsert(planId, new ExpenseWriteRequest(
                    line.attractionId() == null ? null : items.get(line.attractionId()), line.category(), title,
                    java.math.BigDecimal.valueOf(line.amount()), null, line.date(), "AI 일정 · " + memo));
            if (expenses.insert(row) != 1) throw new IllegalStateException("예상 경비를 저장하지 못했습니다.");
        }
    }

    private Approval approveWeatherChange(long memberId, long suggestionId, Integer expectedVersion, DecisionRow row) {
        if (expectedVersion == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "날씨 변경 제안에는 expectedVersion이 필요합니다.");
        }
        if (row.planId() == null || row.baseVersion() == null) throw invalidProposal();

        long planId = row.planId();
        var plan = planMapper.lockPlan(planId);
        if (plan == null || plan.memberId() != memberId) {
            throw new ApiException(HttpStatus.NOT_FOUND, "PLAN_NOT_FOUND", "여행 계획을 찾을 수 없습니다.");
        }
        if (plan.version() != row.baseVersion() || plan.version() != expectedVersion) throw versionConflict();
        // AI 일정은 초안으로 저장되므로 초안에도 날씨 제안을 적용할 수 있다.
        if (plan.status() != Status.DRAFT && plan.status() != Status.CONFIRMED && plan.status() != Status.IN_PROGRESS) {
            throw new ApiException(HttpStatus.CONFLICT, "AI_SUGGESTION_PLAN_STATE_CONFLICT", "현재 여행 상태에서는 날씨 제안을 적용할 수 없습니다.");
        }

        var change = readReplacement(row.proposedPlan());
        if (planMapper.lockItem(planId, change.itemId()) == null) throw invalidProposal();
        var items = planMapper.findItems(planId);
        var item = items.stream().filter(candidate -> candidate.itemId() == change.itemId()).findFirst()
                .orElseThrow(AiSuggestionDecisionService::invalidProposal);
        if (!"PLANNED".equals(item.status()) || planMapper.hasVisitRecord(item.itemId())) {
            throw new ApiException(HttpStatus.CONFLICT, "AI_SUGGESTION_ITEM_STATE_CONFLICT", "방문 예정 상태의 일정만 변경할 수 있습니다.");
        }
        if (item.attractionId() != change.beforeId()
                || items.stream().anyMatch(candidate -> candidate.attractionId() == change.afterId())) {
            throw invalidProposal();
        }

        // 기존 일정 행의 관광지 ID만 바꿔 방문 순서와 연결된 경비 정보를 유지한다.
        if (planMapper.replaceWithIndoorAttraction(item.itemId(), change.beforeId(), change.afterId()) != 1) {
            throw invalidProposal();
        }
        if (planMapper.advanceVersion(planId, plan.version()) != 1) throw versionConflict();
        return markApproved(memberId, suggestionId, planId, plan.version() + 1);
    }

    private Replacement readReplacement(String stored) {
        JsonNode proposal;
        try {
            proposal = json.readTree(stored);
        } catch (JacksonException ex) {
            throw invalidProposal();
        }
        if (proposal == null) throw invalidProposal();
        var changes = proposal.path("changes");
        if (!changes.isArray() || changes.size() != 1) throw invalidProposal();
        var change = changes.get(0);
        if (!"REPLACE".equals(change.path("type").asString())) throw invalidProposal();
        long itemId = positiveId(change.path("itemId"));
        long beforeId = positiveId(change.path("before").path("attractionId"));
        long afterId = positiveId(change.path("after").path("attractionId"));
        if (beforeId == afterId) throw invalidProposal();
        return new Replacement(itemId, beforeId, afterId);
    }

    private static long positiveId(JsonNode value) {
        if (!value.isIntegralNumber() || !value.canConvertToLong() || value.asLong() <= 0) throw invalidProposal();
        return value.asLong();
    }

    private Approval markApproved(long memberId, long suggestionId, long planId, int version) {
        Instant at = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        if (suggestions.approve(memberId, suggestionId, planId, version, at) != 1) throw notPending();
        return new Approval(suggestionId, planId, "APPROVED", version, at);
    }

    private static ApiException versionConflict() {
        return new ApiException(HttpStatus.CONFLICT, "PLAN_VERSION_CONFLICT", "계획이 변경됐습니다. 다시 조회해 주세요.");
    }

    private record Replacement(long itemId, long beforeId, long afterId) {}

    @Transactional
    public Rejection reject(long memberId, long suggestionId) {
        lockPending(memberId, suggestionId);
        Instant at = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        if (suggestions.reject(memberId, suggestionId, at) != 1) {
            throw notPending();
        }
        return new Rejection(suggestionId, "REJECTED", at);
    }

    private DecisionRow lockPending(long memberId, long suggestionId) {
        var row = suggestions.lockOwned(memberId, suggestionId);
        if (row == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "AI_SUGGESTION_NOT_FOUND", "AI 일정 제안을 찾을 수 없습니다.");
        }
        if ("EXPIRED".equals(row.status()) || "PENDING".equals(row.status()) && row.expired()) {
            throw new ApiException(HttpStatus.GONE, "AI_SUGGESTION_EXPIRED", "AI 일정 제안이 만료되었습니다.");
        }
        if (!"PENDING".equals(row.status())) {
            throw notPending();
        }
        return row;
    }

    private AiPlanSuggestionService.ProposedPlan readValidProposal(String stored) {
        AiPlanSuggestionService.ProposedPlan proposal;
        try {
            proposal = json.readValue(stored, AiPlanSuggestionService.ProposedPlan.class);
        } catch (JacksonException ex) {
            throw invalidProposal();
        }
        if (proposal == null || proposal.days() == null || proposal.startDate() == null || proposal.endDate() == null) {
            throw invalidProposal();
        }
        var input = new PlanCreateRequest(proposal.title(), proposal.regionId(), proposal.startDate(), proposal.endDate(),
                proposal.travelerCount(), proposal.budget(), null, proposal.transportType(), false);
        long length = ChronoUnit.DAYS.between(proposal.startDate(), proposal.endDate()) + 1;
        if (!validator.validate(input).isEmpty() || length < 1 || length > 7 || proposal.days().size() != length) {
            throw invalidProposal();
        }
        var used = new java.util.HashSet<Long>();
        for (int i = 0; i < proposal.days().size(); i++) {
            var day = proposal.days().get(i);
            if (day == null || !proposal.startDate().plusDays(i).equals(day.travelDate())
                    || day.items() == null || (day.items().isEmpty() && (i != 0 || proposal.train() == null && proposal.bus() == null && proposal.flight() == null)
                        && (i != proposal.days().size() - 1 || proposal.returnTrain() == null && proposal.returnBus() == null
                            && proposal.returnFlight() == null))
                    || day.items().size() > PlannerPlaces.MAX_ITEMS) {
                throw invalidProposal();
            }
            for (int position = 0; position < day.items().size(); position++) {
                var item = day.items().get(position);
                if (item == null || item.attractionId() <= 0 || item.visitOrder() != position + 1
                        || !used.add(item.attractionId())) {
                    throw invalidProposal();
                }
            }
        }
        return proposal;
    }

    private static String flight(String label, com.ssafy.myrealssafy.transport.FlightTimetable.Flight flight) {
        return "%s: %s %s · %s %s 출발 → %s %s 도착 (TAGO 시간표)".formatted(label, flight.airline(), flight.flightNumber(),
                flight.origin().label, flight.departureAt(), flight.destination().label, flight.arrivalAt());
    }

    private static ApiException invalidProposal() {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "AI_SUGGESTION_INVALID", "저장된 제안 일정을 적용할 수 없습니다.");
    }

    private static ApiException notPending() {
        return new ApiException(HttpStatus.CONFLICT, "AI_SUGGESTION_NOT_PENDING", "이미 처리된 AI 일정 제안입니다.");
    }

    public record Approval(long suggestionId, long planId, String status, int planVersion, Instant approvedAt) {}
    public record Rejection(long suggestionId, String status, Instant rejectedAt) {}
}
