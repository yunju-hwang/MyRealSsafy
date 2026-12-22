package com.ssafy.myrealssafy.weather;

import static java.math.RoundingMode.HALF_UP;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.weather.OpenWeatherForecastClient.Forecast;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.json.JsonMapper;

@Service
public class WeatherForecastService {
    public static final int FORECAST_DAYS = 5;
    static final BigDecimal RAIN_THRESHOLD = BigDecimal.valueOf(70);
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final Logger log = LoggerFactory.getLogger(WeatherForecastService.class);
    private final StringRedisTemplate redis;
    private final JsonMapper json;
    private final OpenWeatherForecastClient provider;
    private final String prefix;
    private volatile Instant dayWeatherPausedUntil = Instant.EPOCH;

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

    DayForecast dailyForecast(BigDecimal latitude, BigDecimal longitude, LocalDate date) {
        LocalDate today = LocalDate.now(SEOUL);
        LocalDate requested = date == null ? today : date;
        if (requested.isBefore(today) || requested.isAfter(today.plusDays(5))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "오늘부터 5일 뒤까지 조회할 수 있습니다.");
        }
        var batch = forecasts(Location.of(latitude, longitude))
                .orElseThrow(() -> new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE",
                        "날씨 예보를 조회할 수 없습니다."));
        // 모델과 캐시에 저장된 시각은 UTC이며, 날짜 구분은 한국 시간으로 한다.
        var readings = batch.forecasts().stream()
                .filter(row -> row.forecastAt().atZone(SEOUL).toLocalDate().equals(requested))
                .map(row -> new Reading(row.forecastAt(), batch.fetchedAt(),
                        row.weatherCondition(), row.temperature(), row.precipitationProbability()))
                .toList();
        return new DayForecast(requested, readings);
    }

    public record DayForecast(LocalDate date, List<Reading> forecasts) {}

    public Optional<Reading> forecast(BigDecimal latitude, BigDecimal longitude, Instant visitAt) {
        var now = Instant.now();
        if (visitAt.isBefore(now) || visitAt.isAfter(now.plus(Duration.ofDays(5)))) return Optional.empty();
        return forecasts(Location.of(latitude, longitude)).flatMap(batch ->
                selectForecast(batch.forecasts(), visitAt).map(forecast -> new Reading(forecast.forecastAt(),
                        batch.fetchedAt(), forecast.weatherCondition(), forecast.temperature(),
                        forecast.precipitationProbability())));
    }

    /** 관광 시간대(09~21시)의 하루 날씨를 요약한다. 예보 범위 밖이거나 조회에 실패하면 비어 있다. */
    public Optional<DayWeather> dayWeather(BigDecimal latitude, BigDecimal longitude, LocalDate date) {
        LocalDate today = LocalDate.now(SEOUL);
        if (date.isBefore(today) || date.isAfter(today.plusDays(FORECAST_DAYS))) return Optional.empty();
        if (!configured() || Instant.now().isBefore(dayWeatherPausedUntil)) return Optional.empty();
        var batch = forecasts(Location.of(latitude, longitude));
        // 예보 서버 장애가 날짜 수만큼 일정 생성을 늦추지 않도록 잠시 조회를 멈춘다.
        if (batch.isEmpty()) dayWeatherPausedUntil = Instant.now().plusSeconds(60);
        return batch.flatMap(found -> summarize(found.forecasts(), date));
    }

    static Optional<DayWeather> summarize(List<Forecast> forecasts, LocalDate date) {
        var daytime = forecasts.stream().filter(row -> {
            var at = row.forecastAt().atZone(SEOUL);
            return at.toLocalDate().equals(date) && at.getHour() >= 9 && at.getHour() < 21;
        }).toList();
        if (daytime.isEmpty()) return Optional.empty();
        var wettest = daytime.stream().max(java.util.Comparator.comparing(Forecast::precipitationProbability)).orElseThrow();
        var temperatures = daytime.stream().map(Forecast::temperature).sorted().toList();
        return Optional.of(new DayWeather(wettest.weatherCondition(), temperatures.get(0), temperatures.get(temperatures.size() - 1),
                wettest.precipitationProbability(), wettest.precipitationProbability().compareTo(RAIN_THRESHOLD) >= 0));
    }

    /** weatherCondition은 강수확률이 가장 높은 시간대의 날씨다. */
    public record DayWeather(String weatherCondition, BigDecimal minTemperature, BigDecimal maxTemperature,
                             BigDecimal precipitationProbability, boolean rainy) {}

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
