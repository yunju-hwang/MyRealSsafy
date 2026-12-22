package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Candidate;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Day;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Item;
import com.ssafy.myrealssafy.ai.service.PlannerCost.Tier;
import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper;
import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService;
import com.ssafy.myrealssafy.attraction.service.AttractionRecommendationService;
import com.ssafy.myrealssafy.attraction.service.AttractionRecommendationService.Recommendation;
import com.ssafy.myrealssafy.attraction.tour.TourLodgingPrice;
import com.ssafy.myrealssafy.global.geo.GeoDistance;
import com.ssafy.myrealssafy.member.dto.TravelPreference;
import com.ssafy.myrealssafy.member.service.MemberPreferenceService;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.OptionalLong;
import java.util.Set;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.TimeUnit;
import java.util.function.Function;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

/** 동선 근처의 식당·카페와 예산에 맞는 숙소를 고른다. 음식점은 가격 자료가 없어 이름으로 금액대를 추정한다. */
@Component
public class PlannerPlaces {
    static final int MAX_ITEMS = 6;
    private static final Pattern CAFE = Pattern.compile(
            "카페|커피|베이커리|로스터|디저트|베이글|마카롱|쿠키|빵|도넛|찻집|다방|제과|제빵|아이스크림|CAFE|COFFEE|스타벅스|투썸|이디야", Pattern.CASE_INSENSITIVE);
    private static final Pattern NOT_MEAL = Pattern.compile("주점|호프|포차|술집|칵테일|와인바|PUB|브루어리|편의점|마트", Pattern.CASE_INSENSITIVE);
    private static final Pattern CHEAP_MEAL = Pattern.compile("국밥|분식|김밥|국수|밀면|냉면|떡볶이|만두|백반|돈까스|순대|우동|라면|토스트|버거|해장국|칼국수|짜장|반점|기사식당|완당|두부|비빔밥|죽|밥집|떡");
    private static final Pattern EXPENSIVE_MEAL = Pattern.compile("한우|암소|오마카세|스시|호텔|파인|다이닝|대게|킹크랩|랍스터|장어|복어|복국|참치|스테이크|횟집|한정식|전복");
    private static final Pattern KNOWN_MEAL = Pattern.compile("식당|밥|국|탕|찌개|찜|갈비|고기|구이|족발|보쌈|불고기|닭|삼겹|곱창|순두부|두부|면|만두|초밥|스시|돈까스|덮밥|파스타|피자|버거|횟|회집|해물|생선|장어|한정식|정식|한우|암소|반점|맛집|가든|회관|밀면|분식|쌈");
    private static final Pattern CHEAP_ROOM = Pattern.compile("게스트하우스|호스텔|모텔|민박|여관|여인숙|게하|토요코인");
    private static final Pattern EXPENSIVE_ROOM = Pattern.compile("그랜드|파라다이스|시그니엘|롯데호텔|신라호텔|조선|아난티|하얏트|힐튼|메리어트|쉐라톤|윈덤|인터컨티넨탈|풀빌라|리조트|워커힐|포시즌스|엘시티");
    private static final Pattern FRUGAL = Pattern.compile("짠돌|짠순|절약|가성비|알뜰|실속|저렴|BUDGET|FRUGAL|SAVINGS", Pattern.CASE_INSENSITIVE);
    private static final Pattern LUXURY = Pattern.compile("럭셔리|플렉스|고급|호캉스|SPLURGE|LUXURY", Pattern.CASE_INSENSITIVE);
    private static final Pattern FOOD = Pattern.compile("맛집|미식|먹방|먹거리|음식|FOOD", Pattern.CASE_INSENSITIVE);
    private final AttractionCatalogService attractions;
    private final AttractionRecommendationService recommendations;
    private final AttractionCatalogMapper catalog;
    private final MemberPreferenceService preferences;
    private final TourLodgingPrice prices;

    PlannerPlaces(AttractionCatalogService attractions, AttractionRecommendationService recommendations, AttractionCatalogMapper catalog,
                  MemberPreferenceService preferences, TourLodgingPrice prices) {
        this.attractions = attractions;
        this.recommendations = recommendations;
        this.catalog = catalog;
        this.preferences = preferences;
        this.prices = prices;
    }

    /** 이번 여행에서 고른 취향을 저장한 소비 성향보다 우선한다. */
    Tier maximumTier(long memberId, List<String> themes) {
        if (themes.stream().anyMatch(theme -> FRUGAL.matcher(theme).find())) return Tier.LOW;
        if (themes.stream().anyMatch(theme -> LUXURY.matcher(theme).find())) return Tier.HIGH;
        var saved = preferences.get(memberId);
        if (saved.contains(new TravelPreference("SPENDING_STYLE", "FRUGAL"))) return Tier.LOW;
        return saved.contains(new TravelPreference("SPENDING_STYLE", "SPLURGE")) ? Tier.HIGH : Tier.MID;
    }

