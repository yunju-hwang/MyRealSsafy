package com.ssafy.myrealssafy.ai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.math.BigDecimal;
import org.junit.jupiter.api.Test;

class PlannerCostTest {
    @Test
    void reservesFoodTransportAndLodgingBeforeAllocatingDailyActivities() {
        var limit = PlannerCost.limit(2, 2, "도보", BigDecimal.valueOf(130_000));
        assertEquals(10_000L, limit.dailyActivityLimit());
        assertTrue(limit.permits(10_000));
        assertFalse(limit.permits(10_001));
        assertEquals(110_000L, limit.meals() + limit.transport() + limit.lodging());
    }

    @Test
    void rejectsBudgetBelowTripBaselineAndScalesActivitiesByTravelers() {
        assertEquals("AI_BUDGET_INSUFFICIENT", assertThrows(ApiException.class,
                () -> PlannerCost.limit(2, 2, "도보", BigDecimal.valueOf(100_000))).code());
        assertEquals(14_000L, PlannerCost.stop("식당", 39, 2));
        assertEquals(0L, PlannerCost.stop("해운대해수욕장", 12, 2));
    }
}
