package com.ssafy.myrealssafy.inventory;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
interface InventoryMapper {
    String FILTERS = """
            FROM member_objects m
            JOIN island_objects o ON o.object_id = m.object_id
            LEFT JOIN island_placements p ON p.member_object_id = m.member_object_id AND p.member_id = m.member_id
            WHERE m.member_id = #{memberId}
            <if test="category != null">AND o.category = #{category}</if>
            <choose>
                <when test="placed == true">AND p.placement_id IS NOT NULL</when>
                <when test="placed == false">AND p.placement_id IS NULL</when>
            </choose>
            """;

    @Select("<script>SELECT COUNT(*) " + FILTERS + "</script>")
    long count(@Param("memberId") long memberId, @Param("placed") Boolean placed, @Param("category") String category);

    @Select("""
            <script>
            SELECT m.member_object_id, o.object_id, o.name, o.category, o.image_url, o.width, o.height,
                   o.is_rotatable AS rotatable, (p.placement_id IS NOT NULL) AS placed, m.acquired_at
            """ + FILTERS + """
            ORDER BY
            <choose>
                <when test="descending">m.acquired_at DESC, m.member_object_id DESC</when>
                <otherwise>m.acquired_at ASC, m.member_object_id ASC</otherwise>
            </choose>
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<Item> list(@Param("memberId") long memberId, @Param("placed") Boolean placed, @Param("category") String category,
                    @Param("descending") boolean descending, @Param("size") int size, @Param("offset") long offset);

    @Select("""
            SELECT m.member_object_id, o.object_id, o.name, o.image_url,
                   v.visit_id, v.attraction_id, a.title AS attraction_name, v.visited_at,
                   r.record_id, r.title, r.content
            FROM member_objects m JOIN island_objects o ON o.object_id = m.object_id
            LEFT JOIN reward_histories h ON h.member_object_id = m.member_object_id AND h.member_id = m.member_id
            LEFT JOIN visit_records v ON v.visit_id = h.visit_id AND v.member_id = m.member_id
            LEFT JOIN attractions a ON a.attraction_id = v.attraction_id
            LEFT JOIN travel_records r ON r.visit_id = v.visit_id AND r.deleted_at IS NULL
            WHERE m.member_id = #{memberId} AND m.member_object_id = #{memberObjectId}
            """)
    MemoryRow findMemory(@Param("memberId") long memberId, @Param("memberObjectId") long memberObjectId);

    @Select("SELECT photo_id, image_url FROM travel_photos WHERE record_id = #{recordId} ORDER BY display_order, photo_id")
    List<Photo> findPhotos(long recordId);

    @Select("""
            SELECT o.object_id, o.name, o.image_url, o.category, o.width, o.height,
                   EXISTS (SELECT 1 FROM member_objects m WHERE m.member_id = #{memberId} AND m.object_id = o.object_id) AS collected
            FROM island_objects o WHERE o.is_active = TRUE ORDER BY o.object_id
            """)
    List<Collectible> findCollectibles(long memberId);

    @Select("""
            SELECT r.object_id, r.attraction_id, a.title AS attraction_name, r.type_id, r.condition_type
            FROM attraction_rewards r JOIN island_objects o ON o.object_id = r.object_id AND o.is_active = TRUE
            LEFT JOIN attractions a ON a.attraction_id = r.attraction_id
            WHERE r.is_active = TRUE AND (r.attraction_id IS NULL OR a.is_active = TRUE)
            ORDER BY r.reward_id
            """)
    List<Acquisition> findAcquisitions();

    record MemoryRow(long memberObjectId, long objectId, String name, String imageUrl, Long visitId,
                     Long attractionId, String attractionName, Instant visitedAt, Long recordId, String title, String content) {}
    record Photo(long photoId, String imageUrl) {}
    record Collectible(long objectId, String name, String imageUrl, String category, int width, int height, boolean collected) {}
    record Acquisition(long objectId, Long attractionId, String attractionName, Integer typeId, String conditionType) {}

    record Item(long memberObjectId, long objectId, String name, String category, String imageUrl, int width, int height,
                boolean rotatable, boolean placed, Instant acquiredAt) {}
}
