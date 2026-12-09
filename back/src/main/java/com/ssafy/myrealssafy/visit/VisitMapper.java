package com.ssafy.myrealssafy.visit;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
interface VisitMapper {
    @Select("SELECT member_id FROM members WHERE member_id = #{memberId} AND status = 'ACTIVE' FOR UPDATE")
    Long lockActiveMember(long memberId);

    @Select("""
            SELECT request_hash, CAST(response_snapshot AS CHAR) AS response_json
            FROM visit_records WHERE member_id = #{memberId} AND request_key = #{key}
            """)
    ExistingVisit findRequest(@Param("memberId") long memberId, @Param("key") String key);

    @Select("SELECT latitude, longitude, type_id FROM attractions WHERE attraction_id = #{id} AND is_active = TRUE")
    Attraction findAttraction(long id);

    @Select("""
            SELECT p.plan_id, p.member_id, p.version, i.attraction_id, i.status
            FROM travel_plan_items i JOIN travel_days d ON d.day_id = i.day_id
            JOIN travel_plans p ON p.plan_id = d.plan_id
            WHERE i.item_id = #{itemId} AND p.deleted_at IS NULL
            FOR UPDATE
            """)
    PlanItem lockPlanItem(long itemId);

    @Select("SELECT EXISTS(SELECT 1 FROM visit_records WHERE member_id = #{memberId} AND attraction_id = #{attractionId})")
    boolean hasVisit(@Param("memberId") long memberId, @Param("attractionId") long attractionId);

    @Insert("""
            INSERT INTO visit_records (member_id, attraction_id, item_id, distance_meters, accuracy_meters,
                                       request_key, request_hash, visited_at)
            VALUES (#{memberId}, #{attractionId}, #{itemId}, #{distance}, #{accuracy}, #{key}, #{hash}, #{visitedAt})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "visit_id")
    int insertVisit(VisitInsert row);

    @Update("UPDATE visit_records SET response_snapshot = #{snapshot} WHERE visit_id = #{visitId}")
    int saveSnapshot(@Param("visitId") long visitId, @Param("snapshot") String snapshot);

    @Update("UPDATE travel_plan_items SET status = 'VISITED' WHERE item_id = #{itemId} AND status = 'PLANNED'")
    int markVisited(long itemId);

    String REWARD_RULE = """
            SELECT r.reward_id, o.object_id, o.name, o.image_url, o.width, o.height, o.is_active AS active
            FROM attraction_rewards r JOIN island_objects o ON o.object_id = r.object_id
            WHERE r.is_active = TRUE AND o.is_active = TRUE AND r.condition_type = 'FIRST_VISIT'
                AND (r.attraction_id = #{attractionId} OR r.type_id = #{typeId})
            ORDER BY (r.attraction_id IS NOT NULL) DESC LIMIT 1
            """;

    @Select(REWARD_RULE + " FOR SHARE")
    RewardRule findReward(@Param("attractionId") long attractionId, @Param("typeId") int typeId);

    @Select(REWARD_RULE)
    RewardRule previewReward(@Param("attractionId") long attractionId, @Param("typeId") int typeId);

    @Insert("INSERT INTO member_objects (member_id, object_id) VALUES (#{memberId}, #{objectId})")
    @Options(useGeneratedKeys = true, keyProperty = "memberObjectId", keyColumn = "member_object_id")
    int insertObject(RewardInsert row);

    @Insert("""
            INSERT INTO reward_histories (member_id, attraction_id, reward_id, visit_id, object_id,
                                          member_object_id, idempotency_key)
            VALUES (#{memberId}, #{attractionId}, #{rewardId}, #{visitId}, #{objectId}, #{memberObjectId}, #{key})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "rewardHistoryId", keyColumn = "reward_history_id")
    int insertReward(RewardInsert row);

    @Select("""
            SELECT a.attraction_id, a.title AS attraction_name, r.region_id, r.region_name,
                   a.latitude, a.longitude, totals.visit_count, totals.last_visited_at
            FROM (
                SELECT attraction_id, COUNT(*) AS visit_count, MAX(visited_at) AS last_visited_at
                FROM visit_records
                WHERE member_id = #{memberId}
                GROUP BY attraction_id
            ) totals
            JOIN attractions a ON a.attraction_id = totals.attraction_id
            JOIN regions r ON r.region_id = a.region_id
            ORDER BY totals.last_visited_at DESC, a.attraction_id DESC
            """)
    List<VisitService.MapMarker> findMapMarkers(@Param("memberId") long memberId);

    @Select("SELECT COUNT(*) FROM member_objects WHERE member_id = #{memberId}")
    long countOwnedObjects(@Param("memberId") long memberId);

    long countHistory(@Param("memberId") long memberId, @Param("filter") HistoryFilter filter);

    List<HistoryRow> listHistory(@Param("memberId") long memberId, @Param("filter") HistoryFilter filter,
            @Param("descending") boolean descending, @Param("size") int size, @Param("offset") long offset);

    HistoryRow findOwnedHistory(@Param("memberId") long memberId, @Param("visitId") long visitId);

    record HistoryFilter(Long regionId, Long attractionId, Instant from, Instant until) {}

    record HistoryRow(long visitId, long attractionId, String attractionName, long regionId, String regionName,
                      Long planItemId, BigDecimal distanceMeters, BigDecimal accuracy, Instant visitedAt,
                      boolean firstVisit, Long rewardHistoryId, Long memberObjectId, Long objectId,
                      String objectName, String imageUrl, Integer width, Integer height) {}

    record ExistingVisit(String requestHash, String responseJson) {}
    record Attraction(BigDecimal latitude, BigDecimal longitude, int typeId) {}
    record PlanItem(long planId, long memberId, int version, long attractionId, String status) {}
    record RewardRule(long rewardId, long objectId, String name, String imageUrl, int width, int height, boolean active) {}

    class VisitInsert {
        public Long id;
        public final long memberId;
        public final long attractionId;
        public final Long itemId;
        public final BigDecimal distance;
        public final BigDecimal accuracy;
        public final String key;
        public final String hash;
        public final Instant visitedAt;

        VisitInsert(long memberId, long attractionId, Long itemId, BigDecimal distance, BigDecimal accuracy,
                    String key, String hash, Instant visitedAt) {
            this.memberId = memberId;
            this.attractionId = attractionId;
            this.itemId = itemId;
            this.distance = distance;
            this.accuracy = accuracy;
            this.key = key;
            this.hash = hash;
            this.visitedAt = visitedAt;
        }
    }

    class RewardInsert {
        public Long memberObjectId;
        public Long rewardHistoryId;
        public final long memberId;
        public final long attractionId;
        public final long rewardId;
        public final long visitId;
        public final long objectId;
        public final String key;

        RewardInsert(long memberId, long attractionId, long rewardId, long visitId, long objectId) {
            this.memberId = memberId;
            this.attractionId = attractionId;
            this.rewardId = rewardId;
            this.visitId = visitId;
            this.objectId = objectId;
            this.key = "first-visit:" + memberId + ":" + attractionId;
        }
    }
}
