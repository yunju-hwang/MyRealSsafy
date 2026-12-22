package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.ai.dto.AiConversationView.Type;
import com.ssafy.myrealssafy.ai.dto.PlannerConditions;
import com.ssafy.myrealssafy.ai.mapper.AiConversationMapper;
import com.ssafy.myrealssafy.ai.mapper.AiConversationMapper.InsertMessage;
import com.ssafy.myrealssafy.ai.mapper.AiConversationMapper.SavedConditions;
import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper;
import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.member.dto.TravelPreference;
import com.ssafy.myrealssafy.member.service.MemberPreferenceService;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.json.JsonMapper;

@Service
public class AiPlannerMessageService {
    private final AiConversationMapper conversations;
    private final AttractionCatalogMapper attractions;
    private final MemberPreferenceService preferences;
    private final PlannerConditionExtractor extractor;
    private final JsonMapper json;
    private final TransactionTemplate transaction;

    public AiPlannerMessageService(AiConversationMapper conversations, AttractionCatalogMapper attractions,
            MemberPreferenceService preferences, PlannerConditionExtractor extractor, JsonMapper json,
            PlatformTransactionManager transactions) {
        this.conversations = conversations;
        this.attractions = attractions;
        this.preferences = preferences;
        this.extractor = extractor;
        this.json = json;
        this.transaction = new TransactionTemplate(transactions);
    }

