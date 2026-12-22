package com.ssafy.myrealssafy.ai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService;
import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService.NearbyAttraction;
import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService.NearbyPage;
import com.ssafy.myrealssafy.transport.KtxTimetable.Station;
import com.ssafy.myrealssafy.transport.KtxTimetable.Train;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.Test;

class KtxArrivalPlannerTest {
    @Test
    void arrangesNearbyAttractionMealAndCafeAfterArrival() {
        var catalog = mock(AttractionCatalogService.class);
        var park = stop(1, "수변공원");
        var restaurant = stop(2, "부산 식당");
        var cafe = stop(3, "부산 카페");
        when(catalog.nearby(anyDouble(), anyDouble(), eq(4500), eq(12L), eq(0), eq(100)))
                .thenReturn(new NearbyPage(List.of(stop(4, "남도해양열차"), park), 0, 100, 2, 1, false));
        when(catalog.nearby(anyDouble(), anyDouble(), eq(1800), eq(39L), eq(0), eq(100)))
                .thenReturn(new NearbyPage(List.of(restaurant, cafe), 0, 100, 2, 1, false));

        var date = LocalDate.of(2030, 1, 12);
        var train = new Train("121", "KTX", Station.SEOUL, Station.BUSAN, date.atTime(8, 0), date.atTime(10, 10), 59800L, "TAGO");
        var result = new KtxArrivalPlanner(catalog).schedule(train, new AiPlanSuggestionService.Day(date, List.of()),
                Set.of(), Set.of(4L), List.of("짠돌이"), 1, PlannerCost.limit(1, 1, "도보", BigDecimal.valueOf(25_000)));
        assertEquals(List.of("ATTRACTION", "MEAL", "CAFE"), result.items().stream().map(AiPlanSuggestionService.Item::kind).toList());
        assertEquals("수변공원", result.items().get(0).name());
        assertTrue(result.items().get(0).startTime().isAfter(train.arrivalAt().toLocalTime()));
        assertTrue(result.items().get(2).startTime().isAfter(result.items().get(1).endTime()));
    }

    private static NearbyAttraction stop(long id, String name) {
        return new NearbyAttraction(id, name, BigDecimal.valueOf(35.1151), BigDecimal.valueOf(129.0414), 0, true);
    }
}
