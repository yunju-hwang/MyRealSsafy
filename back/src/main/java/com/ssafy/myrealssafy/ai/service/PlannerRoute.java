package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Candidate;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Day;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Item;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.ModelInput;
import com.ssafy.myrealssafy.global.geo.GeoDistance;
import java.time.LocalDateTime;
import java.time.LocalTime;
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
public final class PlannerRoute {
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

    private static final LocalTime LUNCH_FROM = LocalTime.of(11, 0);
    private static final LocalTime DINNER_FROM = LocalTime.of(17, 30);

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
        return Math.max(0, value);
    }

    static int score(Candidate item) { return item.popularity() + item.preferenceScore() * 5 + (item.bookmarked() ? 100 : 0); }

    static boolean requested(String message, Candidate item) {
        String name = item.name().replaceAll("\\s+", "");
        return name.length() >= 2 && Objects.toString(message, "").replaceAll("\\s+", "").contains(name);
    }

    /** 다른 장소로 바꾸면 안 되는 방문지. */
    static boolean essential(Candidate item, String message) { return item == null || star(item) || requested(message, item); }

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
     * 하루를 시작해 끝낼 때까지 방문 시간을 배정하고, 시간이 모자란 장소는 뺀다. 여유가 있으면 머무는 시간을 최대 1.5배까지 늘린다.
     * 관광지를 하나도 방문할 수 없으면 null이다.
     */
    static Day timeline(Day day, Window window, Map<Long, PlannerWeather.Point> points, Map<Long, Integer> stays) {
        var planned = arrange(day, window, points, stays, 1);
        for (double scale : new double[] {1.5, 1.25}) {
            var relaxed = arrange(day, window, points, stays, scale);
            if (relaxed.items().size() >= planned.items().size() && !lateDinner(relaxed)) {
                planned = relaxed;
                break;
            }
        }
        return planned.items().stream().noneMatch(item -> "ATTRACTION".equals(item.kind()) || "EVENT".equals(item.kind())) ? null : planned;
    }

    private static boolean lateDinner(Day day) {
        return day.items().stream().anyMatch(item -> "MEAL".equals(item.kind()) && item.startTime().isAfter(LocalTime.of(19, 0)));
    }

    private static Day arrange(Day day, Window window, Map<Long, PlannerWeather.Point> points, Map<Long, Integer> stays, double scale) {
        var waiting = new java.util.ArrayDeque<>(day.items());
        var items = new ArrayList<Item>();
        var clock = window.start();
        var here = window.from();
        int postponed = 0;
        while (!waiting.isEmpty()) {
            var item = waiting.poll();
            var there = points.getOrDefault(item.attractionId(), here);
            var start = round(here == null || there == null ? clock : clock.plusMinutes(travel(here, there, window.mode()).minutes()));
            var opens = window.opens().get(item.attractionId());
            if (opens != null && start.toLocalTime().isBefore(opens)) start = start.toLocalDate().atTime(opens);
            boolean meal = "MEAL".equals(item.kind());
            if (!meal && !start.toLocalTime().isBefore(LocalTime.of(18, 0))) {
                // 저녁때가 됐으면 남은 식사부터 한다.
                var dinner = waiting.stream().filter(next -> "MEAL".equals(next.kind())).findFirst();
                if (dinner.isPresent()) {
                    waiting.remove(dinner.get());
                    waiting.addFirst(item);
                    waiting.addFirst(dinner.get());
                    continue;
                }
            }
            if (meal && !mealTime(start.toLocalTime())) {
                if (waiting.stream().anyMatch(next -> !"MEAL".equals(next.kind())) && postponed++ < MAX_STOPS) {
                    // 다음 장소를 먼저 방문한 뒤 다시 시도한다.
                    var next = waiting.poll();
                    waiting.addFirst(item);
                    waiting.addFirst(next);
                    continue;
                }
                start = start.toLocalDate().atTime(start.toLocalTime().isBefore(LUNCH_FROM) ? LUNCH_FROM : DINNER_FROM);
            }
            // 점심을 놓쳤으면 첫 장소 근처 식당 대신, 그때 있는 곳에서 가까운 저녁 식당을 쓴다.
            if (meal && !start.toLocalTime().isBefore(DINNER_FROM) && waiting.stream().anyMatch(next -> "MEAL".equals(next.kind()))) continue;
            // 점심을 먹은 지 4시간이 지나지 않았으면 저녁을 넣지 않는다.
            var served = items.stream().filter(done -> "MEAL".equals(done.kind())).reduce((before, after) -> after);
            if (meal && served.isPresent() && start.toLocalTime().isBefore(served.get().startTime().plusHours(4))) {
                if (served.get().startTime().isAfter(LocalTime.of(16, 0))) continue;
                start = start.toLocalDate().atTime(served.get().startTime().plusHours(4));
                if (start.toLocalTime().isBefore(DINNER_FROM)) start = start.toLocalDate().atTime(DINNER_FROM);
            }
            long stay = meal || opens != null ? 60 : "CAFE".equals(item.kind()) ? 40 : Math.round(stays.getOrDefault(item.attractionId(), 80) * scale / 10) * 10;
            var end = start.plusMinutes(stay);
            var leave = window.to() == null || there == null ? end : end.plusMinutes(travel(there, window.to(), window.mode()).minutes());
            // 기본 종료 시각(21시)이면 야간 행사는 22시까지 볼 수 있게 한다.
            boolean extended = opens != null && window.to() == null && window.end().toLocalTime().equals(LocalTime.of(21, 0));
            if (leave.isAfter(extended ? window.end().plusHours(1) : window.end())) continue;
            if (!meal && opens == null && !leavesTimeForEvent(waiting, end, there, window, points, "CAFE".equals(item.kind()))) continue;
            items.add(new Item(item.attractionId(), item.name(), items.size() + 1, item.estimatedCost(), start.toLocalTime(), end.toLocalTime(),
                    item.kind(), item.price(), item.reason()));
            clock = end;
            here = there;
        }
        return new Day(day.travelDate(), items);
    }

    /** 그날 저녁에만 볼 수 있는 행사가 남아 있으면 다른 장소 때문에 놓치지 않게 한다. */
    private static boolean leavesTimeForEvent(java.util.Collection<Item> waiting, LocalDateTime end, PlannerWeather.Point here, Window window,
                                              Map<Long, PlannerWeather.Point> points, boolean cafe) {
        var event = waiting.stream().filter(item -> window.opens().containsKey(item.attractionId())).findFirst();
        if (event.isEmpty()) return true;
        long meals = waiting.stream().filter(item -> "MEAL".equals(item.kind())).count();
        var there = points.get(event.get().attractionId());
        long travel = here == null || there == null ? 0 : travel(here, there, window.mode()).minutes();
        // 남은 식사는 이동을 포함해 80분으로 본다.
        // 카페는 21시 안에 행사까지 마칠 수 있을 때만 남기고, 관광지는 행사 연장 시각까지 허용한다.
        var limit = !cafe && window.to() == null && window.end().toLocalTime().equals(LocalTime.of(21, 0)) ? window.end().plusHours(1) : window.end();
        return !end.plusMinutes(travel + Math.min(1, meals) * 80 + 60).isAfter(limit);
    }

    private static boolean mealTime(LocalTime time) {
        return !time.isBefore(LUNCH_FROM) && !time.isAfter(LocalTime.of(15, 0)) || !time.isBefore(DINNER_FROM);
    }

    private static LocalDateTime round(LocalDateTime time) {
        return time.plusMinutes((10 - time.getMinute() % 10) % 10).truncatedTo(java.time.temporal.ChronoUnit.MINUTES);
    }

    /** 직선거리에 도로 굴곡을 더해 추정한다. 대중교통은 대기·환승 10분, 자동차는 주차 5분을 포함한다. */
    static Travel travel(PlannerWeather.Point from, PlannerWeather.Point to, Mode mode) {
        double meters = 1.3 * GeoDistance.meters(from.latitude().doubleValue(), from.longitude().doubleValue(),
                to.latitude().doubleValue(), to.longitude().doubleValue());
        var used = meters <= 1_300 ? Mode.WALK : mode;
        double minutes = switch (used) {
            case WALK -> meters / 65;
            case TRANSIT -> 10 + meters / 333;
            case CAR -> 5 + meters / 450;
        };
        return new Travel(null, used, Math.round(meters), (int) Math.ceil(minutes));
    }

    /** 앞 장소에서 오는 이동을 각 항목에 붙인다. 마지막 날에는 역이나 터미널로 가는 이동도 계산한다. */
    static Day withTravel(Day day, Place from, Place to, Mode mode, Map<Long, PlannerWeather.Point> points) {
        var items = new ArrayList<Item>();
        var previous = from;
        for (var item : day.items()) {
            var point = points.get(item.attractionId());
            items.add(previous == null || point == null ? item.withTravel(null) : item.withTravel(travel(previous.point(), point, mode).from(previous.name())));
            previous = point == null ? null : new Place(item.name(), point);
        }
        var last = to == null || previous == null ? null : travel(previous.point(), to.point(), mode).from(previous.name());
        return new Day(day.travelDate(), items, day.weather(), day.foodRecommendations(), last);
    }

    record Place(String name, PlannerWeather.Point point) {}

    public enum Mode {
        WALK, TRANSIT, CAR;

        static Mode of(String transportType) {
            String value = Objects.toString(transportType, "").toUpperCase(java.util.Locale.ROOT);
            return value.contains("CAR") || value.contains("렌터카") || value.contains("자가용") ? CAR
                    : value.contains("WALK") || value.contains("도보") ? WALK : TRANSIT;
        }
    }

    /** 실제 경로가 아니라 거리로 계산한 추정치다. */
    public record Travel(String from, Mode method, long distanceMeters, int minutes) {
        Travel from(String name) { return new Travel(name, method, distanceMeters, minutes); }
    }

    /** 유형별로 머무는 시간(분). */
    static int stay(int typeId) {
        return switch (typeId) {
            case 14, 15 -> 90;
            case 28 -> 120;
            case 38 -> 70;
            default -> 80;
        };
    }

    /** from이 null이면 첫 장소에서 하루를 시작한다. to가 있으면 end까지 그곳에 도착해야 한다. */
    record Window(LocalDateTime start, PlannerWeather.Point from, LocalDateTime end, PlannerWeather.Point to, Mode mode, Map<Long, LocalTime> opens) {
        Window(LocalDateTime start, PlannerWeather.Point from, LocalDateTime end, PlannerWeather.Point to) {
            this(start, from, end, to, Mode.TRANSIT, Map.of());
        }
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
        if (item.typeId() == 15) return "여행 기간에 열리는 행사예요. 운영 시간과 요금은 방문 전에 확인해 주세요.";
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
