package com.ssafy.myrealssafy.reward;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
interface RewardHistoryMapper {
    @Select("SELECT COUNT(*) FROM reward_histories WHERE member_id = #{memberId}")
    long count(long memberId);

    @Select("""
            <script>
            SELECT h.reward_history_id, h.attraction_id, a.title AS attraction_name, h.visit_id,
                   h.member_object_id, h.object_id, o.name AS object_name, o.image_url, h.rewarded_at AS granted_at
            FROM reward_histories h
            JOIN attractions a ON a.attraction_id = h.attraction_id
            JOIN island_objects o ON o.object_id = h.object_id
            WHERE h.member_id = #{memberId}
            ORDER BY
            <choose>
                <when test="descending">h.rewarded_at DESC, h.reward_history_id DESC</when>
                <otherwise>h.rewarded_at ASC, h.reward_history_id ASC</otherwise>
            </choose>
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<Entry> findPage(@Param("memberId") long memberId, @Param("descending") boolean descending,
                         @Param("size") int size, @Param("offset") long offset);

    record Entry(long rewardHistoryId, long attractionId, String attractionName, long visitId,
                 long memberObjectId, long objectId, String objectName, String imageUrl, Instant grantedAt) {}
}
