package com.ssafy.myrealssafy.ai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyInt;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Candidate;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Day;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Item;
import com.ssafy.myrealssafy.ai.service.PlannerCost.Tier;
import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper;
import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService;
import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService.NearbyAttraction;
import com.ssafy.myrealssafy.attraction.service.AttractionCatalogService.NearbyPage;
import com.ssafy.myrealssafy.attraction.service.AttractionRecommendationService;
import com.ssafy.myrealssafy.attraction.service.AttractionRecommendationService.Recommendation;
import com.ssafy.myrealssafy.attraction.tour.TourLodgingPrice;
import com.ssafy.myrealssafy.member.service.MemberPreferenceService;
import com.ssafy.myrealssafy.attraction.tour.TourMenus;
import com.ssafy.myrealssafy.place.KakaoPlaces;
import com.ssafy.myrealssafy.place.MealPrices;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.List;
import java.util.OptionalLong;
import java.util.Set;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

class PlannerPlacesTest {
    private static final BigDecimal LATITUDE = new BigDecimal("35.159");
    private static final BigDecimal LONGITUDE = new BigDecimal("129.160");
    private final LocalDate date = LocalDate.of(2030, 1, 12);
    private final AttractionCatalogService attractions = mock(AttractionCatalogService.class);
    private final KakaoPlaces kakao = mock(KakaoPlaces.class);
    private final TourMenus tourMenus = mock(TourMenus.class);
    private final AttractionRecommendationService recommendations = mock(AttractionRecommendationService.class);
    private final AttractionCatalogMapper catalog = mock(AttractionCatalogMapper.class);
    private final TourLodgingPrice prices = mock(TourLodgingPrice.class);
    private final PlannerPlaces places = new PlannerPlaces(new PlannerFood(attractions, kakao, new MealPrices()), recommendations,
            catalog, mock(MemberPreferenceService.class), prices, tourMenus);
    private final List<Candidate> candidates = List.of(new Candidate(1, "해운대해수욕장", 12, LATITUDE, LONGITUDE, 1, 1, 0, 0, "OUTDOOR"));
    private final List<Day> days = List.of(new Day(date, List.of(new Item(1, "해운대해수욕장", 1, 0L))), new Day(date.plusDays(1), List.of()));

    @BeforeEach
    void nearby() {
        when(attractions.nearby(anyDouble(), anyDouble(), anyInt(), eq(39L), eq(0), eq(100))).thenReturn(new NearbyPage(
                List.of(food(10, "해운대 한우집", 50), food(11, "돼지국밥", 300), food(12, "바다카페", 100), food(13, "포차", 10),
                        food(14, "할매국밥", 60), food(15, "원조밀면", 400), food(16, "언덕카페", 200)), 0, 100, 7, 1, false));
        when(kakao.nearby(any(), anyDouble(), anyDouble(), anyInt())).thenReturn(List.of());
    }

    private Day first(Tier tier, List<Recommendation> bookmarks, Set<Long> excluded) {
        return places.addMeals(days, candidates, context(tier, bookmarks, excluded), new HashMap<>(), new HashMap<>()).get(0);
    }

    @Test
    void choosesMealForBudgetTierAndMarksPriceAsEstimate() {
        var low = first(Tier.LOW, List.of(), Set.of());
        assertEquals(List.of("ATTRACTION", "MEAL", "CAFE", "MEAL"), low.items().stream().map(Item::kind).toList());
        assertEquals(14L, low.items().get(1).attractionId());
        assertEquals("ESTIMATED", low.items().get(1).price().source());
        assertEquals(10L, first(Tier.HIGH, List.of(), Set.of()).items().get(1).attractionId());
    }

