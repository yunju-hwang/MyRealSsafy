package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Candidate;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Day;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Item;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.ModelInput;
import com.ssafy.myrealssafy.global.geo.GeoDistance;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;

/** 대표 명소와 찜한 장소를 중심으로 날짜별 동선을 다듬는다. */
final class PlannerRoute {
    static final int MAX_STOPS = 3;
    /** 이 점수보다 낮으면 근처의 더 알려진 장소로 바꿔 본다. */
    static final int POPULAR = 35;
    static final int CANDIDATES = 60;
    private static final double LANDMARK_AREA_METERS = 5_000;
    private static final double ARRIVAL_AREA_METERS = 40_000;
    private static final double NEXT_DAY_METERS = 80_000;
    // 중심 관광지 순위는 구·군 안에서만 매겨져, 주민 시설도 높은 순위에 오른다.
    private static final Pattern LOCAL_FACILITY = Pattern.compile("체육공원|근린공원|어린이공원|체육관|체육센터|운동장|스포츠센터|문화센터|문화원"
            + "|문화예술회관|예술회관|아트센터|콘서트홀|도서관|주민|부두|터미널|선착장|방파제|교육|향교|선원$|캠핑|야영|낚시|골프|안전체험");

    private PlannerRoute() {}

    /** 구·군 순위만으로는 전국적인 인기를 알 수 없어 대표 명소와의 거리와 시설 성격을 함께 반영한다. */
    static List<Candidate> rank(Collection<Candidate> pool, String message) {
        var landmarks = pool.stream().filter(item -> item.landmarkPriority() != null).toList();
        return pool.stream().map(item -> item.withPopularity(popularity(item, landmarks)))
                .sorted(Comparator.comparingInt((Candidate item) -> score(item) + (requested(message, item) ? 500 : 0)).reversed()
                        .thenComparingLong(Candidate::id)).toList();
    }

    private static int popularity(Candidate item, List<Candidate> landmarks) {
        if (item.landmarkPriority() != null) return 100 - Math.min(20, item.landmarkPriority());
        int value = item.hubRank() == null ? 0 : Math.max(0, 60 - item.hubRank() * 2);
        if (landmarks.stream().anyMatch(landmark -> AiPlanSuggestionService.distance(landmark, item) <= LANDMARK_AREA_METERS)) value += 15;
        if (LOCAL_FACILITY.matcher(item.name()).find()) value -= 50;
        // 축제는 여행 날짜에 열리는지 후보 정보만으로 확인할 수 없다.
        if (item.typeId() == 15) value -= 30;
        return Math.max(0, value);
    }

    static int score(Candidate item) { return item.popularity() + item.preferenceScore() * 5 + (item.bookmarked() ? 100 : 0); }

    static boolean requested(String message, Candidate item) {
        String name = item.name().replaceAll("\\s+", "");
        return name.length() >= 2 && Objects.toString(message, "").replaceAll("\\s+", "").contains(name);
    }

    private static boolean star(Candidate item) { return item.bookmarked() || item.landmarkPriority() != null; }

    /** 하루의 첫 장소를 찜한 장소나 대표 명소로 맞춰, 나머지 장소가 그 주변으로 모이게 한다. */
    static List<Day> anchor(List<Day> days, ModelInput input) {
        var byId = byId(input.candidates());
        var used = used(days);
        var stars = input.candidates().stream().filter(PlannerRoute::star)
                .sorted(Comparator.comparingInt(PlannerRoute::score).reversed()).toList();
        var result = new ArrayList<Day>();
        for (var day : days) {
            var stops = stops(day, byId);
            var present = stops.stream().filter(PlannerRoute::star).max(Comparator.comparingInt(PlannerRoute::score));
            if (present.isPresent()) {
                stops.remove(present.get());
                stops.add(0, present.get());
            } else if (!requested(input.message(), stops.get(0))) {
                stars.stream().filter(item -> !used.contains(item.id())).findFirst().ifPresent(item -> {
                    used.remove(stops.get(0).id());
                    used.add(item.id());
                    stops.set(0, item);
                });
            }
            result.add(day(day, stops));
        }
        return result;
    }

