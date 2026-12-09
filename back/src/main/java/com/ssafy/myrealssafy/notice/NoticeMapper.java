package com.ssafy.myrealssafy.notice;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
interface NoticeMapper {
    @Select("SELECT COUNT(*) FROM notices")
    long count();

    @Select("""
            <script>
            SELECT notice_id, title, is_pinned, view_count, created_at, updated_at FROM notices
            ORDER BY is_pinned DESC,
            <choose>
              <when test="descending">created_at DESC, notice_id DESC</when>
              <otherwise>created_at ASC, notice_id ASC</otherwise>
            </choose>
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<Summary> list(@Param("descending") boolean descending, @Param("size") int size, @Param("offset") long offset);

    @Select("SELECT notice_id, title, content, is_pinned, view_count, created_at, updated_at FROM notices WHERE notice_id = #{id}")
    Detail find(long id);

    @Select("SELECT notice_id FROM notices WHERE notice_id = #{id} FOR UPDATE")
    Long lock(long id);

    @Update("UPDATE notices SET view_count = view_count + 1, updated_at = updated_at WHERE notice_id = #{id}")
    int incrementViews(long id);

    @Insert("INSERT INTO notices (member_id, title, content, is_pinned) VALUES (#{memberId}, #{title}, #{content}, #{pinned})")
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "notice_id")
    int insert(NewNotice row);

    @Update("""
            <script>
            UPDATE notices
            <set>
              <if test="title != null">title = #{title},</if>
              <if test="content != null">content = #{content},</if>
              <if test="pinned != null">is_pinned = #{pinned},</if>
            </set>
            WHERE notice_id = #{id}
            </script>
            """)
    void update(@Param("id") long id, @Param("title") String title, @Param("content") String content,
                @Param("pinned") Boolean pinned);

    @Delete("DELETE FROM notices WHERE notice_id = #{id}")
    int delete(long id);

    record Summary(long noticeId, String title, boolean isPinned, long viewCount, Instant createdAt, Instant updatedAt) {}
    record Detail(long noticeId, String title, String content, boolean isPinned, long viewCount,
                  Instant createdAt, Instant updatedAt) {}

    class NewNotice {
        public Long id;
        public final long memberId;
        public final String title;
        public final String content;
        public final boolean pinned;

        NewNotice(long memberId, String title, String content, boolean pinned) {
            this.memberId = memberId;
            this.title = title;
            this.content = content;
            this.pinned = pinned;
        }
    }
}
