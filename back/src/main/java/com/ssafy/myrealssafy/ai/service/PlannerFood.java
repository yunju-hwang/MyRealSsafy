package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.ai.service.PlannerCost.Tier;
import com.ssafy.myrealssafy.ai.service.PlannerPlaces.Context;
import com.ssafy.myrealssafy.ai.service.PlannerPlaces.Price;
import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService;
import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService.NearbyAttraction;
import com.ssafy.myrealssafy.global.geo.GeoDistance;
import com.ssafy.myrealssafy.place.KakaoPlaces;
import com.ssafy.myrealssafy.place.MealPrices;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** 방문지 주변 식당과 카페의 추천 순위를 매긴다. 같은 여행에서 이미 고른 메뉴는 뒤로 보낸다. */
@Component
class PlannerFood {
    private static final int SHOWN = 5;
    private static final double MAX_DETOUR_METERS = 2_000;
    private static final Pattern CAFE = Pattern.compile(
            "카페|커피|에스프레소|베이커리|로스터|디저트|베이글|마카롱|쿠키|빵|도넛|찻집|다방|제과|제빵|아이스크림|CAFE|COFFEE|스타벅스|투썸|이디야", Pattern.CASE_INSENSITIVE);
    private static final Pattern EXCLUDED = Pattern.compile("주점|호프|포차|술집|칵테일|와인바|PUB|브루어리|편의점|마트|구내식당|도시락|간식", Pattern.CASE_INSENSITIVE);
    private static final Pattern FRANCHISE = Pattern.compile("스타벅스|투썸|이디야|메가MGC|메가커피|컴포즈|빽다방|파스쿠찌|할리스|엔제리너스|맥도날드|롯데리아|버거킹|김밥천국|본죽");
    private static final Pattern CHEAP = Pattern.compile("국밥|분식|김밥|국수|밀면|냉면|떡볶이|만두|백반|돈까스|순대|우동|라면|라멘|토스트|버거|햄버거|해장국|칼국수|짜장|짬뽕|반점|중국요리|기사식당|완당|두부|비빔밥|죽|밥집|떡");
    private static final Pattern EXPENSIVE = Pattern.compile("한우|암소|오마카세|스시|호텔|파인|다이닝|대게|킹크랩|랍스터|장어|복어|복국|참치|스테이크|횟집|생선회|한정식|전복");
    // 앞에 있는 메뉴부터 확인한다. 돼지국밥은 고기가 아니라 국밥, 생선구이는 해산물이다.
    private static final Map<String, Pattern> MENUS = menus();
    private final AttractionCatalogService attractions;
    private final KakaoPlaces kakao;
    private final MealPrices prices;

    PlannerFood(AttractionCatalogService attractions, KakaoPlaces kakao, MealPrices prices) {
        this.attractions = attractions;
        this.kakao = kakao;
        this.prices = prices;
    }

    private static Map<String, Pattern> menus() {
        var menus = new LinkedHashMap<String, Pattern>();
        menus.put("국밥·탕", Pattern.compile("국밥|해장국|설렁탕|곰탕|순대|감자탕|삼계탕|추어탕|육개장|갈비탕|재첩국"));
        menus.put("면", Pattern.compile("밀면|냉면|면옥|국수|칼국수|막국수|쌀국수|우동|라멘|소바|완당"));
        menus.put("해산물", Pattern.compile("회집|횟집|생선|해물|해산물|조개|대게|게장|장어|복어|복국|대구탕|아구|아귀|낙지|쭈꾸미|주꾸미|꼼장어|굴|전복|참치|물회|매운탕|수산|어시장"));
        menus.put("일식", Pattern.compile("일식|초밥|스시|돈까스|돈가스|덮밥|오마카세|이자카야|텐동"));
        menus.put("중식", Pattern.compile("중식|중국|짜장|짬뽕|반점|마라|양꼬치|딤섬"));
        menus.put("양식", Pattern.compile("양식|파스타|피자|스테이크|이탈리|프랑스|버거|햄버거|브런치|레스토랑|멕시칸"));
        menus.put("아시아", Pattern.compile("베트남|태국|인도|아시아|동남아"));
        menus.put("닭요리", Pattern.compile("치킨|닭|찜닭|오리"));
        menus.put("고기", Pattern.compile("고기|갈비|한우|암소|삼겹|곱창|막창|족발|보쌈|불고기|육류|구이|정육|샤브"));
        menus.put("분식", Pattern.compile("분식|떡볶이|김밥|만두|라면"));
        menus.put("한식", Pattern.compile("한식|백반|두부|찌개|쌈|정식|비빔밥|식당|밥|가정식|회관|가든"));
        return menus;
    }

