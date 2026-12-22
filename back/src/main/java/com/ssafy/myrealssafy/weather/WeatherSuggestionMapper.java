package com.ssafy.myrealssafy.weather;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
interface WeatherSuggestionMapper {
    @Select("""
            SELECT p.member_id, p.version, p.traveler_count, p.budget, p.transport_type,
                   i.attraction_id, a.title, d.travel_date, i.start_time, i.visit_order
            FROM travel_plans p JOIN travel_days d ON d.plan_id = p.plan_id
            JOIN travel_plan_items i ON i.day_id = d.day_id
            JOIN attractions a ON a.attraction_id = i.attraction_id
            JOIN members m ON m.member_id = p.member_id
            WHERE p.plan_id = #{planId} AND i.item_id = #{itemId}
              AND p.deleted_at IS NULL AND p.status IN ('DRAFT','CONFIRMED','IN_PROGRESS')
              AND i.status = 'PLANNED' AND m.status = 'ACTIVE'
              AND a.is_active = TRUE AND a.indoor_type = 'OUTDOOR'
            """)
    Context findContext(@Param("planId") long planId, @Param("itemId") long itemId);

    @Select("SELECT plan_id FROM travel_plans WHERE plan_id = #{planId} FOR UPDATE")
    Long lockPlan(long planId);

    @Select("""
            SELECT a.attraction_id, a.title, a.type_id,
                   ST_Distance_Sphere(POINT(a.longitude, a.latitude), POINT(origin.longitude, origin.latitude)) AS distance_meters
            FROM attractions a JOIN attractions origin ON origin.attraction_id = #{originId}
            WHERE a.is_active = TRUE AND a.indoor_type = 'INDOOR'
              AND a.latitude BETWEEN origin.latitude - 0.1 AND origin.latitude + 0.1
              AND a.longitude BETWEEN origin.longitude - 0.15 AND origin.longitude + 0.15
              AND NOT EXISTS (
                  SELECT 1 FROM travel_plan_items i JOIN travel_days d ON d.day_id = i.day_id
                  WHERE d.plan_id = #{planId} AND i.attraction_id = a.attraction_id
              )
            HAVING distance_meters <= 10000
            ORDER BY distance_meters, a.attraction_id LIMIT 10
            """)
    List<Candidate> findCandidates(@Param("planId") long planId, @Param("originId") long originId);

    @Select("SELECT preference_type, preference_value FROM member_preferences WHERE member_id = #{memberId} ORDER BY preference_id")
    List<Preference> findPreferences(long memberId);

    @Select("SELECT COUNT(*) FROM ai_plan_suggestions WHERE deduplication_key = #{key}")
    int countByKey(String key);

    @Select("""
            SELECT COUNT(*) FROM ai_plan_suggestions
            WHERE plan_id = #{planId} AND base_version = #{version} AND suggestion_type = 'WEATHER_CHANGE'
              AND JSON_UNQUOTE(JSON_EXTRACT(proposed_plan, '$.changes[0].itemId')) = CAST(#{itemId} AS CHAR)
            """)
    int countForItem(@Param("planId") long planId, @Param("version") int version, @Param("itemId") long itemId);

    @Insert("""
            INSERT INTO ai_plan_suggestions
                (member_id, plan_id, base_version, suggestion_type, trigger_type,
                 proposed_plan, reason, sources, deduplication_key, expires_at)
            VALUES (#{memberId}, #{planId}, #{version}, 'WEATHER_CHANGE', 'SCHEDULER',
                #{proposal}, #{reason}, #{sources}, #{key}, #{expiresAt})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "suggestion_id")
    int insertSuggestion(Pending row);

    @Insert("""
            INSERT INTO notifications (member_id, suggestion_id, notification_type, title, content)
            VALUES (#{memberId}, #{id}, 'AI_PLAN_SUGGESTION', '날씨에 따른 일정 변경 제안', #{reason})
            """)
    int insertNotification(Pending row);

    record Context(long memberId, int version, int travelerCount, BigDecimal budget, String transportType,
                   long attractionId, String title, LocalDate travelDate, LocalTime startTime, int visitOrder) {}
    record Candidate(long attractionId, String title, int typeId, double distanceMeters) {}
    record Preference(String type, String value) {}

    class Pending {
        public Long id;
        public final long memberId;
        public final long planId;
        public final int version;
        public final String proposal;
        public final String reason;
        public final String sources;
        public final String key;
        public final java.time.Instant expiresAt;

        Pending(long memberId, long planId, int version, String proposal, String reason, String sources,
                String key, java.time.Instant expiresAt) {
            this.memberId = memberId;
            this.planId = planId;
            this.version = version;
            this.proposal = proposal;
            this.reason = reason;
            this.sources = sources;
            this.key = key;
            this.expiresAt = expiresAt;
        }
    }
}
