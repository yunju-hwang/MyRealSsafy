package com.ssafy.myrealssafy.weather;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Optional;
import static org.mockito.Mockito.*;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.time.temporal.ChronoUnit;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class WeatherForecastTests {
    @Test
    void filtersForecastsByKoreanDate() {
        var service = spy(new WeatherForecastService(null, new JsonMapper(), "", "test"));
        var date = LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(1);
        var start = date.atStartOfDay(ZoneId.of("Asia/Seoul")).toInstant();
        var previous = new OpenWeatherForecastClient.Forecast(start.minusSeconds(1), "Rain", null, null, null);
        var requested = new OpenWeatherForecastClient.Forecast(start, "Clear", null, null, null);
        doReturn(Optional.of(new WeatherForecastService.ForecastBatch(start, List.of(previous, requested))))
                .when(service).forecasts(any());

        var result = service.dailyForecast(BigDecimal.ZERO, BigDecimal.ZERO, date);

        assertEquals(date, result.date());
        assertEquals(List.of(start), result.forecasts().stream().map(WeatherForecastService.Reading::forecastAt).toList());
        assertThrows(ApiException.class, () -> service.dailyForecast(BigDecimal.ZERO, BigDecimal.ZERO, date.plusDays(5)));
        verify(service, times(1)).forecasts(any());
    }

    @Test
    void normalizesProbabilityAndLeavesMissingForecastSlotsEmpty() {
        var response = new JsonMapper().readTree("""
                {"list":[{"dt":1797735600,"pop":0.70,"weather":[{"main":"Rain"}]},
                         {"dt":1797746400,"weather":[{"main":"Clear"}]}]}
                """);
        var forecasts = OpenWeatherForecastClient.parse(response);
        assertEquals(1, forecasts.size());
        var forecast = forecasts.get(0);
        assertEquals(0, BigDecimal.valueOf(70).compareTo(forecast.precipitationProbability()));
        assertEquals("Rain", forecast.weatherCondition());
        Instant start = forecast.forecastAt();
        assertEquals(forecast, WeatherForecastService.selectForecast(forecasts, start.plus(2, ChronoUnit.HOURS))
                .orElseThrow());
        assertTrue(WeatherForecastService.selectForecast(forecasts, start.minusSeconds(1)).isEmpty());
        assertTrue(WeatherForecastService.selectForecast(forecasts, start.plus(3, ChronoUnit.HOURS)).isEmpty());
    }

    @Test
    void onlyAcceptsReplacementFromDatabaseCandidates() {
        var approved = new WeatherSuggestionMapper.Candidate(42, "실내 명소", 14, 1200);
        assertEquals(approved, WeatherSuggestionService.selectCandidate(List.of(approved), "42"));
        assertThrows(IllegalArgumentException.class,
                () -> WeatherSuggestionService.selectCandidate(List.of(approved), "999"));
    }
}
