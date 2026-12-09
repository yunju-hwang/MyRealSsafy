package com.ssafy.myrealssafy.admin;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
interface AdminVisitHistoryMapper {
    String VISITS = """
            FROM visit_records r
            """;
    String REWARDS = """
            FROM reward_histories r
            """;
    String ID_FILTERS = """
            <where>
                <if test="filter.memberId != null">AND r.member_id = #{filter.memberId}</if>
                <if test="filter.attractionId != null">AND r.attraction_id = #{filter.attractionId}</if>
            """;
    String VISIT_FILTERS = ID_FILTERS + """
                <if test="filter.from != null">AND r.visited_at &gt;= #{filter.from}</if>
                <if test="filter.to != null">AND r.visited_at &lt; #{filter.to}</if>
            </where>
            """;
    String REWARD_FILTERS = ID_FILTERS + """
                <if test="filter.from != null">AND r.rewarded_at &gt;= #{filter.from}</if>
                <if test="filter.to != null">AND r.rewarded_at &lt; #{filter.to}</if>
            </where>
            """;

    @Select("<script>SELECT COUNT(*) " + VISITS + VISIT_FILTERS + "</script>")
    long countVisits(@Param("filter") Filter filter);

    @Select("""
            <script>
            SELECT r.visit_id, r.member_id, r.attraction_id, a.title AS attraction_name,
                   r.item_id AS plan_item_id, r.distance_meters, r.accuracy_meters, r.visited_at,
                   h.reward_history_id
            """ + VISITS + """
            JOIN attractions a ON a.attraction_id = r.attraction_id
            LEFT JOIN reward_histories h ON h.visit_id = r.visit_id
            """ + VISIT_FILTERS + """
            ORDER BY r.visited_at DESC, r.visit_id DESC
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<Visit> visits(@Param("filter") Filter filter, @Param("size") int size, @Param("offset") long offset);

    @Select("<script>SELECT COUNT(*) " + REWARDS + REWARD_FILTERS + "</script>")
    long countRewards(@Param("filter") Filter filter);

    @Select("""
            <script>
            SELECT r.reward_history_id, r.member_id, r.attraction_id, a.title AS attraction_name,
                   r.visit_id, r.reward_id, r.object_id, o.name AS object_name, r.member_object_id,
                   r.rewarded_at AS granted_at,
                   EXISTS (SELECT 1 FROM reward_histories other
                           WHERE other.member_id = r.member_id AND other.attraction_id = r.attraction_id
                             AND other.reward_history_id != r.reward_history_id) AS duplicate_reward
            """ + REWARDS + """
            JOIN attractions a ON a.attraction_id = r.attraction_id
            JOIN island_objects o ON o.object_id = r.object_id
            """ + REWARD_FILTERS + """
            ORDER BY r.rewarded_at DESC, r.reward_history_id DESC
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<Reward> rewards(@Param("filter") Filter filter, @Param("size") int size, @Param("offset") long offset);

    record Filter(Long memberId, Long attractionId, Instant from, Instant to) {}
    record Visit(long visitId, long memberId, long attractionId, String attractionName, Long planItemId,
                 BigDecimal distanceMeters, BigDecimal accuracyMeters, Instant visitedAt, Long rewardHistoryId) {}
    record Reward(long rewardHistoryId, long memberId, long attractionId, String attractionName, long visitId,
                  long rewardId, long objectId, String objectName, long memberObjectId, Instant grantedAt,
                  boolean duplicateReward) {}
}
