package com.ssafy.myrealssafy.record;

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
interface TravelRecordMapper {
    String COLUMNS = """
            SELECT r.record_id, r.visit_id, r.member_id, v.attraction_id, a.title AS attraction_name,
                   r.title, r.content, r.is_public, r.created_at, r.updated_at
            FROM travel_records r LEFT JOIN visit_records v ON v.visit_id = r.visit_id
            LEFT JOIN attractions a ON a.attraction_id = v.attraction_id
            JOIN members m ON m.member_id = r.member_id
            WHERE r.deleted_at IS NULL AND m.status = 'ACTIVE'
            """;

    @Select("""
            SELECT a.title AS attraction_name, v.visited_at
            FROM visit_records v JOIN attractions a ON a.attraction_id = v.attraction_id
            WHERE v.visit_id = #{visitId} AND v.member_id = #{memberId}
            """)
    DraftVisit findDraftVisit(@Param("memberId") long memberId, @Param("visitId") long visitId);

    record DraftVisit(String attractionName, Instant visitedAt) {}

    @Select("SELECT member_id FROM visit_records WHERE visit_id = #{visitId} FOR UPDATE")
    Long lockVisitOwner(long visitId);

    @Select("SELECT EXISTS(SELECT 1 FROM travel_records WHERE visit_id = #{visitId})")
    boolean existsForVisit(long visitId);

    @Insert("""
            INSERT INTO travel_records (visit_id, member_id, title, content, is_public)
            SELECT visit_id, member_id, #{title}, #{content}, #{publicRecord}
            FROM visit_records WHERE visit_id = #{visitId}
            """)
    int insert(@Param("visitId") long visitId, @Param("title") String title, @Param("content") String content,
               @Param("publicRecord") boolean publicRecord);

    @Insert("""
            INSERT INTO travel_records (member_id, title, content, is_public)
            VALUES (#{memberId}, #{title}, #{content}, #{publicRecord})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "recordId", keyColumn = "record_id")
    int insertFree(FreeInsert row);

    @Select(COLUMNS + " AND r.visit_id = #{visitId}")
    Row findByVisit(long visitId);

    @Select(COLUMNS + " AND r.record_id = #{recordId}")
    Row find(long recordId);

    @Select("SELECT r.member_id FROM travel_records r "
            + "WHERE r.record_id = #{recordId} AND r.deleted_at IS NULL FOR UPDATE")
    Long lockOwner(long recordId);

    @Select("""
            SELECT COUNT(*) FROM travel_records r JOIN members m ON m.member_id = r.member_id
            WHERE r.deleted_at IS NULL AND r.member_id = #{memberId} AND m.status = 'ACTIVE'
            """)
    long count(long memberId);

    @Select("<script>" + COLUMNS + """
            AND r.member_id = #{memberId} ORDER BY
            <choose>
             <when test="descending">r.created_at DESC, r.record_id DESC</when>
             <otherwise>r.created_at ASC, r.record_id ASC</otherwise>
            </choose>
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<Row> list(@Param("memberId") long memberId, @Param("descending") boolean descending,
                   @Param("size") int size, @Param("offset") long offset);

    @Update("""
            <script>
            UPDATE travel_records
            <set>
              <if test="title != null">title = #{title},</if>
              <if test="content != null">content = #{content},</if>
              <if test="publicRecord != null">is_public = #{publicRecord},</if>
            </set>
            WHERE record_id = #{recordId} AND deleted_at IS NULL
            </script>
            """)
    void update(@Param("recordId") long recordId, @Param("title") String title, @Param("content") String content,
                @Param("publicRecord") Boolean publicRecord);

    @Update("UPDATE travel_records SET deleted_at = CURRENT_TIMESTAMP WHERE record_id = #{recordId}")
    void softDelete(long recordId);

    @Select("SELECT photo_id, image_url, display_order FROM travel_photos WHERE record_id = #{recordId} ORDER BY display_order, photo_id")
    List<Photo> photos(long recordId);

    @Insert("""
            INSERT INTO travel_photos (record_id, image_url, display_order)
            VALUES (#{recordId}, #{imageUrl}, #{displayOrder})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "photoId", keyColumn = "photo_id")
    int insertPhoto(PhotoInsert row);

    @Delete("DELETE FROM travel_photos WHERE record_id = #{recordId} AND photo_id = #{photoId}")
    int deletePhoto(@Param("recordId") long recordId, @Param("photoId") long photoId);

    @Delete("DELETE FROM travel_photos WHERE record_id = #{recordId}")
    void deletePhotos(long recordId);

    record Row(long recordId, Long visitId, long memberId, Long attractionId, String attractionName, String title,
               String content, boolean isPublic, Instant createdAt, Instant updatedAt) {}
    record Photo(long photoId, String imageUrl, int displayOrder) {}

    class FreeInsert {
        public Long recordId;
        public final long memberId;
        public final String title;
        public final String content;
        public final boolean publicRecord;

        FreeInsert(long memberId, String title, String content, boolean publicRecord) {
            this.memberId = memberId;
            this.title = title;
            this.content = content;
            this.publicRecord = publicRecord;
        }
    }

    class PhotoInsert {
        public Long photoId;
        public final long recordId;
        public final String imageUrl;
        public final int displayOrder;

        PhotoInsert(long recordId, String imageUrl, int displayOrder) {
            this.recordId = recordId;
            this.imageUrl = imageUrl;
            this.displayOrder = displayOrder;
        }
    }
}
