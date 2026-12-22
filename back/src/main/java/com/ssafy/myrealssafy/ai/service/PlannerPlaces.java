package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Candidate;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Day;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Item;
import com.ssafy.myrealssafy.ai.service.PlannerCost.Tier;
import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper;
import com.ssafy.myrealssafy.attraction.service.AttractionRecommendationService;
import com.ssafy.myrealssafy.attraction.service.AttractionRecommendationService.Recommendation;
import com.ssafy.myrealssafy.attraction.tour.TourLodgingPrice;
import com.ssafy.myrealssafy.attraction.tour.TourMenus;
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
    static final int MAX_ITEMS = 7;
    private static final Pattern CHEAP_ROOM = Pattern.compile("게스트하우스|호스텔|모텔|민박|여관|여인숙|게하|토요코인");
    private static final Pattern EXPENSIVE_ROOM = Pattern.compile("그랜드|파라다이스|시그니엘|롯데호텔|신라호텔|조선|아난티|하얏트|힐튼|메리어트|쉐라톤|윈덤|인터컨티넨탈|풀빌라|리조트|워커힐|포시즌스|엘시티");
    private static final Pattern FRUGAL = Pattern.compile("짠돌|짠순|절약|가성비|알뜰|실속|저렴|BUDGET|FRUGAL|SAVINGS", Pattern.CASE_INSENSITIVE);
    private static final Pattern LUXURY = Pattern.compile("럭셔리|플렉스|고급|호캉스|SPLURGE|LUXURY", Pattern.CASE_INSENSITIVE);
    private final PlannerFood food;
    private final AttractionRecommendationService recommendations;
    private final AttractionCatalogMapper catalog;
    private final MemberPreferenceService preferences;
    private final TourLodgingPrice prices;
    private final TourMenus tourMenus;

    PlannerPlaces(PlannerFood food, AttractionRecommendationService recommendations, AttractionCatalogMapper catalog,
                  MemberPreferenceService preferences, TourLodgingPrice prices, TourMenus tourMenus) {
        this.food = food;
        this.recommendations = recommendations;
        this.catalog = catalog;
        this.preferences = preferences;
        this.prices = prices;
        this.tourMenus = tourMenus;
    }

    /** 이번 여행에서 고른 취향을 저장한 소비 성향보다 우선한다. */
    Tier maximumTier(long memberId, List<String> themes, boolean budgeted) {
        if (themes.stream().anyMatch(theme -> FRUGAL.matcher(theme).find())) return Tier.LOW;
        if (themes.stream().anyMatch(theme -> LUXURY.matcher(theme).find())) return Tier.HIGH;
        var saved = preferences.get(memberId);
        if (saved.contains(new TravelPreference("SPENDING_STYLE", "FRUGAL"))) return Tier.LOW;
        // 절약 취향이 아니면 예산이 허락하는 등급까지 쓰고, 예산을 정하지 않았으면 중간 등급을 쓴다.
        return saved.contains(new TravelPreference("SPENDING_STYLE", "SPLURGE")) || budgeted ? Tier.HIGH : Tier.MID;
    }

    /**
     * 첫 장소 근처에서 점심, 마지막 장소 근처에서 카페와 저녁을 고른다. 시간이 맞지 않는 항목은 시간표를 만들 때 빠진다.
     * 여행 전체에서 메뉴가 겹치지 않게 하고, 고른 곳과 비교할 순위를 slots에 담는다.
     */
    List<Day> addMeals(List<Day> days, List<Candidate> candidates, Context context, Map<Long, PlannerWeather.Point> points,
                       Map<LocalDate, List<FoodSlot>> slots) {
        candidates.stream().filter(item -> point(item) != null).forEach(item -> points.put(item.id(), point(item)));
        var used = days.stream().flatMap(day -> day.items().stream()).map(Item::attractionId).collect(Collectors.toCollection(HashSet::new));
        used.addAll(context.excluded());
        var menus = new java.util.HashMap<String, Integer>();
        var events = candidates.stream().filter(item -> item.typeId() == 15).map(Candidate::id).collect(Collectors.toSet());
        var result = new ArrayList<Day>();
        for (var day : days) {
            var stops = day.items().stream().filter(item -> points.containsKey(item.attractionId())).toList();
            if (stops.isEmpty()) {
                result.add(day);
                continue;
            }
            var first = stops.get(0);
            var last = stops.get(stops.size() - 1);
            var found = new ArrayList<FoodSlot>();
            var items = new ArrayList<Item>();
            var lunch = place("LUNCH", first, used, menus, context, points, found);
            Item night = null;
            for (var item : day.items()) {
                boolean event = events.contains(item.attractionId());
                var stop = new Item(item.attractionId(), item.name(), 0, item.estimatedCost(), item.startTime(), item.endTime(),
                        event ? "EVENT" : item.kind() == null ? "ATTRACTION" : item.kind());
                if (event && context.opens().containsKey(item.attractionId())) night = stop;
                else items.add(stop);
                if (items.size() == 1 && lunch != null && !items.contains(lunch)) items.add(lunch);
            }
            for (String slot : List.of("CAFE", "DINNER")) {
                var item = place(slot, last, used, menus, context, points, found);
                if (item != null) items.add(item);
            }
            // 야간 행사는 저녁을 먹은 뒤에 들른다.
            if (night != null) items.add(night);
            slots.put(day.travelDate(), found);
            result.add(new Day(day.travelDate(), numbered(items)));
        }
        return result;
    }

    private Item place(String slot, Item near, Set<Long> used, Map<String, Integer> menus, Context context,
                       Map<Long, PlannerWeather.Point> points, List<FoodSlot> slots) {
        boolean cafe = "CAFE".equals(slot);
        var ranked = food.rank(points.get(near.attractionId()), cafe, used, menus, context);
        if (ranked.isEmpty()) return null;
        var chosen = ranked.get(0);
        if (!chosen.selected()) {
            slots.add(new FoodSlot(slot, near.name(), null, ranked));
            return null;
        }
        used.add(chosen.attractionId());
        points.put(chosen.attractionId(), new PlannerWeather.Point(chosen.latitude(), chosen.longitude()));
        if (!cafe) menus.merge(chosen.menu(), 1, Integer::sum);
        slots.add(new FoodSlot(slot, near.name(), chosen.attractionId(), ranked));
        // 금액은 시간표가 정해진 뒤 describe에서 붙인다.
        return new Item(chosen.attractionId(), chosen.name(), 0, 0L, null, null, cafe ? "CAFE" : "MEAL",
                chosen.price(), chosen.reason());
    }

    /** 방문 이유, 음식점의 대표 메뉴와 금액을 붙인다. */
    List<Day> describe(List<Day> days, List<Candidate> candidates, Map<LocalDate, List<FoodSlot>> slots, int travelers) {
        var byId = candidates.stream().collect(Collectors.toMap(Candidate::id, Function.identity()));
        // 메뉴 조회가 느려도 일정 생성이 늦어지지 않게 동시에 조회하고 3초까지만 기다린다.
        var signatures = days.stream().flatMap(day -> day.items().stream()).filter(item -> "MEAL".equals(item.kind())).map(Item::attractionId).distinct()
                .collect(Collectors.toMap(Function.identity(), id -> CompletableFuture.supplyAsync(() -> signature(id))
                        .completeOnTimeout("", 3, TimeUnit.SECONDS).exceptionally(ex -> "")));
        var result = new ArrayList<Day>();
        for (var day : days) {
            // 시간이 맞지 않아 일정에서 빠진 식사는 순위도 보여주지 않는다.
            var shown = new ArrayList<>(slots.getOrDefault(day.travelDate(), List.of()).stream().filter(slot -> visible(slot, day)).toList());
            var items = new ArrayList<Item>();
            for (var item : day.items()) {
                boolean cafe = "CAFE".equals(item.kind());
                if (!cafe && !"MEAL".equals(item.kind())) {
                    items.add(new Item(item.attractionId(), item.name(), item.visitOrder(), item.estimatedCost(), item.startTime(), item.endTime(), item.kind(),
                            null, item.reason() != null ? item.reason() : PlannerRoute.reason(byId.get(item.attractionId()))));
                    continue;
                }
                var lookup = signatures.get(item.attractionId());
                String menu = lookup == null || lookup.join().isBlank() ? null : lookup.join();
                var ranked = shown.stream().flatMap(slot -> slot.places().stream()).filter(place -> Objects.equals(place.attractionId(), item.attractionId())).findFirst();
                var price = food.price(item.name(), ranked.map(PlannerFood.Ranked::category).orElse(null), ranked.map(PlannerFood.Ranked::address).orElse(null), menu, cafe);
                shown.replaceAll(slot -> new FoodSlot(slot.slot(), slot.near(), slot.selectedAttractionId(), slot.places().stream()
                        .map(place -> Objects.equals(place.attractionId(), item.attractionId()) ? place.withPrice(price) : place).toList()));
                items.add(new Item(item.attractionId(), item.name(), item.visitOrder(), price.perPerson() * travelers, item.startTime(), item.endTime(),
                        item.kind(), price, item.reason()).withSignature(menu));
            }
            result.add(new Day(day.travelDate(), items, day.weather(), List.copyOf(shown)));
        }
        return result;
    }

    /** 시간은 그대로 두고 같은 끼니의 식당만 바꾼다. */
    static Day replaceMeal(Day day, int slotIndex, PlannerFood.Ranked place, int travelers) {
        var slot = day.foodRecommendations().get(slotIndex);
        var items = day.items().stream().map(item -> !Objects.equals(slot.selectedAttractionId(), item.attractionId()) ? item
                : new Item(place.attractionId(), place.name(), item.visitOrder(), place.price().perPerson() * travelers, item.startTime(), item.endTime(),
                        item.kind(), place.price(), "예산에 맞춰 고른 곳이에요. " + place.reason())).toList();
        var slots = new ArrayList<>(day.foodRecommendations());
        slots.set(slotIndex, new FoodSlot(slot.slot(), slot.near(), place.attractionId(), slot.places().stream()
                .map(row -> row.withSelected(Objects.equals(row.attractionId(), place.attractionId()))).toList()));
        return new Day(day.travelDate(), items, day.weather(), slots);
    }

    private String signature(long attractionId) {
        var detail = catalog.findDetail(attractionId, null);
        return detail == null ? "" : tourMenus.signature(detail.contentId()).orElse("");
    }

    private static boolean visible(FoodSlot slot, Day day) {
        if (slot.selectedAttractionId() != null) return day.items().stream().anyMatch(item -> slot.selectedAttractionId().equals(item.attractionId()));
        var ends = day.items().stream().map(Item::endTime).filter(Objects::nonNull).max(Comparator.naturalOrder());
        return !"DINNER".equals(slot.slot()) || ends.isEmpty() || ends.get().isAfter(java.time.LocalTime.of(17, 0));
    }

    static Tier roomTier(String name) {
        return CHEAP_ROOM.matcher(name).find() ? Tier.LOW : EXPENSIVE_ROOM.matcher(name).find() ? Tier.HIGH : Tier.MID;
    }

    /** 예산 등급보다 비싼 곳은 저렴한 곳보다 뒤로 보낸다. */
    static int gap(Tier actual, Tier wanted) {
        int difference = actual.ordinal() - wanted.ordinal();
        return difference > 0 ? difference * 3 : -difference;
    }

    /** 이어지는 밤의 동선이 가까우면 한 숙소에 머물고, 멀리 이동하면 숙소 후보를 나눈다. 묶음마다 최대 3곳이다. */
    List<Lodging> lodgings(long memberId, long regionId, List<Day> days, List<Candidate> candidates, double searchMeters, Context context,
                           Long nightlyLimit) {
        var stays = stays(days, candidates);
        if (stays.isEmpty()) return List.of();
        var all = recommendations.recommend(memberId, regionId, 32, 1_000);
        var result = new ArrayList<Lodging>();
        for (var stay : stays) result.addAll(options(stay, all, searchMeters, stays.size() == 1 ? 10 : 6, context, nightlyLimit));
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

    private List<Lodging> options(Stay stay, List<Recommendation> all, double searchMeters, int lookupLimit, Context context,
                                  Long nightlyLimit) {
        var pool = new java.util.LinkedHashMap<Long, Room>();
        context.bookmarks().stream().filter(item -> item.typeId() == 32).map(item -> room(item, stay.center(), true))
                .filter(item -> item.distance() <= 30_000).forEach(item -> pool.put(item.place().attractionId(), item));
        var rooms = all.stream().map(item -> room(item, stay.center(), false)).toList();
        for (double radius : new double[] {searchMeters, 30_000}) {
            rooms.stream().filter(item -> item.distance() <= radius).forEach(item -> pool.putIfAbsent(item.place().attractionId(), item));
            // 한도 안에 들 만한 숙소가 3곳은 있어야 더 먼 곳을 찾지 않는다.
            if (pool.values().stream().filter(item -> !item.bookmarked() && (nightlyLimit == null
                    || roomTier(item.place().name()).room(context.travelers()) <= nightlyLimit)).count() >= 3) break;
        }
        var shortlist = pool.values().stream().filter(item -> !context.excluded().contains(item.place().attractionId()))
                .sorted(Comparator.comparing((Room item) -> !mentioned(context.message(), item.place().name())).thenComparing(item -> !item.bookmarked())
                        .thenComparingInt(item -> gap(roomTier(item.place().name()), context.tier()))
                        .thenComparingInt(item -> item.place().hubRank() == null ? 101 : item.place().hubRank())
                        .thenComparingDouble(Room::distance)).limit(lookupLimit).toList();
        // 요금 조회가 느린 숙소 때문에 일정 생성이 늦어지지 않도록 동시에 조회하고 4초까지만 기다린다.
        var lookups = shortlist.stream().map(item -> CompletableFuture.supplyAsync(() -> nightly(item, context.travelers()))
                .completeOnTimeout(OptionalLong.empty(), 4, TimeUnit.SECONDS).exceptionally(ex -> OptionalLong.empty())).toList();
        long limit = nightlyLimit == null ? Math.round(context.tier().room(context.travelers()) * 1.3) : nightlyLimit;
        var result = new ArrayList<Lodging>();
        for (int index = 0; index < shortlist.size(); index++) {
            var item = shortlist.get(index);
            var actual = lookups.get(index).join();
            long price = actual.orElse(roomTier(item.place().name()).room(context.travelers()));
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
                    item.kind(), item.price(), item.reason(), item.signatureMenu(), item.travel()));
        }
        return result;
    }

    static boolean mentioned(String message, String name) {
        String value = name.replaceAll("\\s+", "");
        return value.length() >= 2 && Objects.toString(message, "").replaceAll("\\s+", "").contains(value);
    }

    /** excluded에는 사용자가 바꿔 달라고 한 기존 식당이나 숙소가 들어간다. */
    record Context(List<Recommendation> bookmarks, List<String> themes, Tier tier, int travelers, String message, Set<Long> excluded,
                   Map<Long, java.time.LocalTime> opens) {
        Context(List<Recommendation> bookmarks, List<String> themes, Tier tier, int travelers, String message, Set<Long> excluded) {
            this(bookmarks, themes, tier, travelers, message, excluded, Map.of());
        }
    }
    record Stay(LocalDate checkIn, int nights, PlannerWeather.Point center) {}
    private record Room(Recommendation place, double distance, boolean bookmarked) {}

    /** slot은 LUNCH, CAFE, DINNER이고 near는 기준이 된 관광지다. 일정에 넣을 가까운 곳이 없으면 selectedAttractionId가 null이다. */
    public record FoodSlot(String slot, String near, Long selectedAttractionId, List<PlannerFood.Ranked> places) {
        FoodSlot unselected() { return new FoodSlot(slot, near, null, places.stream().map(place -> place.withSelected(false)).toList()); }
    }

    /** 1인 기준 금액. source는 GOOD_PRICE(등록된 실제 가격), AVERAGE(메뉴의 전국 평균), ESTIMATED(상호로 추정)이고 menus는 실제 가격이 있을 때만 있다. */
    public record Price(long perPerson, String level, String source, List<com.ssafy.myrealssafy.place.MealPrices.Menu> menus) {
        public Price(long perPerson, String level, String source) { this(perPerson, level, source, List.of()); }
    }

    /** pricePerNight는 전체 인원의 1박 요금이다. TOUR_API는 비수기 주중 최저가, ESTIMATED는 추정치다. */
    public record Lodging(long attractionId, String name, String address, BigDecimal latitude, BigDecimal longitude, long distanceMeters,
                          LocalDate checkIn, int nights, long pricePerNight, long totalPrice, String priceSource, boolean overBudget, boolean bookmarked, String reason) {}
}
