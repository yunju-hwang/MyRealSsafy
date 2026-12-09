package com.ssafy.myrealssafy.visit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper;
import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class VisitServiceTests {
    private final VisitMapper mapper = mock(VisitMapper.class);
    private final TravelPlanMapper plans = mock(TravelPlanMapper.class);
    private final VisitService service = new VisitService(mapper, plans, new JsonMapper(), mock(com.ssafy.myrealssafy.notification.NotificationMapper.class));

    @Test
    void previewsRewardForFirstVisitAndShowsCandidateWithoutEligibilityOnRepeatVisit() {
        when(mapper.findAttraction(101)).thenReturn(new VisitMapper.Attraction(BigDecimal.ZERO, BigDecimal.ZERO, 12));
        when(mapper.hasVisit(7, 101)).thenReturn(false, true);
        when(mapper.previewReward(101, 12)).thenReturn(new VisitMapper.RewardRule(2, 3, "조개", "/shell.png", 1, 1, true));

        var first = service.rewardPreview(7, 101);
        assertTrue(first.firstVisit());
        assertTrue(first.rewardAvailable());
        assertEquals(3, first.reward().objectId());

        var repeat = service.rewardPreview(7, 101);
        assertFalse(repeat.firstVisit());
        assertFalse(repeat.rewardAvailable());
        assertEquals(first.reward(), repeat.reward());
    }

    @Test
    void previewsFirstVisitWithoutARewardRule() {
        when(mapper.findAttraction(101)).thenReturn(new VisitMapper.Attraction(BigDecimal.ZERO, BigDecimal.ZERO, 12));
        assertEquals(new VisitService.RewardPreview(101, true, false, null), service.rewardPreview(7, 101));
    }

    @Test
    void returnsNotFoundWhenAttractionCannotBeVisited() {
        assertThrows(ApiException.class, () -> service.rewardPreview(7, 101));
        verify(mapper, never()).hasVisit(7, 101);
    }

    @Test
    void countsRevisitsWithoutDuplicatingAttractionsOrRegions() {
        var now = Instant.parse("2026-12-09T00:00:00Z");
        var markers = List.of(
                new VisitService.MapMarker(1, "관광지 A", 3, "지역 A", BigDecimal.ZERO, BigDecimal.ZERO, 3, now),
                new VisitService.MapMarker(2, "관광지 B", 3, "지역 A", BigDecimal.ZERO, BigDecimal.ZERO, 1, now),
                new VisitService.MapMarker(3, "관광지 C", 8, "지역 B", BigDecimal.ZERO, BigDecimal.ZERO, 1, now));
        when(mapper.findMapMarkers(11)).thenReturn(markers);
        when(mapper.countOwnedObjects(11)).thenReturn(2L);

        var result = service.statistics(11);

        assertEquals(5, result.totalVisitCount());
        assertEquals(3, result.visitedAttractionCount());
        assertEquals(2, result.visitedRegionCount());
        assertEquals(2, result.acquiredObjectCount());
        assertEquals(List.of(new VisitService.RegionStatistics(3, "지역 A", 2),
                new VisitService.RegionStatistics(8, "지역 B", 1)), result.regions());
        assertEquals(markers, result.markers());
    }

    @Test
    void returnsEmptyMapWhenMemberHasNoVisits() {
        when(mapper.findMapMarkers(11)).thenReturn(List.of());
        assertEquals(new VisitService.Statistics(0, 0, 0, 0, List.of(), List.of()), service.statistics(11));
    }

    @Test
    void verifiesAccuracyAndTimeBoundaries() {
        Instant now = Instant.parse("2026-12-09T12:00:00Z");
        assertDoesNotThrow(() -> VisitService.validatePosition(request(now.minusSeconds(60), "100"), now));
        assertThrows(ApiException.class, () -> VisitService.validatePosition(request(now.minusSeconds(61), "100"), now));
        assertThrows(ApiException.class, () -> VisitService.validatePosition(request(now.plusNanos(1), "100"), now));
        assertThrows(ApiException.class, () -> VisitService.validatePosition(request(now, "100.01"), now));
    }

    @Test
    void grantsRewardAndReplaysSameResultWithoutUpdatingAgain() {
        var request = request(Instant.now(), "25.4");
        when(mapper.lockActiveMember(11)).thenReturn(11L);
        when(mapper.findAttraction(101)).thenReturn(new VisitMapper.Attraction(BigDecimal.valueOf(35), BigDecimal.valueOf(129), 12));
        when(mapper.lockPlanItem(401)).thenReturn(new VisitMapper.PlanItem(301, 11, 3, 101, "PLANNED"));
        when(mapper.markVisited(401)).thenReturn(1);
        when(plans.advanceVersion(301, 3)).thenReturn(1);
        when(plans.findItems(301)).thenReturn(java.util.List.of(item(401, "VISITED"),
                item(402, "PLANNED"), item(403, "SKIPPED")));
        when(mapper.findReward(101, 12)).thenReturn(new VisitMapper.RewardRule(6, 7, "조개", "/shell.png", 2, 2, true));
        var hash = new java.util.concurrent.atomic.AtomicReference<String>();
        when(mapper.insertVisit(any())).thenAnswer(call -> {
            VisitMapper.VisitInsert row = call.getArgument(0);
            row.id = 801L;
            hash.set(row.hash);
            return 1;
        });
        when(mapper.insertObject(any())).thenAnswer(call -> {
            VisitMapper.RewardInsert row = call.getArgument(0);
            row.memberObjectId = 901L;
            return 1;
        });
        when(mapper.insertReward(any())).thenAnswer(call -> {
            VisitMapper.RewardInsert row = call.getArgument(0);
            row.rewardHistoryId = 1001L;
            return 1;
        });
        var snapshot = new java.util.concurrent.atomic.AtomicReference<String>();
        when(mapper.saveSnapshot(eq(801L), anyString())).thenAnswer(call -> {
            snapshot.set(call.getArgument(1));
            return 1;
        });

        var created = service.verify(11, request);
        assertTrue(created.result().rewardGranted());
        assertEquals(4, created.result().planVersion());
        assertEquals(new com.ssafy.myrealssafy.plan.dto.TravelPlanView.Progress(1, 2, 50), created.result().progress());
        when(mapper.findRequest(11, request.requestKey())).thenReturn(new VisitMapper.ExistingVisit(hash.get(), snapshot.get()));
        var replay = service.verify(11, request);
        assertTrue(replay.replayed());
        assertEquals(created.result().reward(), replay.result().reward());
        assertEquals(created.result().progress(), replay.result().progress());
        verify(plans).findItems(301);
        var changed = request(request.measuredAt(), "25.5");
        assertThrows(ApiException.class, () -> service.verify(11, changed));
        verify(mapper).insertVisit(any());
        verify(mapper).insertReward(any());
        verify(plans).advanceVersion(301, 3);
    }

    @Test
    void rejectsOutOfRangeBeforeWritingAnyVisit() {
        when(mapper.lockActiveMember(11)).thenReturn(11L);
        when(mapper.findAttraction(101)).thenReturn(new VisitMapper.Attraction(
                new BigDecimal("35.01"), BigDecimal.valueOf(129), 12));
        assertThrows(ApiException.class, () -> service.verify(11, request(Instant.now(), "25.4")));
        verify(mapper, never()).insertVisit(any());
        verify(mapper, never()).insertReward(any());
    }

    @Test
    void filtersHistoryByKoreanDateAndMapsReward() {
        var date = java.time.LocalDate.of(2026, 12, 9);
        var filter = new VisitMapper.HistoryFilter(26L, 101L,
                Instant.parse("2026-12-08T15:00:00Z"), Instant.parse("2026-12-09T15:00:00Z"));
        var row = new VisitMapper.HistoryRow(801, 101, "해운대", 26, "부산", null,
                BigDecimal.TEN, BigDecimal.TEN, Instant.parse("2026-12-09T01:00:00Z"),
                true, 1001L, 901L, 7L, "조개", "/shell.png", 2, 2);
        when(mapper.countHistory(11, filter)).thenReturn(1L);
        when(mapper.listHistory(11, filter, true, 20, 0)).thenReturn(java.util.List.of(row));
        when(mapper.findOwnedHistory(11, 801)).thenReturn(row);
        var list = service.history(11, 26L, 101L, date, date, 0, 20, "visitedAt,desc");
        assertEquals(1, list.totalElements());
        assertEquals(901L, list.content().get(0).reward().memberObjectId());
        assertTrue(service.detail(11, 801).firstVisit());
        assertThrows(ApiException.class, () -> service.detail(12, 801));
        assertThrows(ApiException.class, () -> service.history(11, null, null, date, date.minusDays(1), 0, 20, "visitedAt,desc"));
    }

    private static com.ssafy.myrealssafy.plan.dto.TravelPlanView.Item item(long id, String status) {
        return new com.ssafy.myrealssafy.plan.dto.TravelPlanView.Item(
                id, 1, id, "관광지", "OUTDOOR", 1, null, null, null, null, null, status);
    }

    private static VisitRequest request(Instant measuredAt, String accuracy) {
        return new VisitRequest(101L, 401L, BigDecimal.valueOf(35), BigDecimal.valueOf(129),
                new BigDecimal(accuracy), measuredAt, "visit-key-101");
    }
}
