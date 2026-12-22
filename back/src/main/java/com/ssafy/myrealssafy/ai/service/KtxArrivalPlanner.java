package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Day;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Item;
import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService;
import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService.NearbyAttraction;
import com.ssafy.myrealssafy.global.geo.GeoDistance;
import com.ssafy.myrealssafy.transport.KtxTimetable.Train;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;

@Service
class KtxArrivalPlanner {
    private static final Pattern CAFE = Pattern.compile(
            "카페|커피|베이커리|로스터|디저트|브릭샌드|베이글|마카롱|쿠키|빵집|도넛|찻집|제과|제빵|아이스크림|CAFE|COFFEE|스타벅스",
            Pattern.CASE_INSENSITIVE);
    private static final Pattern MEAL = Pattern.compile("식당|밥집|우동|국밥|백반|국수|정식|찌개|면옥|분식|초밥|밀면|냉면|김밥|비빔밥|곰탕|순대|횟집|갈비|만두");
    private static final Pattern TRANSPORT_OR_SERVICE = Pattern.compile("열차|기차역|철도역|공항|버스.*터미널|여객.*터미널|관광안내소|주차장|택시승강장");
    private static final Pattern INDOOR = Pattern.compile("박물관|미술관|전시관|기념관|과학관|문학관|체험관|역사관|아쿠아리움");
    private final AttractionCatalogService attractions;

    KtxArrivalPlanner(AttractionCatalogService attractions) { this.attractions = attractions; }

    Day schedule(Train train, Day suggested, Set<Long> laterStops, Set<Long> landmarks, List<String> themes, int travelers,
                 PlannerCost.Limit limit) {
        return schedule(train.arrivalAt(), train.destination().latitude, train.destination().longitude,
                suggested, laterStops, landmarks, themes, travelers, limit, false);
    }

    Day schedule(LocalDateTime arrivalAt, double arrivalLatitude, double arrivalLongitude, Day suggested, Set<Long> laterStops,
                 Set<Long> landmarks, List<String> themes, int travelers, PlannerCost.Limit limit, boolean rainy) {
        var used = new HashSet<>(laterStops);
        var preferredIds = suggested.items().stream().map(Item::attractionId).toList();
        boolean frugal = themes.stream().anyMatch(theme -> theme.matches(".*(짠돌|절약|가성비|산책|이동 최소화|BUDGET).*"));
        boolean foodFirst = themes.stream().anyMatch(theme -> theme.matches(".*(맛집|미식|먹방|FOOD).*"));
        var kinds = new ArrayList<>(List.of(Kind.ATTRACTION, Kind.MEAL, Kind.CAFE));
        LocalDateTime clock = arrivalAt.plusMinutes(30);
        LocalTime arrivalBuffer = clock.toLocalTime();
        if ((foodFirst && arrivalBuffer.isAfter(LocalTime.of(11, 0)) && arrivalBuffer.isBefore(LocalTime.of(14, 30)))
                || (arrivalBuffer.isAfter(LocalTime.of(11, 30)) && arrivalBuffer.isBefore(LocalTime.of(13, 30)))
                || arrivalBuffer.isAfter(LocalTime.of(17, 30))) {
            kinds = new ArrayList<>(List.of(Kind.MEAL, Kind.ATTRACTION, Kind.CAFE));
        }

        var items = new ArrayList<Item>();
        double latitude = arrivalLatitude;
        double longitude = arrivalLongitude;
        long spent = 0;
        for (Kind kind : kinds) {
            long spentSoFar = spent;
            int radius = items.isEmpty() ? 4500 : 1800;
            List<NearbyAttraction> nearby = List.of();
            // 비 예보가 있으면 야외 명소보다 박물관·미술관 같은 문화시설을 먼저 찾는다.
            boolean indoorFirst = rainy && kind == Kind.ATTRACTION;
            if (indoorFirst) {
                nearby = attractions.nearby(latitude, longitude, radius, 14L, 0, 100).content().stream()
                        .filter(candidate -> INDOOR.matcher(candidate.name()).find() && !used.contains(candidate.attractionId())).toList();
            }
            if (nearby.isEmpty()) {
                nearby = attractions.nearby(latitude, longitude, radius, kind == Kind.ATTRACTION ? 12L : 39L, 0, 100).content();
            }
            var place = nearby.stream().filter(candidate -> !used.contains(candidate.attractionId()))
                    .filter(candidate -> kind != Kind.ATTRACTION || !TRANSPORT_OR_SERVICE.matcher(candidate.name()).find())
                    .filter(candidate -> kind == Kind.ATTRACTION || CAFE.matcher(candidate.name()).find() == (kind == Kind.CAFE))
                    .filter(candidate -> limit.permits(spentSoFar + cost(candidate, kind, travelers)))
                    .min(Comparator.<NearbyAttraction, Boolean>comparing(candidate -> frugal && cost(candidate, kind, travelers) > 0)
                            .thenComparing(candidate -> kind == Kind.ATTRACTION && !landmarks.contains(candidate.attractionId()))
                            .thenComparing(candidate -> kind == Kind.MEAL && !MEAL.matcher(candidate.name()).find())
                            .thenComparing(candidate -> !preferredIds.contains(candidate.attractionId()))
                            .thenComparingDouble(NearbyAttraction::distanceMeters));
            if (place.isEmpty()) continue;
            var selected = place.get();
            long minutes = Math.max(10, Math.round(GeoDistance.meters(latitude, longitude,
                    selected.latitude().doubleValue(), selected.longitude().doubleValue()) / 65.0));
            var start = clock.plusMinutes(minutes);
            if (kind == Kind.MEAL && start.toLocalTime().isBefore(LocalTime.of(11, 30))) {
                start = start.toLocalDate().atTime(11, 30);
            } else if (kind == Kind.MEAL && start.toLocalTime().isAfter(LocalTime.of(14, 30))
                    && start.toLocalTime().isBefore(LocalTime.of(17, 30))) {
                start = start.toLocalDate().atTime(17, 30);
            }
            var end = start.plusMinutes(kind.minutes);
            if (!end.toLocalDate().equals(suggested.travelDate()) || end.toLocalTime().isAfter(LocalTime.of(21, 0))) continue;
            long cost = cost(selected, kind, travelers);
            items.add(new Item(selected.attractionId(), selected.name(), items.size() + 1, cost,
                    start.toLocalTime(), end.toLocalTime(), kind.name()));
            spent += cost;
            clock = end;
            latitude = selected.latitude().doubleValue();
            longitude = selected.longitude().doubleValue();
            used.add(selected.attractionId());
        }
        return new Day(suggested.travelDate(), items);
    }

    private static long cost(NearbyAttraction stop, Kind kind, int travelers) {
        return switch (kind) {
            case ATTRACTION -> PlannerCost.stop(stop.name(), 12, travelers);
            case MEAL -> 0; // 식비는 이미 기본 예산에 포함된다.
            case CAFE -> 5_000L * travelers;
        };
    }

    private enum Kind {
        ATTRACTION(60), MEAL(50), CAFE(40);
        final int minutes;
        Kind(int minutes) { this.minutes = minutes; }
    }
}
