package com.ssafy.myrealssafy.weather;

import static java.math.RoundingMode.HALF_UP;

import com.ssafy.myrealssafy.weather.OpenWeatherForecastClient.Forecast;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

@Service
public class WeatherForecastService {
    private static final Logger log = LoggerFactory.getLogger(WeatherForecastService.class);
    private final StringRedisTemplate redis;
    private final JsonMapper json;
    private final OpenWeatherForecastClient provider;
    private final String prefix;

    public WeatherForecastService(StringRedisTemplate redis, JsonMapper json,
            @Value("${app.weather.api-key}") String key, @Value("${app.weather.redis-key-prefix}") String prefix) {
        this.redis = redis;
        this.json = json;
        this.provider = key.isBlank() ? null : new OpenWeatherForecastClient(key.strip());
        this.prefix = prefix;
    }

    boolean configured() {
        return provider != null;
    }

    Optional<ForecastBatch> forecasts(Location location) {
        if (!configured()) return Optional.empty();
        String key = prefix + ":weather:forecast:" + location.latitude() + ":" + location.longitude();
        try {
            String cached = redis.opsForValue().get(key);
            if (cached != null) return Optional.of(json.readValue(cached, ForecastBatch.class));
            var forecasts = provider.fetch(location.latitude(), location.longitude());
            if (forecasts.isEmpty()) return Optional.empty();
            var result = new ForecastBatch(Instant.now(), forecasts);
            redis.opsForValue().set(key, json.writeValueAsString(result), Duration.ofMinutes(30));
            return Optional.of(result);
        } catch (RuntimeException ex) {
            // 외부 요청 URL의 앱 키가 로그에 남지 않도록 예외 메시지는 기록하지 않는다.
            log.warn("날씨 예보 조회 실패: 좌표={}, 유형={}", location, ex.getClass().getSimpleName());
            return Optional.empty();
        }
    }

    public Optional<Reading> forecast(BigDecimal latitude, BigDecimal longitude, Instant visitAt) {
        var now = Instant.now();
        if (visitAt.isBefore(now) || visitAt.isAfter(now.plus(Duration.ofDays(5)))) return Optional.empty();
        return forecasts(Location.of(latitude, longitude)).flatMap(batch ->
                selectForecast(batch.forecasts(), visitAt).map(forecast -> new Reading(forecast.forecastAt(),
                        batch.fetchedAt(), forecast.weatherCondition(), forecast.temperature(),
                        forecast.precipitationProbability())));
    }

    static Optional<Forecast> selectForecast(List<Forecast> forecasts, Instant visitAt) {
        // 방문 시각에 해당하는 3시간 예보 구간이 없으면 예보를 제공하지 않는다.
        return forecasts.stream().filter(f -> !visitAt.isBefore(f.forecastAt())
                && visitAt.isBefore(f.forecastAt().plus(Duration.ofHours(3)))).findFirst();
    }

    public record Reading(Instant forecastAt, Instant fetchedAt, String weatherCondition,
                          BigDecimal temperature, BigDecimal precipitationProbability) {}

    record ForecastBatch(Instant fetchedAt, List<Forecast> forecasts) {}

    record Location(BigDecimal latitude, BigDecimal longitude) {
        static Location of(BigDecimal latitude, BigDecimal longitude) {
            return new Location(latitude.setScale(2, HALF_UP), longitude.setScale(2, HALF_UP));
        }
    }
}