    /** 첫 장소 근처에서 식사하고 마지막 장소 근처에서 카페에 들른다. 맛집 취향이면 저녁 식사도 넣는다. */
    List<Day> addMeals(List<Day> days, List<Candidate> candidates, Context context, Map<Long, PlannerWeather.Point> points) {
        var byId = candidates.stream().collect(Collectors.toMap(Candidate::id, Function.identity()));
        var used = days.stream().flatMap(day -> day.items().stream()).map(Item::attractionId).collect(Collectors.toCollection(HashSet::new));
        used.addAll(context.excluded());
        boolean food = context.themes().stream().anyMatch(theme -> FOOD.matcher(theme).find());
        candidates.stream().filter(item -> point(item) != null).forEach(item -> points.put(item.id(), point(item)));
        var result = new ArrayList<Day>();
        for (var day : days) {
            var stops = day.items().stream().filter(item -> point(byId.get(item.attractionId())) != null).toList();
            if (stops.isEmpty()) {
                result.add(day);
                continue;
            }
            var first = point(byId.get(stops.get(0).attractionId()));
            var last = point(byId.get(stops.get(stops.size() - 1).attractionId()));
            var items = new ArrayList<Item>();
            var lunch = place(first, false, used, context, points);
            for (var item : day.items()) {
                items.add(new Item(item.attractionId(), item.name(), 0, item.estimatedCost(), item.startTime(), item.endTime(),
                        item.kind() == null ? "ATTRACTION" : item.kind()));
                if (items.size() == 1 && lunch != null) items.add(lunch);
            }
            var cafe = place(last, true, used, context, points);
            if (cafe != null) items.add(cafe);
            var dinner = food ? place(last, false, used, context, points) : null;
            if (dinner != null) items.add(dinner);
            result.add(new Day(day.travelDate(), numbered(items)));
        }
        return result;
    }

    private Item place(PlannerWeather.Point near, boolean cafe, Set<Long> used, Context context,
                       Map<Long, PlannerWeather.Point> points) {
        double latitude = near.latitude().doubleValue(), longitude = near.longitude().doubleValue();
        var options = new ArrayList<Food>();
        for (var saved : context.bookmarks()) {
            if (saved.typeId() != 39 || saved.latitude() == null || saved.longitude() == null) continue;
            double distance = GeoDistance.meters(latitude, longitude, saved.latitude().doubleValue(), saved.longitude().doubleValue());
            if (distance <= 5_000) options.add(new Food(saved.attractionId(), saved.name(), distance, true, new PlannerWeather.Point(saved.latitude(), saved.longitude())));
        }
        for (int radius : new int[] {1_500, 4_000}) {
            attractions.nearby(latitude, longitude, radius, 39L, 0, 100).content()
                    .forEach(item -> options.add(new Food(item.attractionId(), item.name(), item.distanceMeters(), false,
                            new PlannerWeather.Point(item.latitude(), item.longitude()))));
            if (options.stream().anyMatch(item -> suitable(item, cafe, used))) break;
        }
        return options.stream().filter(item -> suitable(item, cafe, used))
                .min(Comparator.comparing((Food item) -> !mentioned(context.message(), item.name())).thenComparing(item -> !item.bookmarked())
                        .thenComparingInt(item -> cafe ? 0 : gap(mealTier(item.name()), context.tier()))
                        // 상호만으로 식당인지 알 수 있는 곳을 먼저 고른다.
                        .thenComparing(item -> !cafe && !KNOWN_MEAL.matcher(item.name()).find())
                        .thenComparingDouble(Food::distance))
                .map(item -> {
                    used.add(item.id());
                    points.put(item.id(), item.point());
                    // 식사는 기본 식비에 이미 들어 있어 일정 비용에 다시 더하지 않는다.
                    return new Item(item.id(), item.name(), 0, cafe ? 5_000L * context.travelers() : 0L, null, null, cafe ? "CAFE" : "MEAL",
                            null, item.bookmarked() ? "찜한 곳이에요." : "동선에서 가까운 " + (cafe ? "카페예요." : "식당이에요."));
                }).orElse(null);
    }

    private static boolean suitable(Food item, boolean cafe, Set<Long> used) {
        return !used.contains(item.id()) && CAFE.matcher(item.name()).find() == cafe && !NOT_MEAL.matcher(item.name()).find();
    }

