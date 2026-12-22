package com.ssafy.myrealssafy.ai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Candidate;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Day;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Item;
import com.ssafy.myrealssafy.ai.service.PlannerEvents.Event;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.junit.jupiter.api.Test;

class PlannerEventsTest {
    private final LocalDate date = LocalDate.of(2030, 1, 12);
    private final Candidate beach = place(1, "해운대해수욕장", 1), park = place(2, "이름없는공원", null), hill = place(3, "언덕", null);
    private final List<Candidate> route = List.of(beach, park, hill);
    private final List<Day> days = List.of(day(0, 1, 2, 3), day(1, 1));

    @Test
    void addsOnlyEventsHeldOnVisitDateAndReplacesWeakestStop() {
        var today = event(10L, "바다축제", 0, 0, false);
        var over = event(11L, "끝난축제", -5, -1, false);
        var result = PlannerEvents.insert(days, route, List.of(over, today), 6_000, List.of(), null, Set.of());
        assertEquals(List.of(1L, 10L, 3L), ids(result.get(0)));
        assertEquals(List.of(1L), ids(result.get(1)));
    }

    @Test
    void nightEventGoesLastAndSkipsDepartureDay() {
        var light = event(10L, "해운대 빛축제", -10, 10, true);
        assertEquals(10L, ids(PlannerEvents.insert(days, route, List.of(light), 6_000, List.of(), null, Set.of()).get(0)).get(3));
        var blocked = Set.of(date, date.plusDays(1));
        assertEquals(days, PlannerEvents.insert(days, route, List.of(light), 6_000, List.of(), null, blocked));
        assertTrue(PlannerEvents.night("해운대 빛축제", null));
        assertTrue(PlannerEvents.night("겨울축제", "17:30~22:00"));
        assertFalse(PlannerEvents.night("빛 체험전", "매일 10:00~18:00"));
        assertEquals(null, PlannerEvents.opening("운영시간 미정"));
    }

    @Test
    void timelineWaitsForNightEventToOpen() {
        var point = new PlannerWeather.Point(beach.latitude(), beach.longitude());
        var window = new PlannerRoute.Window(date.atTime(10, 0), null, date.atTime(21, 0), null, PlannerRoute.Mode.TRANSIT, Map.of(10L, LocalTime.of(18, 0)));
        var items = List.of(new Item(1, "해변", 1, 0L, null, null, "ATTRACTION"), new Item(10, "빛축제", 2, 0L, null, null, "EVENT"));
        var planned = PlannerRoute.timeline(new Day(date, items), window, Map.of(1L, point, 10L, point), Map.of()).items();
        assertEquals(LocalTime.of(18, 0), planned.get(1).startTime());
    }

    @Test
    void lateCafeGivesWayToNightEvent() {
        var point = new PlannerWeather.Point(beach.latitude(), beach.longitude());
        var window = new PlannerRoute.Window(date.atTime(17, 30), null, date.atTime(21, 0), null, PlannerRoute.Mode.TRANSIT, Map.of(10L, LocalTime.of(18, 0)));
        var items = List.of(new Item(1, "해변", 1, 0L, null, null, "ATTRACTION"), new Item(8, "식당", 2, 0L, null, null, "MEAL"),
                new Item(9, "카페", 3, 0L, null, null, "CAFE"), new Item(10, "빛축제", 4, 0L, null, null, "EVENT"));
        var planned = PlannerRoute.timeline(new Day(date, items), window, Map.of(1L, point, 8L, point, 9L, point, 10L, point), Map.of()).items();
        assertEquals(List.of("ATTRACTION", "MEAL", "EVENT"), planned.stream().map(Item::kind).toList());
    }

    private Event event(Long id, String title, int from, int to, boolean night) {
        return new Event(id, title, date.plusDays(from), date.plusDays(to), null, null, null, 35.159, 129.160, night, null);
    }

    private Day day(int offset, long... ids) {
        return new Day(date.plusDays(offset), java.util.Arrays.stream(ids).mapToObj(id -> new Item(id, "", 1, 0L)).toList());
    }

    private static List<Long> ids(Day day) { return day.items().stream().map(Item::attractionId).toList(); }

    private static Candidate place(long id, String name, Integer landmark) {
        return new Candidate(id, name, 12, new BigDecimal("35.159"), new BigDecimal("129.160"), null, landmark, 0, 0, "UNKNOWN").withPopularity((int) id);
    }
}
