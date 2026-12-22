package com.ssafy.myrealssafy.weather;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ssafy.myrealssafy.weather.OpenWeatherForecastClient.Forecast;
import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.junit.jupiter.api.Test;

class DayWeatherTest {
    @Test
    void summarizesKoreanDaytimeAndIgnoresNightRain() {
        var date = LocalDate.of(2030, 1, 12);
        var night = forecast("2030-01-11T18:00:00Z", "Rain", -3, 100); // 한국 시간 03시
        var morning = forecast("2030-01-12T00:00:00Z", "Clouds", 2, 20);
        var afternoon = forecast("2030-01-12T06:00:00Z", "Rain", 6, 70);
        var dry = WeatherForecastService.summarize(List.of(night, morning), date).orElseThrow();
        var wet = WeatherForecastService.summarize(List.of(night, morning, afternoon), date).orElseThrow();
        assertEquals(false, dry.rainy());
        assertTrue(wet.rainy());
        assertEquals("Rain", wet.weatherCondition());
        assertEquals(BigDecimal.valueOf(2), wet.minTemperature());
        assertEquals(BigDecimal.valueOf(6), wet.maxTemperature());
        assertTrue(WeatherForecastService.summarize(List.of(night), date).isEmpty());
    }

    private static Forecast forecast(String at, String condition, int temperature, int probability) {
        return new Forecast(Instant.parse(at), condition, BigDecimal.valueOf(temperature), BigDecimal.valueOf(probability), BigDecimal.ONE);
    }
}
