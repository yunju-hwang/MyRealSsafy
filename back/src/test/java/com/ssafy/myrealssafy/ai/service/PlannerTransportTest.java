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
        assertEquals(Status.OVER_BUDGET, status(SEOUL, BUSAN, new BigDecimal("100000"), 0));
        assertEquals(Status.OVER_BUDGET, status(SEOUL, BUSAN, new BigDecimal("100000"), 100_000));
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
