package com.ssafy.myrealssafy.ai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.ssafy.myrealssafy.ai.dto.PlannerConditions;
import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper.Region;
import java.util.List;
import org.junit.jupiter.api.Test;

class PlannerConditionTest {
    private final List<Region> regions = List.of(new Region(27, null, "27", "대구광역시", 1), new Region(26, null, "26", "부산광역시", 1));

    @Test
    void homeIsNotMistakenForDestination() {
        var parsed = conditions(27L, "대구 동성로");
        assertNull(PlannerConditionExtractor.withoutOriginAsDestination(parsed, "대구 동성로 근처 살아", regions).regionId());
        assertEquals(27L, PlannerConditionExtractor.withoutOriginAsDestination(parsed, "대구 살고 대구 여행할래", regions).regionId());
        assertEquals(26L, PlannerConditionExtractor.withoutOriginAsDestination(conditions(26L, "대구"), "대구에서 부산 갈래", regions).regionId());
    }

    @Test
    void nightsDecideEndDateAndGuessedDatesAreDropped() {
        var today = java.time.LocalDate.of(2026, 12, 22);
        var guessed = dates(today, today.plusDays(4), 3);
        var first = PlannerConditionExtractor.withoutGuessedDates(guessed, "제주도로 3박 4일동안 여행 가고 싶어요");
        assertNull(first.startDate());
        assertEquals(3, first.nights());
        var later = java.time.LocalDate.of(2027, 1, 3);
        var merged = first.merge(PlannerConditionExtractor.withoutGuessedDates(dates(later, null, null), "1월 3일에 출발할게"));
        assertEquals(later.plusDays(3), merged.endDate());
        assertEquals(later.plusDays(1), merged.merge(dates(null, later.plusDays(1), null)).endDate());
        assertEquals(today, PlannerConditionExtractor.withoutGuessedDates(guessed, "오늘부터 3박 4일").startDate());
    }

    @Test
    void budgetIsCalculatedFromMessage() {
        assertEquals(new java.math.BigDecimal("700000"), budget("70만원이고 부산에 살아", 3));
        assertEquals(new java.math.BigDecimal("600000"), budget("1인당 30만원", 2));
        assertEquals(new java.math.BigDecimal("1500000"), budget("1.5백만원 정도", 2));
        assertEquals(new java.math.BigDecimal("350000"), budget("350,000원", 2));
        assertNull(budget("한 명당 30만원", null));
        // 금액이 둘이면 어느 쪽이 예산인지 모델의 판단을 따른다.
        assertEquals(new java.math.BigDecimal("1"), budget("50만원에서 70만원 사이", 2));
    }

    private static java.math.BigDecimal budget(String message, Integer travelers) {
        return PlannerConditionExtractor.withExactBudget(new PlannerConditions(null, null, null, null, java.math.BigDecimal.ONE, null, null), message, travelers).budget();
    }

    private static PlannerConditions dates(java.time.LocalDate start, java.time.LocalDate end, Integer nights) {
        return new PlannerConditions(null, start, end, null, null, null, null, null, null, null, null, nights);
    }

    @Test
    void mergeKeepsEarlierAnswers() {
        var merged = conditions(26L, "수원시").merge(conditions(null, null));
        assertEquals(26L, merged.regionId());
        assertEquals("수원시", merged.origin());
        assertEquals("수원시 출발 · 부산광역시 여행", AiPlannerMessageService.summary(merged, regions));
    }

    private static PlannerConditions conditions(Long regionId, String origin) {
        return new PlannerConditions(regionId, null, null, null, null, null, null, origin, null, null, null, null);
    }
}