    public Reply send(long memberId, long conversationId, String message) {
        var conversation = conversations.findOwned(memberId, conversationId);
        if (conversation == null) {
            throw missingConversation();
        }
        if (conversation.conversationType() != Type.PLANNER) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "AI_CONVERSATION_TYPE_UNSUPPORTED",
                    "여행 조건 수집은 플래너 대화에서 사용할 수 있습니다.");
        }

        var saved = conversations.findLatestConditions(conversationId);
        var previous = saved == null ? new PlannerConditions(null, null, null, null, null, null, null)
                : json.readValue(saved.conditionsJson(), PlannerConditions.class);
        var regions = attractions.findRegions(null);
        var conditions = previous.merge(extractor.extract(message.strip(), previous, regions));
        validate(conditions, regions);
        Map<String, String> missing = new LinkedHashMap<>();
        if (conditions.regionId() == null) missing.put("regionId", "어느 지역으로 여행을 가시나요?");
        if (conditions.startDate() == null) missing.put("startDate", "여행 시작일은 언제인가요?");
        else if (conditions.startDate().isBefore(LocalDate.now(ZoneId.of("Asia/Seoul")))) {
            missing.put("startDate", "여행 시작일이 이미 지났어요. 언제 출발하시나요?");
        }
        if (conditions.endDate() == null) missing.put("endDate", "여행 종료일은 언제인가요?");
        if (conditions.travelerCount() == null) missing.put("travelerCount", "몇 명이 여행하시나요?");
        if (conditions.budget() == null && !Boolean.TRUE.equals(conditions.budgetUndecided())) {
            missing.put("budget", "전체 예산은 얼마인가요? 정하지 않았다면 '예산 미정'이라고 알려주세요.");
        }
        if (conditions.transportType() == null) missing.put("transportType", "무엇을 타고 가시나요? (대중교통, 자가용, 렌터카)");
        // 자가용 여행은 출발지가 없어도 되지만, 제주는 항공편을 골라야 해서 항상 묻는다.
        boolean jeju = regions.stream().anyMatch(region -> Objects.equals(region.regionId(), conditions.regionId()) && region.regionCode().startsWith("50"));
        if (conditions.origin() == null && (jeju || conditions.transportType() == null || PlannerTransport.transit(conditions.transportType()))) {
            missing.put("origin", "어디에서 출발하시나요? 사는 지역이나 가까운 역을 알려주세요.");
        }
        var questions = List.copyOf(missing.values());
        String understood = summary(conditions, regions);
        String answer = (understood.isEmpty() ? "" : understood + "(으)로 이해했어요. ")
                + (questions.isEmpty() ? "필요한 정보를 모두 받았어요. 일정을 생성할 수 있어요." : String.join(" ", questions));
        var savedPreferences = conditions.preferences() == null ? preferences.get(memberId) : List.<TravelPreference>of();

        // 외부 모델 호출은 잠금 밖에서 실행한다. 먼저 저장된 다른 답변이 있으면 이전 조건을 덮어쓰지 않는다.
        Long messageId = transaction.execute(status -> {
            if (conversations.lockOwned(memberId, conversationId) == null) {
                throw missingConversation();
            }
            if (!Objects.equals(messageId(saved), messageId(conversations.findLatestConditions(conversationId)))) {
                throw new ApiException(HttpStatus.CONFLICT, "AI_CONVERSATION_CHANGED", "대화가 변경됐습니다. 다시 시도해 주세요.");
            }
            save(new InsertMessage(conversationId, "USER", message.strip(), null));
            var assistant = new InsertMessage(conversationId, "ASSISTANT", answer,
                    json.writeValueAsString(Map.of("plannerConditions", conditions)));
            save(assistant);
            conversations.touch(conversationId);
            return assistant.getMessageId();
        });
        return new Reply(conversationId, Type.PLANNER, Objects.requireNonNull(messageId), "ASSISTANT", answer,
                conditions, savedPreferences, List.copyOf(missing.keySet()), questions, questions.isEmpty());
    }

    /** 잘못 이해한 조건을 사용자가 바로 고칠 수 있도록 지금까지 받은 내용을 보여준다. */
    static String summary(PlannerConditions conditions, List<AttractionCatalogMapper.Region> regions) {
        var parts = new java.util.ArrayList<String>();
        if (conditions.origin() != null) parts.add(conditions.origin() + " 출발");
        regions.stream().filter(region -> Objects.equals(region.regionId(), conditions.regionId())).findFirst()
                .ifPresent(region -> parts.add(region.regionName() + " 여행"));
        if (conditions.startDate() != null) {
            parts.add(conditions.endDate() == null ? conditions.startDate() + "부터" : conditions.startDate() + "~" + conditions.endDate());
        }
        if (conditions.travelerCount() != null) parts.add(conditions.travelerCount() + "명");
        if (conditions.budget() != null) parts.add("예산 %,d원".formatted(conditions.budget().longValue()));
        else if (Boolean.TRUE.equals(conditions.budgetUndecided())) parts.add("예산 미정");
        if (conditions.transportType() != null) {
            parts.add(switch (conditions.transportType()) {
                case "PUBLIC_TRANSPORT" -> "대중교통";
                case "CAR" -> "자가용";
                case "RENTAL_CAR" -> "렌터카";
                case "WALK" -> "도보";
                case "BICYCLE" -> "자전거";
                default -> conditions.transportType();
            });
        }
        if (Boolean.FALSE.equals(conditions.roundTrip())) parts.add("편도");
        return String.join(" · ", parts);
    }

    static void validate(PlannerConditions conditions, List<AttractionCatalogMapper.Region> regions) {
        if (conditions.regionId() != null && regions.stream().noneMatch(region -> region.regionId() == conditions.regionId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "REGION_NOT_FOUND", "여행 지역을 찾을 수 없습니다.");
        }
        var start = conditions.startDate();
        var end = conditions.endDate();
        if ((start != null && (start.getYear() < 1000 || start.getYear() > 9999))
                || (end != null && (end.getYear() < 1000 || end.getYear() > 9999))
                || (start != null && end != null && (end.isBefore(start) || ChronoUnit.DAYS.between(start, end) >= 366))) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_PLAN_DATE_RANGE", "여행 기간은 1~366일이어야 합니다.");
        }
        if ((conditions.travelerCount() != null && conditions.travelerCount() <= 0)
                || (conditions.budget() != null && (conditions.budget().signum() < 0
                || conditions.budget().scale() > 2 || conditions.budget().precision() - conditions.budget().scale() > 13))
                || (conditions.origin() != null && conditions.origin().length() > 100)
                || (conditions.transportType() != null && conditions.transportType().length() > 30)
                || (conditions.preferences() != null && (conditions.preferences().size() > 20
                || conditions.preferences().stream().anyMatch(value -> value == null || value.isBlank() || value.length() > 100)))) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_PLANNER_CONDITIONS", "여행 조건을 확인해 주세요.");
        }
    }

    private void save(InsertMessage message) {
        if (conversations.insertMessage(message) != 1 || message.getMessageId() == null) {
            throw new IllegalStateException("AI 대화 메시지를 저장하지 못했습니다.");
        }
    }

    private static Long messageId(SavedConditions conditions) {
        return conditions == null ? null : conditions.messageId();
    }

    private static ApiException missingConversation() {
        return new ApiException(HttpStatus.NOT_FOUND, "AI_CONVERSATION_NOT_FOUND", "AI 대화를 찾을 수 없습니다.");
    }

    public record Reply(long conversationId, Type conversationType, long messageId, String role, String content,
                        PlannerConditions conditions, List<TravelPreference> savedPreferences,
                        List<String> missingFields, List<String> questions, boolean ready) {}
}
