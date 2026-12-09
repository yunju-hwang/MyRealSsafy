package com.ssafy.myrealssafy.weather;

import static java.math.RoundingMode.HALF_UP;

import com.ssafy.myrealssafy.weather.OpenWeatherForecastClient.Forecast;
import com.ssafy.myrealssafy.weather.WeatherMonitoringMapper.Target;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.HashMap;
import java.util.List;
import java.util.Optional;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.scheduling.annotation.EnableScheduling;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import tools.jackson.databind.json.JsonMapper;

@Component
@EnableScheduling
@ConditionalOnProperty(name = "app.weather.monitoring-enabled", havingValue = "true")
class WeatherMonitoringScheduler {
    private static final Logger log = LoggerFactory.getLogger(WeatherMonitoringScheduler.class);
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private static final BigDecimal RAIN_THRESHOLD = BigDecimal.valueOf(70);

    private final WeatherMonitoringMapper mapper;
    private final StringRedisTemplate redis;
    private final JsonMapper json;
    private final OpenWeatherForecastClient provider;
    private final String prefix;
    private final WeatherSuggestionService suggestions;

    WeatherMonitoringScheduler(WeatherMonitoringMapper mapper, StringRedisTemplate redis, JsonMapper json,
            WeatherSuggestionService suggestions,
            @Value("${app.weather.api-key}") String key, @Value("${app.weather.redis-key-prefix}") String prefix) {
        if (key.isBlank()) throw new IllegalArgumentException("날씨 모니터링에는 WEATHER_API_KEY 설정이 필요합니다.");
        this.mapper = mapper;
        this.redis = redis;
        this.json = json;
        this.provider = new OpenWeatherForecastClient(key.strip());
        this.prefix = prefix;
        this.suggestions = suggestions;
    }

    @Scheduled(cron = "0 0 * * * *", zone = "Asia/Seoul")
    void monitor() {
        var now = Instant.now();
        var today = now.atZone(SEOUL).toLocalDate();
        var batch = new HashMap<Location, Optional<ForecastBatch>>();
        for (var target : mapper.findTargets(today, today.plusDays(3), today.plusDays(5))) {
            var time = target.startTime() == null ? LocalTime.NOON : target.startTime();
            var visitAt = target.travelDate().atTime(time).atZone(SEOUL).toInstant();
            if (visitAt.isBefore(now)) continue;
            var location = new Location(target.latitude().setScale(2, HALF_UP), target.longitude().setScale(2, HALF_UP));
            try {
                batch.computeIfAbsent(location, this::forecasts)
                        .ifPresent(forecasts -> record(target, visitAt, forecasts));
            } catch (RuntimeException ex) {
                log.warn("일정 예보 처리 실패: planId={}, itemId={}, 유형={}",
                        target.planId(), target.itemId(), ex.getClass().getSimpleName());
            }
        }
    }

    private Optional<ForecastBatch> forecasts(Location location) {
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

    private void record(Target target, Instant visitAt, ForecastBatch batch) {
        var forecast = selectForecast(batch.forecasts(), visitAt);
        if (forecast.isEmpty()) return;
        String key = prefix + ":weather:previous:" + target.planId() + ":" + target.itemId();
        String value = redis.opsForValue().get(key);
        var previous = value == null ? null : json.readValue(value, Snapshot.class);
        boolean sameVisit = previous != null && previous.attractionId() == target.attractionId()
                && previous.visitAt().equals(visitAt);
        if (sameVisit && !previous.fetchedAt().isBefore(batch.fetchedAt())) return;

        BigDecimal pop = forecast.get().precipitationProbability();
        boolean risky = "OUTDOOR".equals(target.indoorType()) && pop.compareTo(RAIN_THRESHOLD) >= 0;
        String episode = null;
        if (risky) {
            episode = sameVisit && previous.riskEpisode() != null ? previous.riskEpisode() : batch.fetchedAt().toString();
        }
        boolean uncertainEpisode = risky && (!sameVisit || previous.uncertainEpisode()
                || (previous.riskEpisode() == null
                    && previous.forecast().precipitationProbability().compareTo(RAIN_THRESHOLD) >= 0));
        var current = new Snapshot(target.attractionId(), visitAt, batch.fetchedAt(), forecast.get(), episode,
                uncertainEpisode);
        if (risky) {
            BigDecimal previousProbability = sameVisit ? previous.forecast().precipitationProbability() : null;
            suggestions.propose(target, current, previousProbability, uncertainEpisode);
        }
        redis.opsForValue().set(key, json.writeValueAsString(current), Duration.ofHours(48));
    }

    static Optional<Forecast> selectForecast(List<Forecast> forecasts, Instant visitAt) {
        // 방문 시각이 들어 있는 3시간 예보 구간을 선택하고 누락된 구간은 건너뛴다.
        return forecasts.stream().filter(f -> !visitAt.isBefore(f.forecastAt())
                && visitAt.isBefore(f.forecastAt().plus(Duration.ofHours(3)))).findFirst();
    }

    record ForecastBatch(Instant fetchedAt, List<Forecast> forecasts) {}
    record Snapshot(long attractionId, Instant visitAt, Instant fetchedAt, Forecast forecast, String riskEpisode,
                    boolean uncertainEpisode) {}
    private record Location(BigDecimal latitude, BigDecimal longitude) {}
}
