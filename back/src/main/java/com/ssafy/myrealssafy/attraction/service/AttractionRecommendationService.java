package com.ssafy.myrealssafy.attraction.service;

import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper;
import com.ssafy.myrealssafy.member.dto.TravelPreference;
import com.ssafy.myrealssafy.member.service.MemberPreferenceService;
import java.math.BigDecimal;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AttractionRecommendationService {

    private final AttractionCatalogMapper catalog;
    private final MemberPreferenceService preferences;

    public AttractionRecommendationService(AttractionCatalogMapper catalog, MemberPreferenceService preferences) {
        this.catalog = catalog;
        this.preferences = preferences;
    }

    @Transactional(readOnly = true)
    public List<Recommendation> recommend(long memberId, Long regionId, Integer typeId, int size) {
        Map<Integer, Integer> scores = new HashMap<>();
        for (TravelPreference preference : preferences.get(memberId)) {
            int weight = switch (preference.type()) {
                case "PRIORITY_1" -> 5;
                case "PRIORITY_2" -> 4;
                case "PRIORITY_3", "PLACE", "TRAVEL_GOAL" -> 3;
                case "FOOD" -> "NO_PREFERENCE".equals(preference.value()) ? 0 : 2;
                default -> 0;
            };
            if (weight > 0) {
                for (int matchedType : matchedTypes(preference)) {
                    scores.merge(matchedType, weight, Integer::sum);
                }
            }
        }

        return catalog.findRecommendations(regionId, typeId, scores, size).stream().map(row -> {
            String reason = row.landmarkPriority() != null ? "이 지역 첫 방문에 추천하는 대표 명소예요."
                    : row.score() > 0 ? "저장한 여행 취향과 관광지 유형이 일치해요."
                    : row.hubRank() != null ? "한국관광공사 중심 관광지 순위를 반영했어요."
                    : row.popularity() > 0 ? "회원의 찜과 방문 기록을 기준으로 추천해요."
                    : "선택한 검색 조건에 해당하는 관광지예요.";
            return new Recommendation(row.attractionId(), row.name(), row.typeId(), row.address(),
                    row.latitude(), row.longitude(), row.score(), reason, row.hubRank(), row.landmarkPriority(),
                    row.environmentType());
        }).toList();
    }

    /** 회원이 선택한 지역에서 찜한 장소를 최근 순으로 돌려준다. */
    @Transactional(readOnly = true)
    public List<Recommendation> bookmarked(long memberId, long regionId) {
        return catalog.findBookmarkedRecommendations(memberId, regionId).stream().map(row -> new Recommendation(row.attractionId(),
                row.name(), row.typeId(), row.address(), row.latitude(), row.longitude(), row.score(), "찜한 장소예요.",
                row.hubRank(), row.landmarkPriority(), row.environmentType())).toList();
    }

    private static List<Integer> matchedTypes(TravelPreference preference) {
        if ("FOOD".equals(preference.type())) {
            return List.of(39);
        }
        // TourAPI의 대분류로 확인할 수 있는 항목만 점수에 반영한다.
        return switch (preference.value()) {
            case "FOOD", "CAFE" -> List.of(39);
            case "ACCOMMODATION" -> List.of(32);
            case "HISTORY_CULTURE", "HISTORIC_SITE", "MUSEUM" -> List.of(12, 14);
            case "ADVENTURE", "ACTIVITY", "EXPERIENCE" -> List.of(28);
            case "SHOPPING", "MARKET" -> List.of(38);
            case "FESTIVAL" -> List.of(15);
            case "SIGHTSEEING", "NATURE", "LANDMARK_COLLECTION", "FAMOUS_ATTRACTION", "VIEWPOINT", "LANDMARK" -> List.of(12);
            default -> List.of();
        };
    }

    public record Recommendation(long attractionId, String name, int typeId, String address, BigDecimal latitude,
                                 BigDecimal longitude, int score, String reason, Integer hubRank, Integer landmarkPriority,
                                 String environmentType) {}
}