    /** 방문 이유와 음식점의 추정 금액을 붙인다. */
    static List<Day> describe(List<Day> days, List<Candidate> candidates) {
        var byId = candidates.stream().collect(Collectors.toMap(Candidate::id, Function.identity()));
        return days.stream().map(day -> new Day(day.travelDate(), day.items().stream().map(item -> new Item(item.attractionId(), item.name(),
                item.visitOrder(), item.estimatedCost(), item.startTime(), item.endTime(), item.kind(), price(item),
                item.reason() != null ? item.reason() : PlannerRoute.reason(byId.get(item.attractionId())))).toList(), day.weather())).toList();
    }

    private static Price price(Item item) {
        if ("CAFE".equals(item.kind())) return new Price(5_000, "LOW", "ESTIMATED");
        if (!"MEAL".equals(item.kind())) return null;
        var tier = mealTier(item.name());
        return new Price(switch (tier) { case LOW -> 10_000; case MID -> 18_000; case HIGH -> 45_000; }, tier.name(), "ESTIMATED");
    }

    static Tier mealTier(String name) {
        return EXPENSIVE_MEAL.matcher(name).find() ? Tier.HIGH : CHEAP_MEAL.matcher(name).find() ? Tier.LOW : Tier.MID;
    }

    static Tier roomTier(String name) {
        return CHEAP_ROOM.matcher(name).find() ? Tier.LOW : EXPENSIVE_ROOM.matcher(name).find() ? Tier.HIGH : Tier.MID;
    }

    /** 예산 등급보다 비싼 곳은 저렴한 곳보다 뒤로 보낸다. */
    private static int gap(Tier actual, Tier wanted) {
        int difference = actual.ordinal() - wanted.ordinal();
        return difference > 0 ? difference * 3 : -difference;
    }

    /** 이어지는 밤의 동선이 가까우면 한 숙소에 머물고, 멀리 이동하면 숙소 후보를 나눈다. 묶음마다 최대 3곳이다. */
    List<Lodging> lodgings(long memberId, long regionId, List<Day> days, List<Candidate> candidates, double searchMeters, Context context) {
        var stays = stays(days, candidates);
        if (stays.isEmpty()) return List.of();
        var all = recommendations.recommend(memberId, regionId, 32, 1_000);
        var result = new ArrayList<Lodging>();
        for (var stay : stays) result.addAll(options(stay, all, searchMeters, stays.size() == 1 ? 10 : 5, context));
        return result;
    }

    static List<Stay> stays(List<Day> days, List<Candidate> candidates) {
        var byId = candidates.stream().collect(Collectors.toMap(Candidate::id, Function.identity()));
        var fallback = PlannerWeather.center(candidates);
        var stays = new ArrayList<Stay>();
        for (int night = 0; night < days.size() - 1; night++) {
            var center = PlannerWeather.center(days.get(night).items().stream().map(item -> byId.get(item.attractionId())).filter(Objects::nonNull).toList());
            if (center == null) center = stays.isEmpty() ? fallback : stays.get(stays.size() - 1).center();
            if (center == null) return List.of();
            var previous = stays.isEmpty() ? null : stays.get(stays.size() - 1);
            if (previous != null && meters(previous.center(), center) <= 20_000) {
                stays.set(stays.size() - 1, new Stay(previous.checkIn(), previous.nights() + 1, previous.center()));
            } else {
                stays.add(new Stay(days.get(night).travelDate(), 1, center));
            }
        }
        return stays;
    }

