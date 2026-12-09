package com.ssafy.myrealssafy.island;

import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
interface IslandMapper {
    @Select("""
            SELECT island_id, name, description, grid_width AS width, grid_height AS height, theme, is_public, version
            FROM islands
            WHERE member_id = #{memberId}
            """)
    Island findOwned(long memberId);

    @Select("""
            SELECT p.placement_id, p.member_object_id, o.object_id, o.name, o.image_url, o.width, o.height,
                   p.position_x AS grid_x, p.position_y AS grid_y, p.rotation
            FROM island_placements p
            JOIN member_objects m ON m.member_object_id = p.member_object_id AND m.member_id = p.member_id
            JOIN island_objects o ON o.object_id = m.object_id
            WHERE p.island_id = #{islandId} AND p.member_id = #{memberId}
            ORDER BY p.placement_id
            """)
    List<Placement> findPlacements(@Param("memberId") long memberId, @Param("islandId") long islandId);

    record Island(long islandId, String name, String description, int width, int height, String theme,
                  boolean isPublic, int version) {}

    record Placement(long placementId, long memberObjectId, long objectId, String name, String imageUrl,
                     int width, int height, int gridX, int gridY, int rotation) {}
}
