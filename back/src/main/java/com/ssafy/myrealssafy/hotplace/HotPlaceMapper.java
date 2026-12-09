package com.ssafy.myrealssafy.hotplace;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
interface HotPlaceMapper {
    String FROM_ACTIVE = """
            FROM hot_places h JOIN members m ON m.member_id = h.member_id
            WHERE m.status = 'ACTIVE' AND h.is_hidden = FALSE
            """;
    String FILTERS = """
            <if test="memberId != null">AND h.member_id = #{memberId}</if>
            <choose>
              <when test="publicOnly == false">AND h.is_public = FALSE AND h.member_id = #{viewerId,jdbcType=BIGINT}</when>
              <when test="publicOnly == true">AND h.is_public = TRUE</when>
              <otherwise>AND (h.is_public = TRUE OR h.member_id = #{viewerId,jdbcType=BIGINT})</otherwise>
            </choose>
            """;
    String COLUMNS = """
            SELECT h.hot_place_id, h.member_id, m.nickname, h.title, h.category, h.address, h.latitude, h.longitude,
                   h.description, h.image_url, h.visited_date, h.is_public, h.created_at, h.updated_at
            """;

    @Insert("""
            INSERT INTO hot_places (member_id, title, category, address, latitude, longitude,
                                    description, image_url, visited_date, is_public)
            VALUES (#{memberId}, TRIM(#{request.title}), #{request.category}, #{request.address},
                    #{request.latitude}, #{request.longitude}, #{request.description}, #{request.imageUrl},
                    #{request.visitedDate}, COALESCE(#{request.isPublic}, TRUE))
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "hot_place_id")
    int insert(NewPlace row);

    @Select(COLUMNS + FROM_ACTIVE + " AND h.hot_place_id = #{id}")
    Place find(long id);

    @Select("SELECT member_id FROM hot_places WHERE hot_place_id = #{id} AND is_hidden = FALSE FOR UPDATE")
    Long lockOwner(long id);

    @Select("<script>SELECT COUNT(*) " + FROM_ACTIVE + FILTERS + "</script>")
    long count(@Param("viewerId") Long viewerId, @Param("memberId") Long memberId,
               @Param("publicOnly") Boolean publicOnly);

    @Select("<script>" + COLUMNS + FROM_ACTIVE + FILTERS + """
            ORDER BY <choose>
                <when test="descending">h.created_at DESC, h.hot_place_id DESC</when>
                <otherwise>h.created_at ASC, h.hot_place_id ASC</otherwise>
            </choose>
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<Place> list(@Param("viewerId") Long viewerId, @Param("memberId") Long memberId,
                     @Param("publicOnly") Boolean publicOnly, @Param("descending") boolean descending,
                     @Param("size") int size, @Param("offset") long offset);

    @Update("""
            <script>
            UPDATE hot_places
            <set>
                <if test="request.title != null">title = TRIM(#{request.title}),</if>
                <if test="request.category != null">category = #{request.category},</if>
                <if test="request.address != null">address = #{request.address},</if>
                <if test="request.latitude != null">latitude = #{request.latitude},</if>
                <if test="request.longitude != null">longitude = #{request.longitude},</if>
                <if test="request.description != null">description = #{request.description},</if>
                <if test="request.imageUrl != null">image_url = #{request.imageUrl},</if>
                <if test="request.visitedDate != null">visited_date = #{request.visitedDate},</if>
                <if test="request.isPublic != null">is_public = #{request.isPublic},</if>
            </set>
            WHERE hot_place_id = #{id} AND member_id = #{memberId}
            </script>
            """)
    void update(@Param("id") long id, @Param("memberId") long memberId, @Param("request") HotPlaceRequest request);

    @Delete("DELETE FROM hot_places WHERE hot_place_id = #{id} AND member_id = #{memberId}")
    int delete(@Param("id") long id, @Param("memberId") long memberId);

    record Place(long hotPlaceId, long memberId, String nickname, String title, String category, String address,
                 BigDecimal latitude, BigDecimal longitude, String description, String imageUrl, LocalDate visitedDate,
                 boolean isPublic, Instant createdAt, Instant updatedAt) {}

    class NewPlace {
        public final long memberId;
        public final HotPlaceRequest request;
        public Long id;
        NewPlace(long memberId, HotPlaceRequest request) {
            this.memberId = memberId;
            this.request = request;
        }
    }
}