    private List<Lodging> options(Stay stay, List<Recommendation> all, double searchMeters, int lookupLimit, Context context) {
        var pool = new java.util.LinkedHashMap<Long, Room>();
        context.bookmarks().stream().filter(item -> item.typeId() == 32).map(item -> room(item, stay.center(), true))
                .filter(item -> item.distance() <= 30_000).forEach(item -> pool.put(item.place().attractionId(), item));
        var rooms = all.stream().map(item -> room(item, stay.center(), false)).toList();
        for (double radius : new double[] {searchMeters, 30_000}) {
            rooms.stream().filter(item -> item.distance() <= radius).forEach(item -> pool.putIfAbsent(item.place().attractionId(), item));
            if (pool.values().stream().filter(item -> !item.bookmarked()).count() >= 3) break;
        }
        var shortlist = pool.values().stream().filter(item -> !context.excluded().contains(item.place().attractionId()))
                .sorted(Comparator.comparing((Room item) -> !mentioned(context.message(), item.place().name())).thenComparing(item -> !item.bookmarked())
                        .thenComparingInt(item -> gap(roomTier(item.place().name()), context.tier()))
                        .thenComparingInt(item -> item.place().hubRank() == null ? 101 : item.place().hubRank())
                        .thenComparingDouble(Room::distance)).limit(lookupLimit).toList();
        // 요금 조회가 느린 숙소 때문에 일정 생성이 늦어지지 않도록 동시에 조회하고 4초까지만 기다린다.
        var lookups = shortlist.stream().map(item -> CompletableFuture.supplyAsync(() -> nightly(item, context.travelers()))
                .completeOnTimeout(OptionalLong.empty(), 4, TimeUnit.SECONDS).exceptionally(ex -> OptionalLong.empty())).toList();
        int count = (context.travelers() + 1) / 2;
        long limit = Math.round(context.tier().room * count * 1.3);
        var result = new ArrayList<Lodging>();
        for (int index = 0; index < shortlist.size(); index++) {
            var item = shortlist.get(index);
            var actual = lookups.get(index).join();
            long price = actual.orElse(roomTier(item.place().name()).room * count);
            result.add(new Lodging(item.place().attractionId(), item.place().name(), item.place().address(), item.place().latitude(),
                    item.place().longitude(), Math.round(item.distance()), stay.checkIn(), stay.nights(), price, price * stay.nights(),
                    actual.isPresent() ? "TOUR_API" : "ESTIMATED", price > limit, item.bookmarked(),
                    item.bookmarked() ? "찜한 숙소예요." : "여행 동선과 가까운 숙소예요."));
        }
        return result.stream().sorted(Comparator.comparing((Lodging item) -> !mentioned(context.message(), item.name()))
                .thenComparing(item -> !item.bookmarked()).thenComparing(Lodging::overBudget)
                .thenComparing(item -> !"TOUR_API".equals(item.priceSource()))).limit(3).toList();
    }

    private OptionalLong nightly(Room item, int travelers) {
        var detail = catalog.findDetail(item.place().attractionId(), null);
        return detail == null ? OptionalLong.empty() : prices.perNight(detail.contentId(), travelers);
    }

    private static Room room(Recommendation place, PlannerWeather.Point center, boolean bookmarked) {
        double distance = place.latitude() == null || place.longitude() == null ? Double.POSITIVE_INFINITY
                : GeoDistance.meters(center.latitude().doubleValue(), center.longitude().doubleValue(),
                        place.latitude().doubleValue(), place.longitude().doubleValue());
        return new Room(place, distance, bookmarked);
    }

    private static double meters(PlannerWeather.Point from, PlannerWeather.Point to) {
        return GeoDistance.meters(from.latitude().doubleValue(), from.longitude().doubleValue(), to.latitude().doubleValue(), to.longitude().doubleValue());
    }

    private static PlannerWeather.Point point(Candidate item) {
        return item == null || item.latitude() == null || item.longitude() == null ? null : new PlannerWeather.Point(item.latitude(), item.longitude());
    }

    static List<Item> numbered(List<Item> items) {
        var result = new ArrayList<Item>();
        for (var item : items) {
            result.add(new Item(item.attractionId(), item.name(), result.size() + 1, item.estimatedCost(), item.startTime(), item.endTime(),
                    item.kind(), item.price(), item.reason()));
        }
        return result;
    }

    private static boolean mentioned(String message, String name) {
        String value = name.replaceAll("\\s+", "");
        return value.length() >= 2 && Objects.toString(message, "").replaceAll("\\s+", "").contains(value);
    }

    /** excluded에는 사용자가 바꿔 달라고 한 기존 식당이나 숙소가 들어간다. */
    record Context(List<Recommendation> bookmarks, List<String> themes, Tier tier, int travelers, String message, Set<Long> excluded) {}
    private record Food(long id, String name, double distance, boolean bookmarked, PlannerWeather.Point point) {}
    record Stay(LocalDate checkIn, int nights, PlannerWeather.Point center) {}
    private record Room(Recommendation place, double distance, boolean bookmarked) {}

    /** 1인 기준 금액. source가 ESTIMATED면 상호로 추정한 값이다. */
    public record Price(long perPerson, String level, String source) {}

    /** pricePerNight는 전체 인원의 1박 요금이다. TOUR_API는 비수기 주중 최저가, ESTIMATED는 추정치다. */
    public record Lodging(long attractionId, String name, String address, BigDecimal latitude, BigDecimal longitude, long distanceMeters,
                          LocalDate checkIn, int nights, long pricePerNight, long totalPrice, String priceSource, boolean overBudget, boolean bookmarked, String reason) {}
}