    /** 이름과 카카오 분류로 메뉴를 나눈다. 알 수 없으면 "기타"다. */
    static String menu(String name, String category) {
        for (String text : new String[] {name, Objects.toString(category, "")}) {
            for (var menu : MENUS.entrySet()) if (menu.getValue().matcher(text).find()) return menu.getKey();
        }
        return "기타";
    }

    static Tier tier(String text) {
        return EXPENSIVE.matcher(text).find() ? Tier.HIGH : CHEAP.matcher(text).find() ? Tier.LOW : Tier.MID;
    }

    /** 등록된 실제 가격, 메뉴의 전국 평균, 상호로 추정한 값 순으로 사용한다. */
    Price price(String name, String category, String address, String signature, boolean cafe) {
        var store = prices.find(name, address);
        if (store.isPresent()) {
            // 사이드 메뉴나 여러 명이 나누는 메뉴는 1인 금액의 기준으로 쓰지 않는다.
            var main = store.get().menus().stream().filter(menu -> menu.price() >= (cafe ? 1_500 : 4_000) && menu.price() <= 40_000).findFirst();
            if (main.isPresent()) return new Price(main.get().price(), level(main.get().price()), "GOOD_PRICE", store.get().menus());
        }
        if (cafe) return new Price(5_000, "LOW", "ESTIMATED");
        String text = Objects.toString(signature, "") + " " + name + " " + Objects.toString(category, "");
        var average = MealPrices.average(text);
        if (average.isPresent()) return new Price(average.get(), level(average.get()), "AVERAGE");
        var tier = tier(text);
        return new Price(switch (tier) { case LOW -> 10_000; case MID -> 18_000; case HIGH -> 45_000; }, tier.name(), "ESTIMATED");
    }

    private static String level(int price) { return price < 12_000 ? "LOW" : price < 25_000 ? "MID" : "HIGH"; }

    /** 1위는 일정에 넣는 곳이다. 가까운 곳이 저장돼 있지 않으면 selected가 모두 false이고 순위만 보여준다. */
    List<Ranked> rank(PlannerWeather.Point near, boolean cafe, Set<Long> used, Map<String, Integer> menus, Context context) {
        double latitude = near.latitude().doubleValue(), longitude = near.longitude().doubleValue();
        var found = new ArrayList<Entry>();
        for (int radius : new int[] {1_500, 4_000}) {
            found.clear();
            var stored = attractions.nearby(latitude, longitude, radius, 39L, 0, 100).content();
            var live = kakao.nearby(cafe ? KakaoPlaces.Group.CAFE : KakaoPlaces.Group.RESTAURANT, latitude, longitude, radius);
            collect(found, stored, live, latitude, longitude);
            for (var saved : context.bookmarks()) {
                if (saved.typeId() != 39 || saved.latitude() == null || saved.longitude() == null) continue;
                double distance = GeoDistance.meters(latitude, longitude, saved.latitude().doubleValue(), saved.longitude().doubleValue());
                if (distance > 5_000) continue;
                var existing = found.stream().filter(item -> Objects.equals(item.id(), saved.attractionId())).findFirst();
                existing.ifPresent(found::remove);
                found.add(existing.map(Entry::asBookmarked).orElseGet(() -> new Entry(saved.attractionId(), saved.name(), null, saved.address(), null, null,
                        distance, 15, true, new PlannerWeather.Point(saved.latitude(), saved.longitude()))));
            }
            found.removeIf(item -> !suitable(item, cafe) || (item.id() != null && used.contains(item.id())));
            if (found.stream().anyMatch(item -> item.id() != null)) break;
        }
        var order = Comparator.comparing((Entry item) -> !PlannerPlaces.mentioned(context.message(), item.name()))
                .thenComparing(item -> !item.bookmarked())
                // 메뉴가 겹치더라도 예산을 크게 넘는 곳은 고르지 않는다.
                .thenComparing(item -> !cafe && context.tier() != Tier.HIGH && tier(item.name() + " " + Objects.toString(item.category(), "")) == Tier.HIGH)
                .thenComparingInt(item -> cafe ? 0 : menus.getOrDefault(menu(item.name(), item.category()), 0))
                .thenComparing(item -> !cafe && "기타".equals(menu(item.name(), item.category())))
                .thenComparingInt(item -> cafe ? 0 : PlannerPlaces.gap(tier(item.name() + " " + Objects.toString(item.category(), "")), context.tier()))
                .thenComparing(item -> FRANCHISE.matcher(item.name()).find())
                // 카카오 노출 순서와 거리를 함께 본다. 250m가 순위 한 칸과 같다.
                // 가격이 확인된 착한가격업소는 두 칸 앞당긴다.
                .thenComparingDouble(item -> item.order() + item.distance() / 250 - (prices.find(item.name(), item.address()).isPresent() ? 2 : 0));
        var sorted = found.stream().sorted(order).toList();
        var chosen = sorted.stream().filter(item -> item.id() != null)
                .filter(item -> item.distance() <= MAX_DETOUR_METERS || item.bookmarked() || PlannerPlaces.mentioned(context.message(), item.name())).findFirst();
        if (sorted.isEmpty()) return List.of();
        var top = chosen.orElse(sorted.get(0));
        var shown = new ArrayList<Entry>(List.of(top));
        // 비교해서 고를 수 있도록 서로 다른 메뉴를 먼저 보여준다.
        var shownMenus = new java.util.HashSet<String>(Set.of(menu(top.name(), top.category())));
        if (!cafe) sorted.stream().filter(item -> shown.size() < SHOWN && !shown.contains(item) && shownMenus.add(menu(item.name(), item.category()))).forEach(shown::add);
        sorted.stream().filter(item -> shown.size() < SHOWN && !shown.contains(item)).forEach(shown::add);
        var result = new ArrayList<Ranked>();
        for (var item : shown) {
            String menu = cafe ? "카페" : menu(item.name(), item.category());
            result.add(new Ranked(result.size() + 1, item.id(), item.name(), menu, item.category(), item.address(), item.phone(), item.url(),
                    item.point().latitude(), item.point().longitude(), Math.round(item.distance()), price(item.name(), item.category(), item.address(), null, cafe),
                    item.bookmarked(), chosen.isPresent() && result.isEmpty(), item.bookmarked() ? "찜한 곳이에요."
                            : Math.round(item.distance()) + "m 거리의 " + (cafe ? "카페예요." : "기타".equals(menu) ? "식당이에요." : menu + " 식당이에요.")));
        }
        return result;
    }

