package com.ssafy.myrealssafy.transport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.member.dto.TravelPreference;
import com.ssafy.myrealssafy.member.service.MemberPreferenceService;
import com.ssafy.myrealssafy.transport.KtxTimetable.Station;
import com.ssafy.myrealssafy.transport.KtxTimetable.TimeMode;
import com.ssafy.myrealssafy.transport.TransportRecommender.Mode;
import com.ssafy.myrealssafy.transport.TransportRecommender.Place;
import com.ssafy.myrealssafy.transport.TransportRecommender.Request;
import com.ssafy.myrealssafy.transport.TransportRecommender.Status;
import com.ssafy.myrealssafy.transport.TransportRecommender.Tag;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class TransportRecommenderTest {
    private static final Place SEOUL = new Place(37.5547, 126.9707);
    private static final Place BUSAN = new Place(35.1151, 129.0414);
    private final LocalDate day = LocalDate.now(ZoneId.of("Asia/Seoul")).plusDays(1);
    private final KtxTimetable trains = mock(KtxTimetable.class);
    private final BusTimetable buses = mock(BusTimetable.class);
    private final CityBusRoutes cityBuses = mock(CityBusRoutes.class);
    private final MemberPreferenceService preferences = mock(MemberPreferenceService.class);
    private final TransportRecommender recommender = new TransportRecommender(trains, buses, cityBuses, mock(FlightTimetable.class), preferences);

    @BeforeEach
    void timetable() {
        when(cityBuses.findDirect(anyDouble(), anyDouble(), anyDouble(), anyDouble())).thenReturn(Optional.empty());
        when(trains.trains(Station.SEOUL, Station.BUSAN, day)).thenReturn(List.of(
                train("KTX", "00011", 9, 0, 11, 40, 59_800), train("무궁화호", "01201", 9, 10, 14, 40, 28_600)));
        when(buses.schedule(eq(BusTimetable.Type.EXPRESS), eq("NAEK010"), eq("NAEK703"), eq(day))).thenReturn(List.of(
                bus(day, 32_000L)));
    }

    @Test
    void savedFrugalPreferencePutsCheapServiceFirstAndSplurgePutsFastServiceFirst() {
        when(preferences.get(1)).thenReturn(List.of(new TravelPreference("SPENDING_STYLE", "FRUGAL")));
        when(preferences.get(2)).thenReturn(List.of(new TravelPreference("SPENDING_STYLE", "SPLURGE")));
        var frugal = recommender.recommend(1, request(day, null, List.of()));
        var fast = recommender.recommend(2, request(day, null, List.of()));

        assertEquals(TransportStyle.CHEAPEST, frugal.style());
        assertEquals("SAVED_PREFERENCES", frugal.styleSource());
        assertEquals("무궁화호", frugal.options().get(0).grade());
        assertEquals(List.of(Tag.RECOMMENDED, Tag.CHEAPEST), frugal.options().get(0).tags());
        assertEquals("KTX", fast.options().get(0).grade());
        assertEquals(List.of(Tag.RECOMMENDED, Tag.FASTEST), fast.options().get(0).tags());
        assertTrue(fast.options().stream().anyMatch(option -> option.mode() == Mode.EXPRESS_BUS));
        assertEquals("00011", fast.options().get(0).planSelection().ktx().get("trainNumber"));
        assertEquals(fast.options().get(0).farePerPerson() * 2, fast.options().get(0).groupFare());
    }

    @Test
    void requestStyleAndThemesOverrideSavedPreference() {
        when(preferences.get(anyLong())).thenReturn(List.of(new TravelPreference("SPENDING_STYLE", "FRUGAL")));
        assertEquals(TransportStyle.FASTEST, recommender.recommend(1, request(day, TransportStyle.FASTEST, List.of("짠돌이"))).style());
        assertEquals(TransportStyle.FASTEST, recommender.recommend(1, request(day, null, List.of("시간 절약"))).style());
        assertEquals(TransportStyle.CHEAPEST, recommender.recommend(1, request(day, null, List.of("맛집", "짠돌이"))).style());
        assertEquals("SAVED_PREFERENCES", recommender.recommend(1, request(day, null, List.of("맛집"))).styleSource());
    }

    @Test
    void missingBusApprovalDoesNotHideTrains() {
        when(buses.schedule(any(), any(), any(), any())).thenThrow(
                new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "BUS_API_NOT_APPROVED", "승인 필요"));
        var result = recommender.recommend(1, request(day, null, List.of()));
        assertEquals(2, result.options().size());
        assertTrue(result.sources().stream().filter(source -> source.mode() == Mode.EXPRESS_BUS)
                .allMatch(source -> source.status() == Status.NOT_CONFIGURED));
    }

    @Test
    void unpublishedBusDateUsesTomorrowOnlyAsUnselectableReference() {
        var later = day.plusDays(10);
        var result = recommender.recommend(1, request(later, null, List.of()));
        var option = result.options().get(0);
        assertEquals(Mode.EXPRESS_BUS, option.mode());
        assertEquals(later.atTime(9, 30), option.departureAt());
        assertTrue(option.reference());
        assertNull(option.planSelection());
        assertTrue(result.sources().stream().anyMatch(source -> source.status() == Status.REFERENCE));
    }

    @Test
    void arrivalDeadlineIncludesTransferFromStation() {
        var request = new Request(SEOUL, new Place(35.1587, 129.1604), day, LocalTime.of(12, 0), TimeMode.ARRIVE_BY, 1, null, List.of());
        // 11:40 도착 KTX는 역에서 해운대까지 이동하면 12시를 넘긴다.
        assertTrue(recommender.recommend(1, request).options().isEmpty());
    }

    @Test
    void unknownFareIsNotTreatedAsFree() {
        when(buses.schedule(eq(BusTimetable.Type.EXPRESS), eq("NAEK010"), eq("NAEK703"), eq(day))).thenReturn(List.of(bus(day, null)));
        var result = recommender.recommend(1, request(day, TransportStyle.CHEAPEST, List.of()));
        assertEquals("무궁화호", result.options().get(0).grade());
        assertNull(result.options().stream().filter(option -> option.mode() == Mode.EXPRESS_BUS).findFirst().orElseThrow().farePerPerson());
    }

    @Test
    void shortTripUsesDirectCityBus() {
        var direct = new CityBusRoutes.Direct("1003", "급행버스", "부산역", "해운대", 20, 14_000, 5, 47, 60);
        when(cityBuses.findDirect(anyDouble(), anyDouble(), anyDouble(), anyDouble())).thenReturn(Optional.of(direct));
        var result = recommender.recommend(1, new Request(BUSAN, new Place(35.1587, 129.1604), day, LocalTime.of(9, 0),
                TimeMode.DEPART_AFTER, null, null, null));
        assertEquals(1, result.options().size());
        assertEquals(Mode.CITY_BUS, result.options().get(0).mode());
        assertNotNull(result.options().get(0).cityBus());
        assertEquals(day.atTime(10, 0), result.options().get(0).reachAt());
    }

    private Request request(LocalDate date, TransportStyle style, List<String> themes) {
        return new Request(SEOUL, BUSAN, date, LocalTime.of(7, 0), TimeMode.DEPART_AFTER, 2, style, themes);
    }

    private KtxTimetable.Train train(String grade, String number, int depHour, int depMinute, int arrHour, int arrMinute, long fare) {
        return new KtxTimetable.Train(number, grade, Station.SEOUL, Station.BUSAN, day.atTime(depHour, depMinute),
                day.atTime(arrHour, arrMinute), fare, "TAGO");
    }

    private static BusTimetable.Trip bus(LocalDate date, Long fare) {
        return new BusTimetable.Trip(BusTimetable.Type.EXPRESS, "서울경부", "부산사상", "우등", date.atTime(9, 30), date.atTime(13, 50), fare);
    }
}