    @Test
    void usesRealMenuPriceThenAverageAndChargesWholeGroup() {
        when(kakao.nearby(eq(KakaoPlaces.Group.RESTAURANT), anyDouble(), anyDouble(), anyInt())).thenReturn(List.of(
                new KakaoPlaces.Place("1", "부잣집밀면", "음식점 > 한식 > 냉면", "부산 부산진구 새싹로8번길 32", "", "", 35.159, 129.160)));
        when(attractions.nearby(anyDouble(), anyDouble(), anyInt(), eq(39L), eq(0), eq(100))).thenReturn(new NearbyPage(
                List.of(food(30, "부잣집 밀면", 10), food(31, "우리집", 20)), 0, 100, 2, 1, false));
        when(catalog.findDetail(31, null)).thenReturn(new AttractionCatalogMapper.DetailRow(31, "", 26, "", 39, "", null, null, LATITUDE, LONGITUDE,
                null, null, null, "UNKNOWN", false, 3131));
        when(tourMenus.signature(3131)).thenReturn(java.util.Optional.of("바지락칼국수"));
        var slots = new HashMap<LocalDate, List<PlannerPlaces.FoodSlot>>();
        var planned = places.addMeals(days.subList(0, 1), candidates, context(Tier.LOW, List.of(), Set.of()), new HashMap<>(), slots);
        var items = places.describe(planned, candidates, slots, 2).get(0).items();
        var known = items.get(1);
        assertEquals("GOOD_PRICE", known.price().source());
        assertEquals(6_000, known.price().perPerson());
        assertEquals(12_000L, known.estimatedCost());
        var average = items.get(2);
        assertEquals("AVERAGE", average.price().source());
        assertEquals("바지락칼국수", average.signatureMenu());
        assertEquals(9_071, average.price().perPerson());
    }

    @Test
    void doesNotRepeatMenuDuringTrip() {
        var stop = new Item(1, "해운대해수욕장", 1, 0L);
        var trip = List.of(new Day(date, List.of(stop)), new Day(date.plusDays(1), List.of(stop)));
        var slots = new HashMap<LocalDate, List<PlannerPlaces.FoodSlot>>();
        var result = places.addMeals(trip, candidates, context(Tier.LOW, List.of(), Set.of()), new HashMap<>(), slots);
        var meals = result.stream().flatMap(day -> day.items().stream()).filter(item -> "MEAL".equals(item.kind())).map(Item::attractionId).toList();
        // 두 번째 끼니는 더 가까운 국밥집 대신 밀면이고, 예산을 크게 넘는 한우는 마지막에만 나온다.
        assertEquals(List.of(14L, 15L, 11L, 10L), meals);
        var lunch = slots.get(date).get(0);
        assertEquals("LUNCH", lunch.slot());
        assertEquals(14L, lunch.selectedAttractionId());
        assertEquals(List.of(1, 2, 3, 4), lunch.places().stream().map(PlannerFood.Ranked::rank).toList());
        assertEquals(3, lunch.places().stream().limit(3).map(PlannerFood.Ranked::menu).distinct().count());
    }

    @Test
    void mergesKakaoDetailsAndKeepsUnregisteredPlacesOutOfPlan() {
        when(kakao.nearby(eq(KakaoPlaces.Group.RESTAURANT), anyDouble(), anyDouble(), anyInt())).thenReturn(List.of(
                new KakaoPlaces.Place("1", "카카오에만있는국밥", "음식점 > 한식 > 국밥", "", "", "https://place", 35.159, 129.160),
                new KakaoPlaces.Place("2", "원조밀면 본점", "음식점 > 한식 > 냉면", "부산", "051", "https://place/2", 35.159, 129.160)));
        var slots = new HashMap<LocalDate, List<PlannerPlaces.FoodSlot>>();
        places.addMeals(days, candidates, context(Tier.LOW, List.of(), Set.of()), new HashMap<>(), slots);
        var lunch = slots.get(date).get(0).places();
        assertEquals(15L, lunch.get(0).attractionId());
        assertEquals("https://place/2", lunch.get(0).placeUrl());
        assertTrue(lunch.stream().anyMatch(item -> item.attractionId() == null && !item.selected()));
    }

