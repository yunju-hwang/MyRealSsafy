package com.ssafy.myrealssafy.ai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyDouble;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ssafy.myrealssafy.ai.service.PlannerTransport.Status;
import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.transport.KtxTimetable.Station;
import com.ssafy.myrealssafy.transport.KtxTimetable.Train;
import com.ssafy.myrealssafy.transport.TransportRecommender;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import java.util.Optional;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class PlannerTransportTest {
    private static final PlannerWeather.Point SEOUL = point("37.5547", "126.9707");
    private static final PlannerWeather.Point BUSAN = point("35.1151", "129.0414");
    private final LocalDate date = LocalDate.of(2030, 1, 12);
    private final TransportRecommender recommender = mock(TransportRecommender.class);
    private final PlannerTransport transport = new PlannerTransport(recommender);
    private final Optional<TransportRecommender.KtxPick> pick = Optional.of(new TransportRecommender.KtxPick(new Train("00011", "KTX",
            Station.SEOUL, Station.BUSAN, date.atTime(9, 0), date.atTime(11, 40), 59_800L, "TAGO"), date.atTime(8, 40), date.atTime(12, 10), 210));

    @Test
    void appliesKtxOnlyWithinBudgetAndTriesNextDestination() {
        when(recommender.pickKtx(anyLong(), anyDouble(), anyDouble(), anyDouble(), anyDouble(), any(), any(), any(), any()))
                .thenReturn(Optional.empty(), pick);
        var chosen = transport.choose(1, SEOUL, List.of(point("38.1", "128.4"), BUSAN), date, null, List.of(), 1, null, 0);
        assertEquals(Status.APPLIED, chosen.info().status());
        assertEquals("00011", chosen.train().trainNumber());
    }

    @Test
    void explainsWhyKtxWasNotApplied() {
        when(recommender.pickKtx(anyLong(), anyDouble(), anyDouble(), anyDouble(), anyDouble(), any(), any(), any(), eq(50_000L)))
                .thenReturn(Optional.empty());
        when(recommender.pickKtx(anyLong(), anyDouble(), anyDouble(), anyDouble(), anyDouble(), any(), any(), any(), isNull())).thenReturn(pick);
        when(recommender.pickTrain(anyLong(), anyDouble(), anyDouble(), anyDouble(), anyDouble(), any(), any(), any(), isNull(), eq(false))).thenReturn(pick);
        // 예산에 맞는 편이 없어도 교통비를 빼놓지 않고 가장 저렴한 편을 넣는다.
        assertEquals(Status.APPLIED, status(SEOUL, BUSAN, new BigDecimal("100000"), 0));
        assertEquals(Status.APPLIED, status(SEOUL, BUSAN, new BigDecimal("100000"), 100_000));
        assertEquals(Status.ORIGIN_REQUIRED, status(null, BUSAN, null, 0));
        assertEquals(Status.NOT_NEEDED, status(BUSAN, point("35.159", "129.160"), null, 0));
    }

    @Test
    void roundTripSplitsBudgetAndFallsBackToCheaperTrain() {
        var slow = Optional.of(new TransportRecommender.KtxPick(new Train("01201", "무궁화호", Station.SEOUL, Station.BUSAN, date.atTime(9, 0),
                date.atTime(14, 30), 28_600L, "TAGO"), date.atTime(8, 40), date.atTime(15, 0), 380));
        when(recommender.pickKtx(anyLong(), anyDouble(), anyDouble(), anyDouble(), anyDouble(), any(), any(), any(), isNull())).thenReturn(pick);
        when(recommender.pickTrain(anyLong(), anyDouble(), anyDouble(), anyDouble(), anyDouble(), any(), any(), any(), eq(35_000L), eq(false)))
                .thenReturn(slow);
        var chosen = transport.choose(1, SEOUL, List.of(BUSAN), date, null, List.of(), 1, new BigDecimal("100000"), 0, true);
        assertEquals("무궁화호", chosen.train().grade());
        var back = transport.chooseReturn(1, BUSAN, SEOUL, date, java.time.LocalTime.of(17, 0), List.of(), 1_000L);
        assertNull(back.train());
        assertEquals(Status.NO_MATCH, back.info().status());
    }

    @Test
    void choosesBusWhenNoKtxOrWhenFrugalTravelerArrivesEarlyEnough() {
        when(recommender.pickBus(anyLong(), anyDouble(), anyDouble(), anyDouble(), anyDouble(), any(), any(), any(), any())).thenReturn(bus(12));
        var noTrain = transport.choose(1, SEOUL, List.of(BUSAN), date, null, List.of(), 1, null, 0);
        assertEquals("부산사상", noTrain.bus().destinationName());
        when(recommender.pickKtx(anyLong(), anyDouble(), anyDouble(), anyDouble(), anyDouble(), any(), any(), any(), any())).thenReturn(pick);
        assertNull(transport.choose(1, SEOUL, List.of(BUSAN), date, null, List.of(), 1, null, 0).bus());
        when(recommender.frugal(anyLong(), any())).thenReturn(true);
        assertEquals(30_000L, transport.choose(1, SEOUL, List.of(BUSAN), date, null, List.of("짠돌이"), 1, null, 0).bus().adultFare());
        // 오후 늦게 도착하는 버스는 저렴해도 첫날 관광 시간을 빼앗으므로 고르지 않는다.
        when(recommender.pickBus(anyLong(), anyDouble(), anyDouble(), anyDouble(), anyDouble(), any(), any(), any(), any())).thenReturn(bus(15));
        assertEquals("00011", transport.choose(1, SEOUL, List.of(BUSAN), date, null, List.of("짠돌이"), 1, null, 0).train().trainNumber());
    }

    @Test
    void jejuUsesFlightAndIncludesAirfareInRequiredBudget() {
        var jeju = List.of(point("33.45", "126.55"));
        assertEquals(Status.NO_MATCH, transport.choose(1, SEOUL, jeju, date, null, List.of(), 1, null, 0).info().status());
        var flight = new com.ssafy.myrealssafy.transport.FlightTimetable.Flight("에어부산", "BX8651", com.ssafy.myrealssafy.transport.FlightTimetable.Airport.GIMPO,
                com.ssafy.myrealssafy.transport.FlightTimetable.Airport.JEJU, date.atTime(10, 0), date.atTime(11, 10), 60_000L);
        var found = Optional.of(new TransportRecommender.FlightPick(flight, date.atTime(8, 0), date.atTime(12, 0), 240));
        when(recommender.pickFlight(anyLong(), anyDouble(), anyDouble(), anyDouble(), anyDouble(), any(), any(), any(), isNull())).thenReturn(found);
        when(recommender.pickFlight(anyLong(), anyDouble(), anyDouble(), anyDouble(), anyDouble(), any(), any(), any(), eq(100_000L))).thenReturn(found);
        // 예산 40만 원에서 현지 비용 20만 원을 빼면 왕복으로 1인 편도 10만 원까지 쓸 수 있다.
        assertEquals("BX8651", transport.choose(1, SEOUL, jeju, date, null, List.of(), 1, new BigDecimal("400000"), 200_000, true).flight().flightNumber());
        var tight = transport.choose(1, SEOUL, jeju, date, null, List.of(), 1, new BigDecimal("210000"), 200_000, true);
        assertEquals("BX8651", tight.flight().flightNumber());
        assertTrue(tight.info().message().contains("예산이 빠듯해"));
    }

    private Optional<TransportRecommender.BusPick> bus(int arrivalHour) {
        var ride = new com.ssafy.myrealssafy.transport.BusTimetable.Ride(com.ssafy.myrealssafy.transport.BusTimetable.Type.EXPRESS, "NAEK010", "NAEK703",
                "서울경부", "부산사상", "고속", date.atTime(8, 0), date.atTime(arrivalHour, 0), 30_000L, "26", 35.16, 128.98, true);
        return Optional.of(new TransportRecommender.BusPick(ride, date.atTime(7, 30), date.atTime(arrivalHour, 40), 300));
    }

    @Test
    void timetableFailureNeverBlocksPlanning() {
        when(recommender.pickKtx(anyLong(), anyDouble(), anyDouble(), anyDouble(), anyDouble(), any(), any(), any(), any()))
                .thenThrow(new ApiException(HttpStatus.BAD_GATEWAY, "KTX_TIMETABLE_UNAVAILABLE", ""));
        var chosen = transport.choose(1, SEOUL, List.of(BUSAN), date, null, List.of(), 1, null, 0);
        assertNull(chosen.train());
        assertEquals(Status.UNAVAILABLE, chosen.info().status());
        assertTrue(PlannerTransport.transit("PUBLIC_TRANSPORT") && PlannerTransport.transit("대중교통"));
        assertTrue(!PlannerTransport.transit("CAR") && !PlannerTransport.transit(null));
    }

    private Status status(PlannerWeather.Point from, PlannerWeather.Point to, BigDecimal budget, long minimum) {
        return transport.choose(1, from, List.of(to), date, null, List.of(), 1, budget, minimum).info().status();
    }

    private static PlannerWeather.Point point(String latitude, String longitude) {
        return new PlannerWeather.Point(new BigDecimal(latitude), new BigDecimal(longitude));
    }
}
