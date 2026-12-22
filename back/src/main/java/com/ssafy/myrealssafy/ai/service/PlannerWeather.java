package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Candidate;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Day;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Item;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.ModelInput;
import com.ssafy.myrealssafy.weather.WeatherForecastService;
import com.ssafy.myrealssafy.weather.WeatherForecastService.DayWeather;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** 일정 제안에 날짜별 예보를 반영한다. 예보가 없어도 일정은 그대로 만들어진다. */
@Component
public class PlannerWeather {
    private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
    private final WeatherForecastService forecasts;

    PlannerWeather(WeatherForecastService forecasts) { this.forecasts = forecasts; }

    /** 아직 방문지가 정해지지 않았으므로 후보들의 중심 좌표로 여행 기간의 예보를 구한다. */
    List<Expected> expected(List<Candidate> candidates, LocalDate start, int days) {
        var center = center(candidates);
        if (center == null) return List.of();
        var result = new ArrayList<Expected>();
        for (int day = 0; day < days; day++) {
            int number = day + 1;
            find(center, start.plusDays(day)).ifPresent(weather -> result.add(new Expected(number, weather.weatherCondition(),
                    weather.precipitationProbability(), weather.rainy())));
        }
        return result;
    }

    boolean rainy(Point point, LocalDate date) { return find(point, date).map(DayWeather::rainy).orElse(false); }

    /** 모델이 비 오는 날 야외 장소를 골랐다면 가까운 실내 후보로 바꾼다. 요청에서 이름을 언급한 장소는 유지한다. */
    List<Day> preferIndoor(List<Day> days, ModelInput input, double maxDistance, Set<Long> kept) {
        var byId = byId(input.candidates());
        String requested = Objects.toString(input.message(), "").replaceAll("\\s+", "");
        var used = days.stream().flatMap(day -> day.items().stream()).map(Item::attractionId).collect(Collectors.toSet());
        var result = new ArrayList<Day>();
        for (var day : days) {
            if (!rainy(point(day, byId, center(input.candidates())), day.travelDate())) {
                result.add(day);
                continue;
            }
            var items = new ArrayList<Item>();
            for (var item : day.items()) {
                var current = byId.get(item.attractionId());
                if (!outdoor(current) || kept.contains(current.id()) || requested.contains(current.name().replaceAll("\\s+", ""))) {
                    items.add(item);
                    continue;
                }
                var indoor = input.candidates().stream()
                        .filter(candidate -> "INDOOR".equals(candidate.environment()) && !used.contains(candidate.id()))
                        .filter(candidate -> AiPlanSuggestionService.distance(current, candidate) <= maxDistance)
                        .min(Comparator.comparingInt(Candidate::preferenceScore).reversed()
                                .thenComparingDouble(candidate -> AiPlanSuggestionService.distance(current, candidate)));
                if (indoor.isEmpty()) {
                    items.add(item);
                    continue;
                }
                var chosen = indoor.get();
                used.remove(current.id());
                used.add(chosen.id());
                items.add(new Item(chosen.id(), chosen.name(), item.visitOrder(), chosen.estimatedCost()));
            }
            result.add(new Day(day.travelDate(), items));
        }
        return result;
    }

    /** 확정된 방문지 근처의 예보와 안내 문구를 날짜마다 붙인다. */
    List<Day> describe(List<Day> days, List<Candidate> candidates, Point arrival) {
        var byId = byId(candidates);
        var center = center(candidates);
        var result = new ArrayList<Day>();
        for (var day : days) {
            var point = result.isEmpty() && arrival != null ? arrival : point(day, byId, center);
            result.add(new Day(day.travelDate(), day.items(), info(day, point, byId)));
        }
        return List.copyOf(result);
    }

    private DayInfo info(Day day, Point point, java.util.Map<Long, Candidate> byId) {
        var found = find(point, day.travelDate());
        if (found.isEmpty()) {
            boolean early = day.travelDate().isAfter(LocalDate.now(SEOUL).plusDays(WeatherForecastService.FORECAST_DAYS));
            return new DayInfo(early ? Status.NOT_YET_AVAILABLE : Status.UNAVAILABLE, null, null, null, null, false,
                    early ? "아직 예보가 나오지 않은 날짜예요." : "날씨 예보를 확인하지 못했어요.");
        }
        var weather = found.get();
        String message = null;
        if (weather.rainy()) {
            var outdoor = day.items().stream().filter(item -> outdoor(byId.get(item.attractionId()))).map(Item::name).toList();
            boolean indoor = day.items().stream().map(item -> byId.get(item.attractionId()))
                    .anyMatch(candidate -> candidate != null && "INDOOR".equals(candidate.environment()));
            String chance = "강수확률이 " + weather.precipitationProbability().stripTrailingZeros().toPlainString() + "%예요. ";
            message = chance + (!outdoor.isEmpty() ? "야외 장소(" + String.join(", ", outdoor) + ")는 우산을 준비해 주세요."
                    : indoor ? "실내 장소를 우선해 구성했어요." : "우산을 준비해 주세요.");
        }
        return new DayInfo(Status.FORECASTED, weather.weatherCondition(), weather.minTemperature(), weather.maxTemperature(),
                weather.precipitationProbability(), weather.rainy(), message);
    }

    private Optional<DayWeather> find(Point point, LocalDate date) {
        return point == null ? Optional.empty() : forecasts.dayWeather(point.latitude(), point.longitude(), date);
    }

    private static java.util.Map<Long, Candidate> byId(List<Candidate> candidates) {
        return candidates.stream().collect(Collectors.toMap(Candidate::id, Function.identity()));
    }

    private static boolean outdoor(Candidate candidate) { return candidate != null && "OUTDOOR".equals(candidate.environment()); }

    private static Point point(Day day, java.util.Map<Long, Candidate> byId, Point fallback) {
        return day.items().stream().map(item -> byId.get(item.attractionId()))
                .filter(item -> item != null && item.latitude() != null && item.longitude() != null).findFirst()
                .map(item -> new Point(item.latitude(), item.longitude())).orElse(fallback);
    }

    private static Point center(List<Candidate> candidates) {
        var latitudes = candidates.stream().map(Candidate::latitude).filter(Objects::nonNull).sorted().toList();
        var longitudes = candidates.stream().map(Candidate::longitude).filter(Objects::nonNull).sorted().toList();
        return latitudes.isEmpty() || longitudes.isEmpty() ? null
                : new Point(latitudes.get(latitudes.size() / 2), longitudes.get(longitudes.size() / 2));
    }

    record Point(BigDecimal latitude, BigDecimal longitude) {}
    /** 모델에 전달하는 날짜별 예보. day는 1부터 시작한다. */
    record Expected(int day, String condition, BigDecimal precipitationProbability, boolean rainy) {}

    public enum Status { FORECASTED, NOT_YET_AVAILABLE, UNAVAILABLE }

    public record DayInfo(Status status, String weatherCondition, BigDecimal minTemperature, BigDecimal maxTemperature,
                          BigDecimal precipitationProbability, boolean rainy, String message) {}
}
