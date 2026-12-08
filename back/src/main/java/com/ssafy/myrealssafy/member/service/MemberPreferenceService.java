package com.ssafy.myrealssafy.member.service;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.member.dto.TravelPreference;
import com.ssafy.myrealssafy.member.mapper.MemberPreferenceMapper;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberPreferenceService {

    private static final Set<String> PRIORITIES =
            Set.of("FOOD", "ACCOMMODATION", "SIGHTSEEING", "EXPERIENCE", "REST", "PHOTO", "SAVINGS");
    private static final Set<String> RANKS = Set.of("PRIORITY_1", "PRIORITY_2", "PRIORITY_3");
    private static final Set<String> MULTI_SELECT = Set.of("TRAVEL_GOAL", "PLACE");
    private static final Map<String, Set<String>> OPTIONS = Map.of(
            "COMPANION", Set.of("SOLO", "PARTNER", "FRIENDS", "FAMILY", "COLLEAGUES", "PET", "GROUP", "UNDECIDED"),
            "TRAVEL_GOAL", Set.of("HEALING", "FOOD", "ADVENTURE", "PHOTO", "HISTORY_CULTURE", "SHOPPING",
                    "NATURE", "ACTIVITY", "LANDMARK_COLLECTION"),
            "SPENDING_STYLE", Set.of("FRUGAL", "VALUE", "SELECTIVE", "SPLURGE"),
            "PACE", Set.of("SLOW", "BALANCED", "PACKED", "FULL_DAY"),
            "PLACE", Set.of("SEA", "MOUNTAIN", "FOREST", "CITY_NIGHT", "RURAL_VILLAGE", "CAFE", "HISTORIC_SITE",
                    "MARKET", "THEME_PARK", "FESTIVAL", "FAMOUS_ATTRACTION", "HIDDEN_GEM", "MUSEUM", "SPA",
                    "VIEWPOINT", "LANDMARK"),
            "PLANNING_STYLE", Set.of("DETAILED", "MODERATE", "SPONTANEOUS"),
            "FOOD", Set.of("LOCAL_RECOMMENDED", "FAMOUS", "STREET_FOOD", "TRADITIONAL", "CAFE_DESSERT",
                    "FINE_DINING", "VALUE", "NO_PREFERENCE"),
            "PRIORITY_1", PRIORITIES, "PRIORITY_2", PRIORITIES, "PRIORITY_3", PRIORITIES);

    private final MemberPreferenceMapper mapper;

    public MemberPreferenceService(MemberPreferenceMapper mapper) {
        this.mapper = mapper;
    }

    public List<TravelPreference> get(long memberId) {
        return mapper.findAll(memberId);
    }

    @Transactional
    public List<TravelPreference> replace(long memberId, List<TravelPreference> preferences) {
        validate(preferences);
        // 같은 회원의 전체 저장을 직렬화해 서로 다른 요청의 답변이 섞이지 않도록 한다.
        if (mapper.lockActiveMember(memberId) == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "MEMBER_NOT_FOUND", "회원 정보를 찾을 수 없습니다.");
        }
        mapper.deleteAll(memberId);
        if (!preferences.isEmpty()) {
            mapper.insertAll(memberId, preferences);
        }
        return List.copyOf(preferences);
    }

    private static void validate(List<TravelPreference> preferences) {
        Map<String, Set<String>> selections = new HashMap<>();
        Set<String> priorities = new HashSet<>();
        for (TravelPreference preference : preferences) {
            String type = preference.type();
            String value = preference.value();
            if (!OPTIONS.getOrDefault(type, Set.of()).contains(value)) {
                throw invalid("지원하지 않는 여행 취향 항목 또는 선택값입니다.");
            }
            Set<String> values = selections.computeIfAbsent(type, ignored -> new HashSet<>());
            if ((!MULTI_SELECT.contains(type) && !values.isEmpty()) || !values.add(value)) {
                throw invalid("여행 취향 선택이 중복되었거나 선택 가능한 개수를 초과했습니다.");
            }
            if (RANKS.contains(type) && !priorities.add(value)) {
                throw invalid("한 우선순위 항목을 여러 순위에 배치할 수 없습니다.");
            }
        }
        if (!priorities.isEmpty() && priorities.size() != RANKS.size()) {
            throw invalid("여행 우선순위는 1순위부터 3순위까지 모두 선택해 주세요.");
        }
    }

    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message);
    }
}