    /** 첫날은 도착역이나 터미널에서 가까운 권역부터 시작한다. */
    static List<Day> startNear(List<Day> days, ModelInput input, PlannerWeather.Point arrival) {
        if (arrival == null) return days;
        var byId = byId(input.candidates());
        var schedule = new ArrayList<>(days.stream().map(day -> stops(day, byId)).toList());
        int nearest = 0;
        for (int index = 1; index < schedule.size(); index++) {
            if (distance(arrival, schedule.get(index).get(0)) < distance(arrival, schedule.get(nearest).get(0))) nearest = index;
        }
        if (distance(arrival, schedule.get(0).get(0)) > ARRIVAL_AREA_METERS) java.util.Collections.swap(schedule, 0, nearest);
        if (distance(arrival, schedule.get(0).get(0)) > ARRIVAL_AREA_METERS) {
            var used = used(days);
            input.candidates().stream().filter(item -> !used.contains(item.id()) && distance(arrival, item) <= ARRIVAL_AREA_METERS)
                    .max(Comparator.comparingInt(PlannerRoute::score)).ifPresent(item -> schedule.get(0).set(0, item));
        }
        var result = new ArrayList<Day>();
        for (int index = 0; index < days.size(); index++) result.add(day(days.get(index), schedule.get(index)));
        return result;
    }

    /** 다음 날 권역이 너무 멀면 이동이 편한 곳의 알려진 장소로 바꾼다. 찜하거나 직접 요청한 장소는 유지한다. */
    static List<Day> keepWithinReach(List<Day> days, ModelInput input) {
        var byId = byId(input.candidates());
        var used = used(days);
        var result = new ArrayList<Day>();
        Candidate previous = null;
        for (var day : days) {
            var stops = stops(day, byId);
            var current = stops.get(0);
            if (previous != null && !current.bookmarked() && !requested(input.message(), current)
                    && AiPlanSuggestionService.distance(previous, current) > NEXT_DAY_METERS) {
                var from = previous;
                input.candidates().stream().filter(item -> !used.contains(item.id()) && score(item) >= POPULAR)
                        .filter(item -> AiPlanSuggestionService.distance(from, item) <= NEXT_DAY_METERS)
                        .max(Comparator.comparingInt(PlannerRoute::score)).ifPresent(item -> {
                            used.add(item.id());
                            stops.set(0, item);
                        });
            }
            previous = stops.get(0);
            result.add(day(day, stops));
        }
        return result;
    }

    private static double distance(PlannerWeather.Point from, Candidate to) {
        return to.latitude() == null || to.longitude() == null ? Double.POSITIVE_INFINITY
                : GeoDistance.meters(from.latitude().doubleValue(), from.longitude().doubleValue(), to.latitude().doubleValue(), to.longitude().doubleValue());
    }

    /**
     * 도착 시각부터 첫날 방문 시간을 배정하고 21시를 넘는 장소는 뺀다. 식사는 점심이나 저녁 시간에 맞춰 순서를 옮긴다.
     * 관광지를 하나도 방문할 수 없으면 null이다.
     */
    static Day timeline(Day day, java.time.LocalDateTime arrivalAt, PlannerWeather.Point arrival, Map<Long, PlannerWeather.Point> points) {
        var waiting = new java.util.ArrayDeque<>(day.items());
        var items = new ArrayList<Item>();
        var clock = arrivalAt.plusMinutes(30);
        var here = arrival;
        int postponed = 0;
        while (!waiting.isEmpty()) {
            var item = waiting.poll();
            var there = points.getOrDefault(item.attractionId(), here);
            double meters = GeoDistance.meters(here.latitude().doubleValue(), here.longitude().doubleValue(),
                    there.latitude().doubleValue(), there.longitude().doubleValue());
            var start = clock.plusMinutes(meters <= 1_000 ? (long) Math.ceil(meters / 50) : 10 + (long) Math.ceil(meters * 1.3 / 333));
            start = start.plusMinutes((10 - start.getMinute() % 10) % 10).truncatedTo(java.time.temporal.ChronoUnit.MINUTES);
            boolean meal = "MEAL".equals(item.kind());
            var time = start.toLocalTime();
            boolean mealTime = !time.isBefore(java.time.LocalTime.of(11, 0)) && !time.isAfter(java.time.LocalTime.of(15, 30))
                    || !time.isBefore(java.time.LocalTime.of(17, 0));
            if (meal && !mealTime) {
                if (waiting.stream().anyMatch(next -> !"MEAL".equals(next.kind())) && postponed++ < MAX_STOPS) {
                    // 다음 장소를 먼저 방문한 뒤 다시 시도한다.
                    var next = waiting.poll();
                    waiting.addFirst(item);
                    waiting.addFirst(next);
                    continue;
                }
                start = start.toLocalDate().atTime(time.isBefore(java.time.LocalTime.of(11, 0)) ? 11 : 17, 0);
            }
            var end = start.plusMinutes(meal ? 60 : "CAFE".equals(item.kind()) ? 40 : 80);
            if (!end.toLocalDate().equals(day.travelDate()) || end.toLocalTime().isAfter(java.time.LocalTime.of(21, 0))) continue;
            items.add(new Item(item.attractionId(), item.name(), items.size() + 1, item.estimatedCost(), start.toLocalTime(), end.toLocalTime(),
                    item.kind(), item.price(), item.reason()));
            clock = end;
            here = there;
        }
        return items.stream().noneMatch(item -> "ATTRACTION".equals(item.kind())) ? null : new Day(day.travelDate(), items);
    }

