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
                List.of(lodging(10, 80_000), lodging(11, 50_000)), fares, limit, 2, new BigDecimal("210000"), PlannerRoute.Mode.TRANSIT);
        assertEquals(detail.total(), detail.lines().stream().mapToLong(PlannerBudget.Line::amount).sum());
        assertEquals(Map.of("교통", 100_000L, "숙박", 80_000L, "식비", 28_000L, "관광", 12_000L), detail.categories());
        assertEquals(new BigDecimal("-10000"), detail.remaining());
        assertEquals(110_000, detail.perPerson());
        var summary = PlannerCost.summarize(detail, limit, 100_000L, true);
        assertEquals(detail.total(), summary.total());
        assertEquals(0, summary.transport());
        assertEquals(11L, PlannerBudget.cheapestFirst(List.of(lodging(10, 80_000), lodging(11, 50_000))).get(0).attractionId());
    }

    @Test
    void fitsBudgetByReplacingMealThenRemovingCafeAndKeepsProtectedStop() {
        var cheap = place(4, "국밥집", 8_000);
        var expensive = place(3, "한우집", 45_000).withSelected(true);
        var items = List.of(stop(1, "박물관", 12_000), stop(2, "찜한 전시관", 12_000),
                new Item(3, "한우집", 3, 90_000L, java.time.LocalTime.NOON, java.time.LocalTime.of(13, 0), "MEAL", expensive.price(), null),
                new Item(5, "카페", 4, 10_000L, java.time.LocalTime.of(14, 0), java.time.LocalTime.of(15, 0), "CAFE", new Price(5_000, "LOW", "ESTIMATED"), null));
        var day = new Day(date, items, null, List.of(new PlannerPlaces.FoodSlot("LUNCH", "박물관", 3L, List.of(expensive, cheap))));
        var limit = PlannerCost.limit(1, 2, "대중교통", null);
        java.util.function.BiFunction<List<Day>, List<Lodging>, PlannerBudget.Plan> price = (days, rooms) -> new PlannerBudget.Plan(days, rooms,
                PlannerBudget.build(days, rooms, List.of(), limit, 2, new BigDecimal("50000"), PlannerRoute.Mode.TRANSIT), 2);
        var plan = PlannerBudget.fit(List.of(day), List.of(), new BigDecimal("50000"), java.util.Set.of(2L), price);
        // 식당을 바꾸고 카페를 뺀 뒤에도 넘으면 찜하지 않은 유료 관광지를 뺀다.
        assertEquals(true, plan.fits());
        assertEquals(List.of(2L, 4L), plan.days().get(0).items().stream().filter(item -> item.attractionId() != 1).map(Item::attractionId).toList());
        assertEquals(4L, plan.days().get(0).foodRecommendations().get(0).selectedAttractionId());
        assertEquals(null, plan.shortage());
        // 아무리 줄여도 부족하면 막지 않고 가장 저렴한 일정과 부족한 금액을 돌려준다.
        var tight = PlannerBudget.fit(List.of(day), List.of(), new BigDecimal("1000"), java.util.Set.of(2L), (days, rooms) -> new PlannerBudget.Plan(days, rooms,
                PlannerBudget.build(days, rooms, List.of(), limit, 2, new BigDecimal("1000"), PlannerRoute.Mode.TRANSIT), 2));
        assertEquals(false, tight.fits());
        long shortage = tight.detail().total() - 1_000;
        assertEquals(true, tight.shortage().contains("%,d원이 부족해요".formatted(shortage)));
        assertEquals(true, tight.detail().total() <= plan.detail().total());
    }

    @Test
    void removesExpensiveLunchOnlyWhenItIsNotProtected() {
        var lunch = new Item(3, "한우집", 2, 90_000L, java.time.LocalTime.NOON, java.time.LocalTime.of(13, 0), "MEAL", new Price(45_000, "HIGH", "ESTIMATED"), null);
        var day = new Day(date, List.of(stop(1, "해변", 0), lunch));
        var limit = PlannerCost.limit(1, 2, "대중교통", null);
        var budget = new BigDecimal("40000");
        java.util.function.BiFunction<List<Day>, List<Lodging>, PlannerBudget.Plan> price = (days, rooms) -> new PlannerBudget.Plan(days, rooms,
                PlannerBudget.build(days, rooms, List.of(), limit, 2, budget, PlannerRoute.Mode.TRANSIT), 2);
        var reduced = PlannerBudget.fit(List.of(day), List.of(), budget, java.util.Set.of(), price);
        assertEquals(true, reduced.fits());
        assertEquals(List.of(1L), reduced.days().get(0).items().stream().map(Item::attractionId).toList());
        // 찜하거나 요청한 식당은 남기고 부족한 금액을 알린다.
        var kept = PlannerBudget.fit(List.of(day), List.of(), budget, java.util.Set.of(3L), price);
        assertEquals(2, kept.days().get(0).items().size());
        assertEquals(true, kept.shortage().contains("부족해요"));
    }

    private static Item stop(long id, String name, long cost) {
        return new Item(id, name, 1, cost, java.time.LocalTime.of(10, 0), java.time.LocalTime.of(11, 0), "ATTRACTION");
    }

    private static PlannerFood.Ranked place(long id, String name, long price) {
        return new PlannerFood.Ranked(1, id, name, "", null, null, null, null, BigDecimal.ONE, BigDecimal.ONE, 0, new Price(price, "", "ESTIMATED"), false, false, "");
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
