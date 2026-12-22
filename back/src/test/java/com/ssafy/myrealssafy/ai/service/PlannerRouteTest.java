package com.ssafy.myrealssafy.ai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Candidate;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Day;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Item;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.ModelInput;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class PlannerRouteTest {
    private final LocalDate date = LocalDate.of(2030, 1, 12);
    private final Candidate beach = candidate(1, "해운대해수욕장", 3, 1, "35.159", "129.160");
    private final Candidate gym = candidate(2, "강서체육공원", 1, null, "35.208", "128.970");
    private final Candidate village = candidate(3, "흰여울문화마을", 3, null, "35.078", "129.045");
    private final Candidate market = candidate(4, "국제시장", null, null, "35.101", "129.028").asBookmarked();

    @Test
    void localFacilityRanksBelowTouristAttractionDespiteDistrictRank() {
        var ranked = PlannerRoute.rank(List.of(gym, village, beach, market), null);
        assertEquals(List.of(4L, 1L, 3L, 2L), ranked.stream().map(Candidate::id).toList());
        assertTrue(PlannerRoute.score(ranked.get(3)) < PlannerRoute.POPULAR);
        assertEquals(2L, PlannerRoute.rank(List.of(gym, beach), "강서체육공원 꼭 가고 싶어").get(0).id());
    }

    @Test
    void startsDayWithBookmarkOrLandmarkUnlessPlaceWasRequested() {
        var input = input(null, gym, village, beach, market);
        var days = List.of(day(0, gym), day(1, village));
        assertEquals(List.of(4L, 1L), PlannerRoute.anchor(days, input).stream().map(day -> day.items().get(0).attractionId()).toList());
        var requested = input("강서체육공원 가고 싶어", gym, village, beach, market);
        assertEquals(2L, PlannerRoute.anchor(days, requested).get(0).items().get(0).attractionId());
    }

    @Test
    void addsMissingBookmarkToNearbyDayOnly() {
        var input = input(null, village, beach, market);
        var result = PlannerRoute.includeBookmarks(List.of(day(0, beach), day(1, village)), input, 6_000);
        assertEquals(List.of(1L), result.get(0).items().stream().map(Item::attractionId).toList());
        assertEquals(List.of(3L, 4L), result.get(1).items().stream().map(Item::attractionId).toList());
    }

    @Test
    void beginsNearArrivalStation() {
        var gangneung = candidate(5, "경포해수욕장", 1, 1, "37.805", "128.908");
        var nami = candidate(6, "남이섬", 1, 2, "37.791", "127.525");
        var station = new PlannerWeather.Point(new BigDecimal("37.7645"), new BigDecimal("128.8994"));
        var result = PlannerRoute.startNear(List.of(day(0, nami), day(1, gangneung)), input(null, nami, gangneung), station);
        assertEquals(List.of(5L, 6L), result.stream().map(day -> day.items().get(0).attractionId()).toList());
    }

    @Test
    void timelineMovesMealIntoMealTimeAndDropsUnreachableDay() {
        var point = new PlannerWeather.Point(beach.latitude(), beach.longitude());
        var items = List.of(item(1, "ATTRACTION"), item(8, "MEAL"), item(3, "ATTRACTION"));
        var points = Map.of(1L, point, 8L, point, 3L, point);
        var planned = PlannerRoute.timeline(new Day(date, items), window(point, 15, 30, 21, null), points, Map.of());
        var meal = planned.items().stream().filter(item -> "MEAL".equals(item.kind())).findFirst().orElseThrow();
        assertTrue(!meal.startTime().isBefore(LocalTime.of(17, 30)));
        assertEquals(1L, planned.items().get(0).attractionId());
        assertEquals(List.of(1, 2, 3), planned.items().stream().map(Item::visitOrder).toList());
        assertNull(PlannerRoute.timeline(new Day(date, items), window(point, 20, 30, 21, null), points, Map.of()));
    }

    @Test
    void fullDayHasLunchCafeAndDinnerAtSensibleTimes() {
        var point = new PlannerWeather.Point(beach.latitude(), beach.longitude());
        var items = List.of(item(1, "ATTRACTION"), item(8, "MEAL"), item(3, "ATTRACTION"), item(4, "ATTRACTION"), item(9, "CAFE"), item(10, "MEAL"));
        var points = Map.of(1L, point, 8L, point, 3L, point, 4L, point, 9L, point, 10L, point);
        var planned = PlannerRoute.timeline(new Day(date, items), window(null, 10, 0, 21, null), points, Map.of()).items();
        assertEquals(6, planned.size());
        assertEquals(LocalTime.of(10, 0), planned.get(0).startTime());
        assertTrue(!planned.get(1).startTime().isBefore(LocalTime.of(11, 0)) && !planned.get(1).startTime().isAfter(LocalTime.of(15, 0)));
        assertTrue(!planned.get(5).startTime().isBefore(LocalTime.of(17, 30)) && !planned.get(5).startTime().isAfter(LocalTime.of(19, 0)));
        for (int index = 1; index < planned.size(); index++) assertTrue(!planned.get(index).startTime().isBefore(planned.get(index - 1).endTime()));
    }

    @Test
    void lateArrivalUsesDinnerPlaceInsteadOfMissedLunchPlace() {
        var point = new PlannerWeather.Point(beach.latitude(), beach.longitude());
        var items = List.of(item(1, "ATTRACTION"), item(8, "MEAL"), item(3, "ATTRACTION"), item(10, "MEAL"));
        var points = Map.of(1L, point, 8L, point, 3L, point, 10L, point);
        var planned = PlannerRoute.timeline(new Day(date, items), window(point, 15, 30, 21, null), points, Map.of()).items();
        assertEquals(List.of(10L), planned.stream().filter(item -> "MEAL".equals(item.kind())).map(Item::attractionId).toList());
    }

    @Test
    void lastDayLeavesTimeToReachStation() {
        var stop = new PlannerWeather.Point(beach.latitude(), beach.longitude());
        var station = new PlannerWeather.Point(new BigDecimal("35.1151"), new BigDecimal("129.0414"));
        var points = Map.of(1L, stop, 3L, stop, 4L, stop);
        var items = List.of(item(1, "ATTRACTION"), item(3, "ATTRACTION"), item(4, "ATTRACTION"));
        var planned = PlannerRoute.timeline(new Day(date, items), window(null, 10, 0, 14, station), points, Map.of()).items();
        assertEquals(2, planned.size());
        // 해운대에서 부산역까지 1시간 가까이 걸리므로 13시 10분 전에는 관광을 마쳐야 한다.
        assertTrue(planned.get(1).endTime().isBefore(LocalTime.of(13, 10)));
    }

    private PlannerRoute.Window window(PlannerWeather.Point from, int hour, int minute, int endHour, PlannerWeather.Point to) {
        return new PlannerRoute.Window(date.atTime(hour, minute), from, date.atTime(endHour, 0), to);
    }

    private ModelInput input(String message, Candidate... candidates) {
        return new ModelInput(2, 1, null, null, List.of(), message, null, PlannerRoute.rank(List.of(candidates), message), null, List.of());
    }

    private Day day(int offset, Candidate stop) {
        return new Day(date.plusDays(offset), List.of(new Item(stop.id(), stop.name(), 1, 0L)));
    }

    private static Item item(long id, String kind) { return new Item(id, "장소" + id, 1, 0L, null, null, kind); }

    private static Candidate candidate(long id, String name, Integer hubRank, Integer landmark, String latitude, String longitude) {
        return new Candidate(id, name, 12, new BigDecimal(latitude), new BigDecimal(longitude), hubRank, landmark, 0, 0, "UNKNOWN");
    }
}
