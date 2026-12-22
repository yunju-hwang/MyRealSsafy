package com.ssafy.myrealssafy.ai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;

import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Day;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Item;
import com.ssafy.myrealssafy.ai.service.PlannerPlaces.Lodging;
import com.ssafy.myrealssafy.ai.service.PlannerPlaces.Price;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PlannerBudgetTest {
    private final LocalDate date = LocalDate.of(2030, 1, 12);

    @Test
    void totalEqualsLinesAndMatchesSummary() {
        var limit = PlannerCost.limit(2, 2, "대중교통", null);
        var items = List.of(new Item(1, "박물관", 1, 12_000L, null, null, "ATTRACTION"), new Item(2, "해변", 2, 0L, null, null, "ATTRACTION"),
                new Item(3, "국밥집", 3, 16_000L, null, null, "MEAL", new Price(8_000, "LOW", "GOOD_PRICE"), null));
        var fares = List.of(new PlannerBudget.Line("교통", "KTX", date, 100_000, "TAGO", null));
        var detail = PlannerBudget.build(List.of(new Day(date, items), new Day(date.plusDays(1), List.of())),
                List.of(lodging(10, 80_000), lodging(11, 50_000)), fares, limit, 2, new BigDecimal("250000"));
        assertEquals(detail.total(), detail.lines().stream().mapToLong(PlannerBudget.Line::amount).sum());
        assertEquals(Map.of("교통", 116_000L, "숙박", 80_000L, "식비", 60_000L, "관광", 12_000L), detail.categories());
        assertEquals(new BigDecimal("-18000"), detail.remaining());
        assertEquals(134_000, detail.perPerson());
        var summary = PlannerCost.summarize(detail, limit, 100_000L, true);
        assertEquals(detail.total(), summary.total());
        assertEquals(16_000, summary.transport());
        assertEquals(11L, PlannerBudget.cheapestFirst(List.of(lodging(10, 80_000), lodging(11, 50_000))).get(0).attractionId());
    }

    @Test
    void travelUsesTransportModeAndIncludesTripToStation() {
        var station = new PlannerRoute.Place("부산역", new PlannerWeather.Point(new BigDecimal("35.1151"), new BigDecimal("129.0414")));
        var beach = new PlannerWeather.Point(new BigDecimal("35.159"), new BigDecimal("129.160"));
        var day = new Day(date, List.of(new Item(1, "해운대", 1, 0L), new Item(2, "식당", 2, 0L)));
        var transit = PlannerRoute.withTravel(day, station, station, PlannerRoute.Mode.TRANSIT, Map.of(1L, beach, 2L, beach));
        assertEquals("부산역", transit.items().get(0).travel().from());
        assertEquals(PlannerRoute.Mode.WALK, transit.items().get(1).travel().method());
        assertEquals("식당", transit.returnTravel().from());
        var car = PlannerRoute.withTravel(day, station, null, PlannerRoute.Mode.CAR, Map.of(1L, beach, 2L, beach));
        assertEquals(true, car.items().get(0).travel().minutes() < transit.items().get(0).travel().minutes());
        assertEquals(null, car.returnTravel());
    }

    private Lodging lodging(long id, long price) {
        return new Lodging(id, "숙소" + id, null, BigDecimal.ONE, BigDecimal.ONE, 0, date, 1, price, price, "ESTIMATED", false, false, "");
    }
}
