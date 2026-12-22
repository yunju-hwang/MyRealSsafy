package com.ssafy.myrealssafy.ai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Candidate;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Day;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Item;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.ModelInput;
import com.ssafy.myrealssafy.weather.WeatherForecastService;
import com.ssafy.myrealssafy.weather.WeatherForecastService.DayWeather;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PlannerWeatherTest {
    private final LocalDate rainyDay = LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(1);
    private final WeatherForecastService forecasts = mock(WeatherForecastService.class);
    private final PlannerWeather weather = new PlannerWeather(forecasts);
    private final Candidate beach = candidate(1, "해운대해수욕장", "OUTDOOR", "35.159");
    private final Candidate museum = candidate(2, "가까운박물관", "INDOOR", "35.165");
    private final Candidate farMuseum = candidate(3, "먼박물관", "INDOOR", "35.900");
    private final Candidate park = candidate(4, "수변공원", "OUTDOOR", "35.160");
    private final List<Candidate> candidates = List.of(beach, museum, farMuseum, park);

    @BeforeEach
    void forecast() {
        when(forecasts.dayWeather(any(), any(), any())).thenReturn(Optional.empty());
        when(forecasts.dayWeather(any(), any(), eq(rainyDay))).thenReturn(Optional.of(day("Rain", 80, true)));
        when(forecasts.dayWeather(any(), any(), eq(rainyDay.plusDays(1)))).thenReturn(Optional.of(day("Clear", 0, false)));
    }

    @Test
    void replacesOutdoorStopOnlyOnRainyDayWithNearbyIndoorPlace() {
        var days = List.of(new Day(rainyDay, List.of(item(beach))), new Day(rainyDay.plusDays(1), List.of(item(park))));
        var result = weather.preferIndoor(days, input(null), 6_000, Set.of());
        assertEquals(2, result.get(0).items().get(0).attractionId());
        assertEquals(4, result.get(1).items().get(0).attractionId());
    }

    @Test
    void keepsRequestedAndPreviouslyAcceptedPlacesAndExplainsRain() {
        var days = List.of(new Day(rainyDay, List.of(item(beach))));
        assertEquals(1, weather.preferIndoor(days, input("해운대 해수욕장은 꼭 가고 싶어"), 6_000, Set.of())
                .get(0).items().get(0).attractionId());
        assertEquals(1, weather.preferIndoor(days, input(null), 6_000, Set.of(1L)).get(0).items().get(0).attractionId());
        var info = weather.describe(days, candidates, null).get(0).weather();
        assertTrue(info.rainy());
        assertTrue(info.message().contains("해운대해수욕장"));
    }

    @Test
    void neverUsesSameIndoorPlaceTwice() {
        var days = List.of(new Day(rainyDay, List.of(item(beach), new Item(4, "수변공원", 2, 0L))));
        var items = weather.preferIndoor(days, input(null), 6_000, Set.of()).get(0).items();
        assertEquals(List.of(2L, 4L), items.stream().map(Item::attractionId).toList());
        assertEquals(List.of(1, 2), items.stream().map(Item::visitOrder).toList());
    }

    @Test
    void missingForecastKeepsPlanAndTellsWhy() {
        var days = List.of(new Day(rainyDay.plusDays(2), List.of(item(beach))), new Day(rainyDay.plusDays(9), List.of(item(park))));
        assertEquals(days, weather.preferIndoor(days, input(null), 6_000, Set.of()));
        var described = weather.describe(days, candidates, null);
        assertEquals(PlannerWeather.Status.UNAVAILABLE, described.get(0).weather().status());
        assertEquals(PlannerWeather.Status.NOT_YET_AVAILABLE, described.get(1).weather().status());
        assertEquals(List.of(1, 2), weather.expected(candidates, rainyDay, 5).stream().map(PlannerWeather.Expected::day).toList());
    }

    private ModelInput input(String message) {
        return new ModelInput(1, 1, null, null, List.of(), message, null, candidates, null, List.of());
    }

    private static Item item(Candidate candidate) { return new Item(candidate.id(), candidate.name(), 1, 0L); }

    private static DayWeather day(String condition, int probability, boolean rainy) {
        return new DayWeather(condition, BigDecimal.ONE, BigDecimal.TEN, BigDecimal.valueOf(probability), rainy);
    }

    private static Candidate candidate(long id, String name, String environment, String latitude) {
        return new Candidate(id, name, 12, new BigDecimal(latitude), new BigDecimal("129.160"), null, null, 0, 0, environment);
    }
}
