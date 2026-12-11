package com.ssafy.myrealssafy;

import com.ssafy.myrealssafy.plan.dto.PlanCreateRequest;
import com.ssafy.myrealssafy.plan.dto.PlanPatchRequest;
import com.ssafy.myrealssafy.plan.dto.PlanStatusRequest;
import com.ssafy.myrealssafy.plan.dto.PlanVisibilityRequest;
import com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status;
import com.ssafy.myrealssafy.plan.dto.PlanItemCreateRequest;
import com.ssafy.myrealssafy.plan.dto.PlanItemOrderRequest;
import com.ssafy.myrealssafy.plan.service.TravelPlanService;
import com.ssafy.myrealssafy.plan.service.TravelRouteService;
import com.ssafy.myrealssafy.plan.service.TravelExpenseService;
import com.ssafy.myrealssafy.plan.dto.ExpenseWriteRequest;
import com.ssafy.myrealssafy.plan.dto.RouteOptimizationRequest;
import java.time.LocalDate;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_TESTS", matches = "true")
@Transactional
class TravelPlanMySqlIntegrationTests {
    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private TravelPlanService plans;

    @Autowired
    private TravelRouteService routes;

    @Autowired
    private TravelExpenseService expenses;

    @Autowired
    private tools.jackson.databind.json.JsonMapper json;

