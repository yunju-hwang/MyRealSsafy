package com.ssafy.myrealssafy;

import com.ssafy.myrealssafy.plan.dto.PlanCreateRequest;
import com.ssafy.myrealssafy.plan.dto.PlanPatchRequest;
import com.ssafy.myrealssafy.plan.service.TravelPlanService;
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
        var detail = plans.detail(memberId, created.planId());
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
        var updated = plans.patch(memberId, created.planId(),
                new PlanPatchRequest(0, null, null, start.plusDays(1), start.plusDays(3), null, null, null));
        assertEquals(1, updated.version());
        var revised = plans.detail(memberId, created.planId());
        assertEquals(retainedDayId, revised.days().get(0).dayId());
        assertEquals(1, revised.days().get(0).dayNumber());
        assertEquals(start.plusDays(3), revised.days().get(2).travelDate());

        plans.remove(memberId, created.planId());
        assertEquals(0, plans.list(memberId, null, 0, 20, "startDate,desc").totalElements());
        assertEquals(3L, jdbc.queryForObject("SELECT COUNT(*) FROM travel_days WHERE plan_id = ?",
                Long.class, created.planId()));
    }
}
