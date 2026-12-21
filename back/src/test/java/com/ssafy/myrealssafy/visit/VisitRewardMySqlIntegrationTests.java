package com.ssafy.myrealssafy.visit;

import static org.junit.jupiter.api.Assertions.*;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_TESTS", matches = "true")
@Transactional
class VisitRewardMySqlIntegrationTests {
    @Autowired JdbcTemplate jdbc;
    @Autowired VisitService visits;

    @Test
    void grantsOneRewardAndNotificationAcrossReplaysAndRevisits() {
        String fixture = "visit-" + UUID.randomUUID().toString().substring(0, 12);
        jdbc.update("INSERT INTO members (email, nickname) VALUES (?, ?)", fixture + "@example.com", fixture);
        long memberId = jdbc.queryForObject("SELECT member_id FROM members WHERE nickname = ?", Long.class, fixture);
        jdbc.update("INSERT INTO regions (region_code, region_name, region_level) VALUES (?, ?, 1)", fixture, fixture);
        long regionId = jdbc.queryForObject("SELECT region_id FROM regions WHERE region_code = ?", Long.class, fixture);
        int typeId = java.util.concurrent.ThreadLocalRandom.current().nextInt(10_000, Integer.MAX_VALUE);
        jdbc.update("INSERT INTO attraction_types (type_id, type_name) VALUES (?, ?)", typeId, fixture);
        long contentId = java.util.concurrent.ThreadLocalRandom.current().nextLong(1_000_000_000L, Long.MAX_VALUE);
        BigDecimal latitude = new BigDecimal("35.16");
        BigDecimal longitude = new BigDecimal("129.16");
        jdbc.update("""
                INSERT INTO attractions (content_id, region_id, type_id, title, latitude, longitude)
                VALUES (?, ?, ?, ?, ?, ?)
                """, contentId, regionId, typeId, fixture, latitude, longitude);
        long attractionId = jdbc.queryForObject("SELECT attraction_id FROM attractions WHERE content_id = ?", Long.class, contentId);

        jdbc.update("INSERT INTO island_objects (object_code, name, category, image_url) VALUES (?, ?, 'LANDMARK', '/test.png')", fixture, fixture);
        long objectId = jdbc.queryForObject("SELECT object_id FROM island_objects WHERE object_code = ?", Long.class, fixture);
        jdbc.update("INSERT INTO attraction_rewards (attraction_id, object_id) VALUES (?, ?)", attractionId, objectId);

        Instant measuredAt = Instant.now();
        var request = new VisitRequest(attractionId, null, latitude, longitude, BigDecimal.TEN, measuredAt, fixture);
        var first = visits.verify(memberId, request);
        assertTrue(first.result().rewardGranted());
        assertEquals(objectId, first.result().reward().objectId());

        var replay = visits.verify(memberId, request);
        assertTrue(replay.replayed());
        assertEquals(first.result().reward(), replay.result().reward());

        var revisit = visits.verify(memberId, new VisitRequest(attractionId, null, latitude, longitude,
                BigDecimal.TEN, measuredAt, fixture + "-again"));
        assertFalse(revisit.result().firstVisit());
        assertFalse(revisit.result().rewardGranted());

        assertEquals(2L, jdbc.queryForObject("SELECT COUNT(*) FROM visit_records WHERE member_id = ?", Long.class, memberId));
        assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM reward_histories WHERE member_id = ?", Long.class, memberId));
        assertEquals(1L, jdbc.queryForObject("SELECT COUNT(*) FROM member_objects WHERE member_id = ?", Long.class, memberId));
        assertEquals(1L, jdbc.queryForObject(
                "SELECT COUNT(*) FROM notifications WHERE member_id = ? AND notification_type = 'REWARD_GRANTED'", Long.class, memberId));
    }
}
