package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService;
import com.ssafy.myrealssafy.weather.WeatherForecastService;
import com.ssafy.myrealssafy.weather.WeatherForecastService.Reading;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import org.springframework.stereotype.Component;

@Component
class ChatbotWeatherTool {
    static final String NAME = "getAttractionForecast";
    static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private final AttractionCatalogService catalog;
    private final WeatherForecastService forecast;

    ChatbotWeatherTool(AttractionCatalogService catalog, WeatherForecastService forecast) {
        this.catalog = catalog;
        this.forecast = forecast;
    }

    Result lookup(Query query) {
        if (query == null || query.attractionName() == null || query.attractionName().isBlank()
                || query.attractionName().length() > 80 || query.visitDate() == null) {
            return new Result("ATTRACTION_AND_DATE_REQUIRED", null);
        }

        String name = query.attractionName().strip();
        var page = catalog.search(null, null, name, null, 0, 5, "name,asc", null);
        // 페이지 전체에서 유일한 결과만 사용해 같은 이름의 다른 관광지 예보를 반환하지 않는다.
        if (page.totalElements() != 1 || page.content().size() != 1) {
            return new Result(page.totalElements() == 0 ? "ATTRACTION_NOT_FOUND" : "ATTRACTION_AMBIGUOUS", null);
        }
        var attraction = page.content().get(0);
        var visitAt = query.visitDate().atTime(query.visitTime() == null ? LocalTime.NOON : query.visitTime()).atZone(SEOUL);
        return forecast.forecast(attraction.latitude(), attraction.longitude(), visitAt.toInstant())
                .map(reading -> new Result("OK", new Evidence(attraction.attractionId(), attraction.name(),
                        visitAt.toOffsetDateTime().toString(), reading)))
                .orElseGet(() -> new Result("FORECAST_UNAVAILABLE", null));
    }

    public record Query(String attractionName, LocalDate visitDate, LocalTime visitTime) {}
    public record Result(String status, Evidence evidence) {}
    public record Evidence(long attractionId, String name, String visitAt, Reading forecast) {}
}
