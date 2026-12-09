package com.ssafy.myrealssafy.weather;

import com.ssafy.myrealssafy.weather.OpenWeatherForecastClient.Forecast;
import com.ssafy.myrealssafy.weather.WeatherMonitoringMapper.Target;
import com.ssafy.myrealssafy.weather.WeatherForecastService.ForecastBatch;
import com.ssafy.myrealssafy.weather.WeatherForecastService.Location;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.HashMap;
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
    private final WeatherForecastService forecastService;
    private final String prefix;
    private final WeatherSuggestionService suggestions;

    WeatherMonitoringScheduler(WeatherMonitoringMapper mapper, StringRedisTemplate redis, JsonMapper json,
            WeatherSuggestionService suggestions, WeatherForecastService forecastService,
            @Value("${app.weather.redis-key-prefix}") String prefix) {
        if (!forecastService.configured()) throw new IllegalArgumentException("날씨 모니터링에는 WEATHER_API_KEY 설정이 필요합니다.");
        this.mapper = mapper;
        this.redis = redis;
        this.json = json;
        this.forecastService = forecastService;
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
            var location = Location.of(target.latitude(), target.longitude());
            try {
                batch.computeIfAbsent(location, forecastService::forecasts)
                        .ifPresent(forecasts -> record(target, visitAt, forecasts));
            } catch (RuntimeException ex) {
                log.warn("일정 예보 처리 실패: planId={}, itemId={}, 유형={}",
                        target.planId(), target.itemId(), ex.getClass().getSimpleName());
            }
        }
    }

    private void record(Target target, Instant visitAt, ForecastBatch batch) {
        var forecast = WeatherForecastService.selectForecast(batch.forecasts(), visitAt);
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

    record Snapshot(long attractionId, Instant visitAt, Instant fetchedAt, Forecast forecast, String riskEpisode,
                    boolean uncertainEpisode) {}
}