    /** 아직 들어가지 못한 찜한 장소를 가장 가까운 날짜에 넣는다. 너무 멀면 넣지 않는다. */
    static List<Day> includeBookmarks(List<Day> days, ModelInput input, double maxDistance) {
        var byId = byId(input.candidates());
        var used = used(days);
        var schedule = new ArrayList<>(days.stream().map(day -> stops(day, byId)).toList());
        for (var bookmark : input.candidates()) {
            if (!bookmark.bookmarked() || used.contains(bookmark.id())) continue;
            var nearest = schedule.stream().filter(stops -> !stops.isEmpty())
                    .filter(stops -> AiPlanSuggestionService.distance(stops.get(0), bookmark) <= maxDistance)
                    .filter(stops -> stops.size() < MAX_STOPS || replaceable(stops, input.message()) != null)
                    .min(Comparator.comparingDouble(stops -> AiPlanSuggestionService.distance(stops.get(0), bookmark)));
            if (nearest.isEmpty()) continue;
            var stops = nearest.get();
            if (stops.size() < MAX_STOPS) stops.add(bookmark);
            else stops.set(stops.indexOf(replaceable(stops, input.message())), bookmark);
            used.add(bookmark.id());
        }
        var result = new ArrayList<Day>();
        for (int index = 0; index < days.size(); index++) result.add(day(days.get(index), ordered(schedule.get(index))));
        return result;
    }

    /** 첫 장소에서 가까운 순서로 이어 같은 곳을 오가지 않게 한다. */
    private static List<Candidate> ordered(List<Candidate> stops) {
        var waiting = new ArrayList<>(stops);
        var result = new ArrayList<Candidate>();
        while (!waiting.isEmpty()) {
            var next = result.isEmpty() ? waiting.get(0) : waiting.stream().min(Comparator.comparingDouble(
                    item -> AiPlanSuggestionService.distance(result.get(result.size() - 1), item))).orElseThrow();
            waiting.remove(next);
            result.add(next);
        }
        return result;
    }

    private static Candidate replaceable(List<Candidate> stops, String message) {
        return stops.stream().skip(1).filter(item -> !star(item) && !requested(message, item))
                .min(Comparator.comparingInt(PlannerRoute::score)).orElse(null);
    }

    static String reason(Candidate item) {
        if (item == null) return null;
        if (item.bookmarked()) return "찜한 장소예요.";
        if (item.landmarkPriority() != null) return "이 지역을 대표하는 명소예요.";
        return item.popularity() >= POPULAR ? "많이 찾는 중심 관광지예요." : null;
    }

    private static HashSet<Long> used(List<Day> days) {
        return days.stream().flatMap(day -> day.items().stream()).map(Item::attractionId).collect(Collectors.toCollection(HashSet::new));
    }

    private static ArrayList<Candidate> stops(Day day, Map<Long, Candidate> byId) {
        return new ArrayList<>(day.items().stream().map(item -> byId.get(item.attractionId())).toList());
    }

    private static Day day(Day day, List<Candidate> stops) {
        var items = new ArrayList<Item>();
        for (var stop : stops) items.add(new Item(stop.id(), stop.name(), items.size() + 1, stop.estimatedCost()));
        return new Day(day.travelDate(), items);
    }

    private static Map<Long, Candidate> byId(List<Candidate> candidates) {
        return candidates.stream().collect(Collectors.toMap(Candidate::id, Function.identity()));
    }
}
