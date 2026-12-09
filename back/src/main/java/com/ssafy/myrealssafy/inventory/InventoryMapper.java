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

    record Item(long memberObjectId, long objectId, String name, String category, String imageUrl, int width, int height,
                boolean rotatable, boolean placed, Instant acquiredAt) {}
}
