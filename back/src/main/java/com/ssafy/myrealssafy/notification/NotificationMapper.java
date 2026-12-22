package com.ssafy.myrealssafy.notification;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface NotificationMapper {
    @Select("SELECT COUNT(*) FROM notifications WHERE member_id = #{memberId}")
    long count(long memberId);

    @Select("SELECT COUNT(*) FROM notifications WHERE member_id = #{memberId} AND is_read = FALSE")
    long countUnread(long memberId);

    @Select("""
            <script>
            SELECT notification_id, notification_type AS type, title, content, suggestion_id, reward_history_id,
                   target_url, is_read AS read_flag, read_at, created_at
            FROM notifications WHERE member_id = #{memberId}
            ORDER BY <choose>
                <when test="descending">created_at DESC, notification_id DESC</when>
                <otherwise>created_at ASC, notification_id ASC</otherwise>
            </choose>
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<Row> list(@Param("memberId") long memberId, @Param("descending") boolean descending,
                   @Param("size") int size, @Param("offset") long offset);

    @Update("""
            UPDATE notifications SET is_read = TRUE, read_at = CURRENT_TIMESTAMP
            WHERE member_id = #{memberId} AND notification_id = #{id} AND is_read = FALSE
            """)
    int markRead(@Param("memberId") long memberId, @Param("id") long id);

    @Select("SELECT EXISTS(SELECT 1 FROM notifications WHERE member_id = #{memberId} AND notification_id = #{id})")
    boolean exists(@Param("memberId") long memberId, @Param("id") long id);

    @Update("""
            UPDATE notifications SET is_read = TRUE, read_at = CURRENT_TIMESTAMP
            WHERE member_id = #{memberId} AND is_read = FALSE
            """)
    void markAllRead(long memberId);

    @Insert("""
            INSERT INTO notifications (member_id, reward_history_id, notification_type, title, target_url)
            VALUES (#{memberId}, #{rewardHistoryId}, 'REWARD_GRANTED', '방문 보상을 획득했습니다.', '/rewards/history')
            """)
    void rewardGranted(@Param("memberId") long memberId, @Param("rewardHistoryId") long rewardHistoryId);

    @Insert("""
            INSERT INTO notifications (member_id, notification_type, title, content, target_url)
            VALUES (#{memberId}, 'REGION_LANDMARK_AVAILABLE', '획득할 수 있는 랜드마크가 있어요',
                    CONCAT(#{regionName}, '에서 ', #{name}, ' 수집품을 받을 수 있어요.'), '/collection')
            """)
    void regionLandmarkAvailable(@Param("memberId") long memberId, @Param("regionName") String regionName,
                                 @Param("name") String name);

    @Insert("""
            INSERT INTO notifications (member_id, notification_type, title, target_url)
            SELECT member_id, #{type}, #{title}, CONCAT('/posts/', #{postId})
            FROM members WHERE member_id = #{memberId} AND status = 'ACTIVE'
            """)
    void communityReply(@Param("memberId") long memberId, @Param("postId") long postId,
                        @Param("type") String type, @Param("title") String title);

    record Row(long notificationId, String type, String title, String content, Long suggestionId,
               Long rewardHistoryId, String targetUrl, boolean readFlag, Instant readAt, Instant createdAt) {}
}
