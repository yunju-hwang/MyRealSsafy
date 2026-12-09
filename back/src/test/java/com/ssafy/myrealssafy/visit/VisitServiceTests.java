package com.ssafy.myrealssafy.visit;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class VisitServiceTests {
    private final VisitMapper mapper = mock(VisitMapper.class);
    private final TravelPlanMapper plans = mock(TravelPlanMapper.class);
    private final VisitService service = new VisitService(mapper, plans, new JsonMapper());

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
        when(mapper.findRequest(11, request.requestKey())).thenReturn(new VisitMapper.ExistingVisit(hash.get(), snapshot.get()));
        var replay = service.verify(11, request);
        assertTrue(replay.replayed());
        assertEquals(created.result().reward(), replay.result().reward());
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

    private static VisitRequest request(Instant measuredAt, String accuracy) {
        return new VisitRequest(101L, 401L, BigDecimal.valueOf(35), BigDecimal.valueOf(129),
                new BigDecimal(accuracy), measuredAt, "visit-key-101");
    }
}