    @Test
    void showsRankingWithoutForcingDistantCafeIntoPlan() {
        when(attractions.nearby(anyDouble(), anyDouble(), anyInt(), eq(39L), eq(0), eq(100))).thenReturn(new NearbyPage(
                List.of(food(12, "먼카페", 3_900)), 0, 100, 1, 1, false));
        when(kakao.nearby(eq(KakaoPlaces.Group.CAFE), anyDouble(), anyDouble(), anyInt())).thenReturn(List.of(
                new KakaoPlaces.Place("1", "바로앞", "음식점 > 카페", "", "", "https://place", 35.159, 129.160)));
        var slots = new HashMap<LocalDate, List<PlannerPlaces.FoodSlot>>();
        var day = places.addMeals(days, candidates, context(Tier.LOW, List.of(), Set.of()), new HashMap<>(), slots).get(0);
        assertEquals(1, day.items().size());
        assertEquals(null, slots.get(date).get(0).selectedAttractionId());
        assertEquals("바로앞", slots.get(date).get(0).places().get(0).name());
    }

    @Test
    void prefersBookmarkedRestaurantAndExcludesRejectedOne() {
        assertEquals(10L, first(Tier.LOW, List.of(place(10, "해운대 한우집", 39, null)), Set.of()).items().get(1).attractionId());
        assertEquals(11L, first(Tier.LOW, List.of(), Set.of(14L)).items().get(1).attractionId());
    }

    @Test
    void putsBookmarkedLodgingFirstAndPushesOverBudgetLast() {
        when(recommendations.recommend(anyLong(), anyLong(), eq(32), anyInt())).thenReturn(List.of(
                place(20, "비싼호텔", 32, 1), place(21, "적당한호텔", 32, 2), place(22, "찜한호텔", 32, 3)));
        for (long id : List.of(20L, 21L, 22L)) when(catalog.findDetail(id, null)).thenReturn(new AttractionCatalogMapper.DetailRow(
                id, "", 26, "", 32, "", null, null, LATITUDE, LONGITUDE, null, null, null, "UNKNOWN", false, id));
        when(prices.perNight(anyLong(), anyInt())).thenReturn(OptionalLong.empty());
        when(prices.perNight(20, 2)).thenReturn(OptionalLong.of(400_000));
        when(prices.perNight(21, 2)).thenReturn(OptionalLong.of(90_000));
        var result = places.lodgings(1, 26, days, candidates, 8_000, context(Tier.MID, List.of(place(22, "찜한호텔", 32, 3)), Set.of()), null);
        assertEquals(List.of(22L, 21L, 20L), result.stream().map(PlannerPlaces.Lodging::attractionId).toList());
        assertEquals("ESTIMATED", result.get(0).priceSource());
        assertEquals("TOUR_API", result.get(1).priceSource());
        assertTrue(result.get(2).overBudget());
        assertEquals(List.of(), places.lodgings(1, 26, days.subList(0, 1), candidates, 8_000, context(Tier.MID, List.of(), Set.of()), null));
    }

    @Test
    void splitsStaysWhenRouteMovesFarAway() {
        var far = new Candidate(2, "안동 하회마을", 12, new BigDecimal("36.539"), new BigDecimal("128.518"), 1, 2, 0, 0, "OUTDOOR");
        var route = List.of(days.get(0), new Day(date.plusDays(1), List.of(new Item(1, "", 1, 0L))),
                new Day(date.plusDays(2), List.of(new Item(2, "", 1, 0L))), new Day(date.plusDays(3), List.of()));
        assertEquals(List.of(2, 1), PlannerPlaces.stays(route, List.of(candidates.get(0), far)).stream().map(PlannerPlaces.Stay::nights).toList());
    }

    private static PlannerPlaces.Context context(Tier tier, List<Recommendation> bookmarks, Set<Long> excluded) {
        return new PlannerPlaces.Context(bookmarks, List.of(), tier, 2, null, excluded);
    }

    private static NearbyAttraction food(long id, String name, double distance) {
        return new NearbyAttraction(id, name, LATITUDE, LONGITUDE, distance, true);
    }

    private static Recommendation place(long id, String name, int type, Integer rank) {
        return new Recommendation(id, name, type, null, LATITUDE, LONGITUDE, 0, "", rank, null, "UNKNOWN");
    }
}
