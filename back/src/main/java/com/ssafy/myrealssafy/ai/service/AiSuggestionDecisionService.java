package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper;
import com.ssafy.myrealssafy.ai.mapper.AiPlanSuggestionMapper.DecisionRow;
import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.plan.dto.PlanCreateRequest;
import com.ssafy.myrealssafy.plan.dto.PlanItemCreateRequest;
import com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper;
import com.ssafy.myrealssafy.plan.service.TravelPlanService;
import jakarta.validation.Validator;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.json.JsonMapper;

@Service
public class AiSuggestionDecisionService {
    private final AiPlanSuggestionMapper suggestions;
    private final TravelPlanService plans;
    private final TravelPlanMapper planMapper;
    private final JsonMapper json;
    private final Validator validator;

    public AiSuggestionDecisionService(AiPlanSuggestionMapper suggestions, TravelPlanService plans,
            TravelPlanMapper planMapper, JsonMapper json, Validator validator) {
        this.suggestions = suggestions;
        this.plans = plans;
        this.planMapper = planMapper;
        this.json = json;
        this.validator = validator;
    }

    @Transactional
    public Approval approve(long memberId, long suggestionId, Integer expectedVersion) {
        var row = lockPending(memberId, suggestionId);
        if (!"CREATE".equals(row.suggestionType()) || row.planId() != null || row.baseVersion() != null) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "AI_SUGGESTION_TYPE_UNSUPPORTED",
                    "현재는 새 여행 일정 제안만 승인할 수 있습니다.");
        }
        if (expectedVersion != null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "새 여행 계획에는 expectedVersion이 필요하지 않습니다.");
        }
        var proposal = readValidProposal(row.proposedPlan());
        var input = new PlanCreateRequest(proposal.title(), proposal.regionId(), proposal.startDate(), proposal.endDate(),
                proposal.travelerCount(), proposal.budget(), null, proposal.transportType(), false);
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
                        new PlanItemCreateRequest(item.attractionId(), item.visitOrder(), null, null, null, null,
                                null, version)).version();
            }
        }
        Instant at = Instant.now().truncatedTo(ChronoUnit.SECONDS);
        if (suggestions.approve(memberId, suggestionId, created.planId(), version, at) != 1) {
            throw notPending();
        }
        return new Approval(suggestionId, created.planId(), "APPROVED", version, at);
    }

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
                    || day.items() == null || day.items().isEmpty() || day.items().size() > 3) {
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

    private static ApiException invalidProposal() {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "AI_SUGGESTION_INVALID", "저장된 제안 일정을 적용할 수 없습니다.");
    }

    private static ApiException notPending() {
        return new ApiException(HttpStatus.CONFLICT, "AI_SUGGESTION_NOT_PENDING", "이미 처리된 AI 일정 제안입니다.");
    }

    public record Approval(long suggestionId, long planId, String status, int planVersion, Instant approvedAt) {}
    public record Rejection(long suggestionId, String status, Instant rejectedAt) {}
}
