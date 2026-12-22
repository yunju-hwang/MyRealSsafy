package com.ssafy.myrealssafy.ai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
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
    private final AttractionRecommendationService recommendations = mock(AttractionRecommendationService.class);
    private final AttractionCatalogMapper catalog = mock(AttractionCatalogMapper.class);
    private final TourLodgingPrice prices = mock(TourLodgingPrice.class);
    private final PlannerPlaces places = new PlannerPlaces(attractions, recommendations, catalog, mock(MemberPreferenceService.class), prices);
    private final List<Candidate> candidates = List.of(new Candidate(1, "해운대해수욕장", 12, LATITUDE, LONGITUDE, 1, 1, 0, 0, "OUTDOOR"));
    private final List<Day> days = List.of(new Day(date, List.of(new Item(1, "해운대해수욕장", 1, 0L))), new Day(date.plusDays(1), List.of()));

    @BeforeEach
    void nearby() {
        when(attractions.nearby(anyDouble(), anyDouble(), anyInt(), eq(39L), eq(0), eq(100))).thenReturn(new NearbyPage(
                List.of(food(10, "해운대 한우집", 50), food(11, "돼지국밥", 300), food(12, "바다카페", 100), food(13, "포차", 10)), 0, 100, 4, 1, false));
    }

    @Test
    void choosesMealForBudgetTierAndMarksPriceAsEstimate() {
        var low = places.addMeals(days, candidates, context(Tier.LOW, List.of(), Set.of()), new HashMap<>()).get(0);
        assertEquals(List.of(1L, 11L, 12L), low.items().stream().map(Item::attractionId).toList());
        assertEquals(List.of("ATTRACTION", "MEAL", "CAFE"), low.items().stream().map(Item::kind).toList());
        assertEquals("ESTIMATED", PlannerPlaces.describe(List.of(low), candidates).get(0).items().get(1).price().source());
        var high = places.addMeals(days, candidates, context(Tier.HIGH, List.of(), Set.of()), new HashMap<>()).get(0);
        assertEquals(10L, high.items().get(1).attractionId());
    }

    @Test
    void prefersBookmarkedRestaurantAndExcludesRejectedOne() {
        var saved = place(10, "해운대 한우집", 39, null);
        assertEquals(10L, places.addMeals(days, candidates, context(Tier.LOW, List.of(saved), Set.of()), new HashMap<>())
                .get(0).items().get(1).attractionId());
        assertEquals(10L, places.addMeals(days, candidates, context(Tier.LOW, List.of(), Set.of(11L)), new HashMap<>())
                .get(0).items().get(1).attractionId());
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
        var result = places.lodgings(1, 26, days, candidates, 8_000, context(Tier.MID, List.of(place(22, "찜한호텔", 32, 3)), Set.of()));
        assertEquals(List.of(22L, 21L, 20L), result.stream().map(PlannerPlaces.Lodging::attractionId).toList());
        assertEquals("ESTIMATED", result.get(0).priceSource());
        assertEquals("TOUR_API", result.get(1).priceSource());
        assertTrue(result.get(2).overBudget());
        assertEquals(List.of(), places.lodgings(1, 26, days.subList(0, 1), candidates, 8_000, context(Tier.MID, List.of(), Set.of())));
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
