package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Candidate;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Day;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Item;
import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper;
import com.ssafy.myrealssafy.attraction.tour.FestivalService;
import com.ssafy.myrealssafy.attraction.tour.TourAttractionSchedule;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** 여행 날짜에 실제로 열리는 행사를 찾아 동선에서 가까운 날에 넣는다. 조회에 실패해도 일정은 만들어진다. */
@Component
public class PlannerEvents {
    private static final int LIMIT = 10;
    private static final Pattern NIGHT = Pattern.compile("빛|야간|야행|불꽃|드론|레이저|트리|별밤|나이트|미디어아트|루미나리에|크리스마스 마켓");
    // 예매가 필요한 공연이나 관광 목적이 아닌 행사는 목록으로만 소개한다.
    private static final Pattern NOT_VISITABLE = Pattern.compile("연극|뮤지컬|오페라|콘서트|음악회|연주회|발레|세일|박람회|총회|컨퍼런스|공모|기념식|채용|[〈《]");
    private static final Pattern CLOCK = Pattern.compile("(?<![0-9])([01]?[0-9]|2[0-3]):([0-5][0-9])");
    private static final Pattern THEME = Pattern.compile("축제|행사|공연|FESTIVAL", Pattern.CASE_INSENSITIVE);
    private final FestivalService festivals;
    private final TourAttractionSchedule schedules;
    private final AttractionCatalogMapper catalog;

    PlannerEvents(FestivalService festivals, TourAttractionSchedule schedules, AttractionCatalogMapper catalog) {
        this.festivals = festivals;
        this.schedules = schedules;
        this.catalog = catalog;
    }

    /** 기간이 짧아 그때만 볼 수 있는 행사부터 최대 10개를 고른다. */
    List<Event> find(long regionId, LocalDate from, LocalDate to) {
        try {
            var found = festivals.during(regionId, from, to).stream()
                    .sorted(Comparator.comparingLong(item -> ChronoUnit.DAYS.between(item.startDate(), item.endDate()))).limit(LIMIT).toList();
            if (found.isEmpty()) return List.of();
            var ids = catalog.findIdsByContentIds(found.stream().map(FestivalService.Festival::contentId).toList()).stream()
                    .collect(Collectors.toMap(AttractionCatalogMapper.ContentLink::contentId, AttractionCatalogMapper.ContentLink::attractionId));
            var hours = found.stream().map(item -> CompletableFuture.supplyAsync(() -> schedules.find(item.contentId(), 15).operatingHours())
                    .completeOnTimeout(null, 3, TimeUnit.SECONDS).exceptionally(ex -> null)).toList();
            var result = new ArrayList<Event>();
            for (int index = 0; index < found.size(); index++) {
                var item = found.get(index);
                String open = hours.get(index).join();
                result.add(new Event(ids.get(item.contentId()), item.title(), item.startDate(), item.endDate(), open, item.address(), item.imageUrl(),
                        item.latitude(), item.longitude(), night(item.title(), open), null));
            }
            return result;
        } catch (ApiException ex) {
            return List.of();
        }
    }

    static boolean night(String title, String hours) {
        var opens = opening(hours);
        return opens != null ? !opens.isBefore(LocalTime.of(16, 0)) : NIGHT.matcher(title).find();
    }

    /** 운영 시간 문구에 처음 나오는 시각. */
    static LocalTime opening(String hours) {
        if (hours == null) return null;
        var clock = CLOCK.matcher(hours);
        return clock.find() ? LocalTime.of(Integer.parseInt(clock.group(1)), Integer.parseInt(clock.group(2))) : null;
    }

    static List<Candidate> candidates(List<Event> events) {
        return events.stream().filter(item -> item.attractionId() != null && item.latitude() != null && item.longitude() != null)
                .map(item -> new Candidate(item.attractionId(), item.title(), 15, BigDecimal.valueOf(item.latitude()), BigDecimal.valueOf(item.longitude()),
                        null, null, 0, 0, "UNKNOWN").withPopularity(60)).toList();
    }

