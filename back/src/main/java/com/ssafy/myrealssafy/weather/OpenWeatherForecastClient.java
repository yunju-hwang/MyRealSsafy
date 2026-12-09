package com.ssafy.myrealssafy.weather;

import java.math.BigDecimal;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.web.client.RestClient;
import tools.jackson.databind.JsonNode;

final class OpenWeatherForecastClient {
    private final RestClient client;
    private final String apiKey;

    OpenWeatherForecastClient(String apiKey) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder()
                .connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.client = RestClient.builder().baseUrl("https://api.openweathermap.org")
                .requestFactory(factory).build();
        this.apiKey = apiKey;
    }

    List<Forecast> fetch(BigDecimal latitude, BigDecimal longitude) {
        var response = client.get().uri(builder -> builder.path("/data/2.5/forecast")
                .queryParam("lat", "{latitude}").queryParam("lon", "{longitude}")
                .queryParam("units", "metric").queryParam("appid", "{key}")
                .build(latitude, longitude, apiKey)).retrieve().body(JsonNode.class);
        return parse(response);
    }

    static List<Forecast> parse(JsonNode response) {
        if (response == null || !response.path("list").isArray()) {
            throw new IllegalArgumentException("날씨 예보 응답 형식이 올바르지 않습니다.");
        }
        var forecasts = new ArrayList<Forecast>();
        for (var slot : response.path("list")) {
            var timestamp = slot.path("dt");
            var probability = slot.path("pop");
            if (!timestamp.isIntegralNumber() || timestamp.asLong() <= 0 || !probability.isNumber()) continue;
            BigDecimal pop = probability.decimalValue();
            if (pop.signum() < 0 || pop.compareTo(BigDecimal.ONE) > 0) continue;
            forecasts.add(new Forecast(Instant.ofEpochSecond(timestamp.asLong()),
                    slot.path("weather").path(0).path("main").asString(null),
                    numeric(slot.path("main").path("temp")),
                    pop.movePointRight(2), numeric(slot.path("wind").path("speed"))));
        }
        return forecasts.stream().sorted(Comparator.comparing(Forecast::forecastAt)).toList();
    }

    private static BigDecimal numeric(JsonNode node) {
        return node.isNumber() ? node.decimalValue() : null;
    }

    record Forecast(Instant forecastAt, String weatherCondition, BigDecimal temperature,
                    BigDecimal precipitationProbability, BigDecimal windSpeed) {}
}