    @Test
    void persistsDraftWithRepresentativeRegionAndInclusiveDates() {
        String code = "plan-test-" + UUID.randomUUID().toString().substring(0, 12);
        jdbc.update("INSERT INTO members (email, nickname) VALUES (?, ?)", code + "@example.com", code);
        long memberId = jdbc.queryForObject("SELECT member_id FROM members WHERE nickname = ?", Long.class, code);
        jdbc.update("INSERT INTO regions (region_code, region_name, region_level) VALUES (?, ?, 1)", code, code);
        long regionId = jdbc.queryForObject("SELECT region_id FROM regions WHERE region_code = ?", Long.class, code);
        var start = LocalDate.of(2026, 12, 20);

        var created = plans.create(memberId, new PlanCreateRequest(
                "여행 계획", regionId, start, start.plusDays(2), 2, null, null, null, null));

        var listed = plans.list(memberId, com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status.DRAFT, 0, 20, "startDate,desc");
        assertEquals(created.planId(), listed.content().get(0).planId());
        assertEquals(code, listed.content().get(0).authorNickname());
        var detail = plans.detail(memberId, created.planId());
        assertEquals(code, detail.authorNickname());
        assertEquals(3, detail.days().size());
        assertEquals(start, detail.days().get(0).travelDate());
        assertEquals(0, detail.expenseTotals().actualTotal().signum());

        assertEquals(regionId, jdbc.queryForObject("SELECT region_id FROM travel_plans WHERE plan_id = ?",
                Long.class, created.planId()));
        assertEquals("DRAFT", jdbc.queryForObject("SELECT status FROM travel_plans WHERE plan_id = ?",
                String.class, created.planId()));
        assertEquals(java.util.List.of(start, start.plusDays(1), start.plusDays(2)), jdbc.query(
                "SELECT travel_date FROM travel_days WHERE plan_id = ? ORDER BY day_number",
                (rs, row) -> rs.getObject("travel_date", LocalDate.class), created.planId()));

        long retainedDayId = detail.days().get(1).dayId();
        int typeId = java.util.concurrent.ThreadLocalRandom.current().nextInt(10000, Integer.MAX_VALUE);
        jdbc.update("INSERT INTO attraction_types (type_id, type_name) VALUES (?, ?)", typeId, code);
        long contentId = java.util.concurrent.ThreadLocalRandom.current().nextLong(1_000_000_000L, Long.MAX_VALUE);
        jdbc.update("INSERT INTO attractions (content_id, region_id, type_id, title, latitude, longitude) "
                + "VALUES (?, ?, ?, ?, 35.16, 129.16)", contentId, regionId, typeId, code);
        long attractionId = jdbc.queryForObject("SELECT attraction_id FROM attractions WHERE content_id = ?", Long.class, contentId);

        var firstItem = plans.addItem(memberId, created.planId(), retainedDayId,
                new PlanItemCreateRequest(attractionId, 1, null, null, null, null, null, 0));
        var insertedFirst = plans.addItem(memberId, created.planId(), retainedDayId,
                new PlanItemCreateRequest(attractionId, 1, null, null, null, null, null, firstItem.version()));
        var orderedItems = plans.detail(memberId, created.planId()).days().get(1).items();
        assertEquals(insertedFirst.itemId(), orderedItems.get(0).itemId());
        assertEquals(firstItem.itemId(), orderedItems.get(1).itemId());
        var order = new PlanItemOrderRequest(insertedFirst.version(), java.util.List.of(
                new PlanItemOrderRequest.DayOrder(retainedDayId, java.util.List.of(firstItem.itemId(), insertedFirst.itemId()))));
        var reordered = plans.reorderItems(memberId, created.planId(), order);
        assertEquals(insertedFirst.version() + 1, reordered.version());
        assertEquals(firstItem.itemId(), plans.detail(memberId, created.planId()).days().get(1).items().get(0).itemId());

        var route = routes.route(memberId, created.planId(), retainedDayId);
        assertEquals(firstItem.itemId(), route.stops().get(0).itemId());
        var preview = routes.optimize(memberId, created.planId(),
                new RouteOptimizationRequest(retainedDayId, "WALK", reordered.version()));
        assertEquals(java.util.List.of(firstItem.itemId(), insertedFirst.itemId()), preview.optimizedOrder());
        assertEquals(reordered.version(), plans.detail(memberId, created.planId()).version());

        var expense = expenses.create(memberId, created.planId(), new ExpenseWriteRequest(firstItem.itemId(),
                "FOOD", "점심", new java.math.BigDecimal("30.00"), new java.math.BigDecimal("20.00"), start, "메모"));
        assertEquals(firstItem.itemId(), expense.itemId());
        assertEquals(new java.math.BigDecimal("20.00"), expenses.list(memberId, created.planId()).actualTotal());
        var changedExpense = expenses.patch(memberId, created.planId(), expense.expenseId(),
                json.readTree("""
                        {"actualAmount":25,"itemId":null}
                        """));
        org.junit.jupiter.api.Assertions.assertNull(changedExpense.itemId());
        assertEquals(new java.math.BigDecimal("25.00"), plans.detail(memberId, created.planId()).expenseTotals().actualTotal());
        expenses.remove(memberId, created.planId(), expense.expenseId());
        assertEquals(0, expenses.list(memberId, created.planId()).actualTotal().signum());

        var removed = plans.removeItem(memberId, created.planId(), insertedFirst.itemId(), reordered.version());
        assertEquals(1, plans.detail(memberId, created.planId()).days().get(1).items().get(0).visitOrder());

        var updated = plans.patch(memberId, created.planId(),
                new PlanPatchRequest(removed.version(), null, null, start.plusDays(1), start.plusDays(3), null, null, null));
        assertEquals(removed.version() + 1, updated.version());
        var revised = plans.detail(memberId, created.planId());
        assertEquals(retainedDayId, revised.days().get(0).dayId());
        assertEquals(1, revised.days().get(0).dayNumber());
        assertEquals(start.plusDays(3), revised.days().get(2).travelDate());

        var confirmed = plans.changeStatus(memberId, created.planId(),
                new PlanStatusRequest(Status.CONFIRMED, updated.version()));
        assertEquals(updated.version() + 1, confirmed.version());
        assertEquals(Status.CONFIRMED, plans.detail(memberId, created.planId()).status());

        var visibility = plans.changeVisibility(memberId, created.planId(),
                new PlanVisibilityRequest(true, confirmed.version()));
        assertEquals(confirmed.version() + 1, visibility.version());
        var copied = plans.copy(memberId, created.planId());
        var cloned = plans.detail(memberId, copied.planId());
        assertEquals(Status.DRAFT, cloned.status());
        org.junit.jupiter.api.Assertions.assertFalse(cloned.isPublic());
        assertEquals(3, cloned.days().size());
        assertEquals(attractionId, cloned.days().get(0).items().get(0).attractionId());
        org.junit.jupiter.api.Assertions.assertNotEquals(firstItem.itemId(), cloned.days().get(0).items().get(0).itemId());
        plans.remove(memberId, copied.planId());

        plans.remove(memberId, created.planId());
        assertEquals(0, plans.list(memberId, null, 0, 20, "startDate,desc").totalElements());
        assertEquals(3L, jdbc.queryForObject("SELECT COUNT(*) FROM travel_days WHERE plan_id = ?",
                Long.class, created.planId()));
    }
}