    /** 야간 행사는 저녁에 들르도록 하루의 마지막에 둔다. noNight에는 저녁까지 머물 수 없는 날짜가 들어간다. */
    static List<Day> insert(List<Day> days, List<Candidate> route, List<Event> events, double maxDistance, List<String> themes, String message,
                            Set<LocalDate> noNight) {
        var byId = route.stream().collect(Collectors.toMap(Candidate::id, Function.identity()));
        var places = candidates(events).stream().collect(Collectors.toMap(Candidate::id, Function.identity()));
        boolean wanted = themes.stream().anyMatch(theme -> THEME.matcher(theme).find());
        // 낮 행사는 관광지를 대신하므로 이틀에 하나, 저녁에 덧붙이는 야간 행사는 하루에 하나까지 넣는다.
        int daytime = wanted ? days.size() : (days.size() + 1) / 2;
        var schedule = new ArrayList<>(days);
        var filled = new HashSet<LocalDate>();
        var ordered = events.stream().filter(item -> places.containsKey(item.attractionId()))
                .sorted(Comparator.comparing(item -> !PlannerPlaces.mentioned(message, item.title()))).toList();
        for (var event : ordered) {
            boolean named = PlannerPlaces.mentioned(message, event.title());
            if (!named && NOT_VISITABLE.matcher(event.title()).find()) continue;
            if (!event.night() && !named && daytime <= 0) continue;
            var place = places.get(event.attractionId());
            Integer best = null;
            double nearest = Math.max(maxDistance, 10_000);
            for (int index = 0; index < schedule.size(); index++) {
                var day = schedule.get(index);
                if (filled.contains(day.travelDate()) || day.travelDate().isBefore(event.startDate()) || day.travelDate().isAfter(event.endDate())
                        || (event.night() && noNight.contains(day.travelDate()))) continue;
                double distance = day.items().stream().map(item -> byId.get(item.attractionId())).filter(java.util.Objects::nonNull)
                        .mapToDouble(item -> AiPlanSuggestionService.distance(item, place)).min().orElse(Double.POSITIVE_INFINITY);
                if (distance <= nearest && (best == null || distance < nearest)) {
                    nearest = distance;
                    best = index;
                }
            }
            if (best == null) continue;
            var items = new ArrayList<>(schedule.get(best).items());
            // 야간 행사는 낮 일정에 덧붙이므로 다른 장소를 빼지 않는다.
            if (!event.night() && items.size() >= PlannerRoute.MAX_STOPS) {
                var weakest = items.stream().skip(1).filter(item -> !PlannerRoute.essential(byId.get(item.attractionId()), message))
                        .min(Comparator.comparingInt(item -> PlannerRoute.score(byId.get(item.attractionId()))));
                if (weakest.isEmpty()) continue;
                items.remove(weakest.get());
            }
            items.add(event.night() ? items.size() : 1, new Item(place.id(), place.name(), 0, 0L));
            schedule.set(best, new Day(schedule.get(best).travelDate(), PlannerPlaces.numbered(items)));
            filled.add(schedule.get(best).travelDate());
            if (!event.night()) daytime--;
        }
        return schedule;
    }

    /** 일정에 들어간 행사에는 방문 날짜를 표시한다. */
    static List<Event> visited(List<Event> events, List<Day> days) {
        Map<Long, LocalDate> dates = days.stream().flatMap(day -> day.items().stream().filter(item -> "EVENT".equals(item.kind()))
                .map(item -> Map.entry(item.attractionId(), day.travelDate()))).collect(Collectors.toMap(Map.Entry::getKey, Map.Entry::getValue, (a, b) -> a));
        return events.stream().map(item -> new Event(item.attractionId(), item.title(), item.startDate(), item.endDate(), item.operatingHours(),
                item.address(), item.imageUrl(), item.latitude(), item.longitude(), item.night(),
                item.attractionId() == null ? null : dates.get(item.attractionId()))).toList();
    }

    /** visitDate가 null이면 일정에는 넣지 않고 소개만 하는 행사다. */
    public record Event(Long attractionId, String title, LocalDate startDate, LocalDate endDate, String operatingHours, String address,
                        String imageUrl, Double latitude, Double longitude, boolean night, LocalDate visitDate) {}
}