    /** 저장된 음식점과 카카오 장소가 같은 곳이면 하나로 합쳐 메뉴와 링크를 붙인다. */
    private static void collect(List<Entry> found, List<NearbyAttraction> stored, List<KakaoPlaces.Place> live, double latitude, double longitude) {
        var remaining = new ArrayList<>(live);
        for (var item : stored) {
            var match = remaining.stream().filter(place -> same(item, place)).findFirst().orElse(null);
            var point = new PlannerWeather.Point(item.latitude(), item.longitude());
            if (match == null) {
                found.add(new Entry(item.attractionId(), item.name(), null, null, null, null, item.distanceMeters(), 15, false, point));
            } else {
                found.add(new Entry(item.attractionId(), item.name(), match.category(), match.address(), match.phone(), match.url(),
                        item.distanceMeters(), live.indexOf(match), false, point));
                remaining.remove(match);
            }
        }
        for (var place : remaining) {
            found.add(new Entry(null, place.name(), place.category(), place.address(), place.phone(), place.url(),
                    GeoDistance.meters(latitude, longitude, place.latitude(), place.longitude()), live.indexOf(place), false,
                    new PlannerWeather.Point(java.math.BigDecimal.valueOf(place.latitude()), java.math.BigDecimal.valueOf(place.longitude()))));
        }
    }

    static boolean same(NearbyAttraction stored, KakaoPlaces.Place place) {
        return MealPrices.sameName(stored.name(), place.name())
                && MealPrices.near(stored.latitude().doubleValue(), stored.longitude().doubleValue(), place.latitude(), place.longitude());
    }

    private static boolean suitable(Entry item, boolean cafe) {
        String category = Objects.toString(item.category(), "");
        // 카카오가 음식점으로 분류한 곳은 이름에 "빵"이나 "커피"가 있어도 식당이다.
        boolean isCafe = category.isEmpty() ? CAFE.matcher(item.name()).find() : category.contains("카페") || category.contains("제과");
        return isCafe == cafe && !EXCLUDED.matcher(item.name() + " " + category).find();
    }

    private record Entry(Long id, String name, String category, String address, String phone, String url, double distance, int order,
                         boolean bookmarked, PlannerWeather.Point point) {
        Entry asBookmarked() { return new Entry(id, name, category, address, phone, url, distance, order, true, point); }
    }

    /** attractionId가 null이면 카카오에만 있는 곳이라 일정에 바로 추가할 수 없다. */
    record Ranked(int rank, Long attractionId, String name, String menu, String category, String address, String phone, String placeUrl,
                  java.math.BigDecimal latitude, java.math.BigDecimal longitude, long distanceMeters, Price price, boolean bookmarked,
                  boolean selected, String reason) {
        Ranked withSelected(boolean value) {
            return new Ranked(rank, attractionId, name, menu, category, address, phone, placeUrl, latitude, longitude, distanceMeters, price,
                    bookmarked, value, reason);
        }

        Ranked withPrice(Price value) {
            return new Ranked(rank, attractionId, name, menu, category, address, phone, placeUrl, latitude, longitude, distanceMeters, value,
                    bookmarked, selected, reason);
        }
    }
}
