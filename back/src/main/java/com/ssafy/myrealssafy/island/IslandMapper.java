package com.ssafy.myrealssafy.island;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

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

    @Select("""
            SELECT island_id, name, description, grid_width AS width, grid_height AS height, theme, is_public, version
            FROM islands WHERE member_id = #{memberId} FOR UPDATE
            """)
    Island lockOwned(long memberId);

    @Select("""
            <script>
            SELECT m.member_object_id, o.width, o.height, o.is_rotatable AS rotatable
            FROM member_objects m JOIN island_objects o ON o.object_id = m.object_id
            WHERE m.member_id = #{memberId} AND m.member_object_id IN
            <foreach collection="ids" item="id" open="(" separator="," close=")">#{id}</foreach>
            </script>
            """)
    List<ObjectSize> findOwnedSizes(@Param("memberId") long memberId, @Param("ids") java.util.Set<Long> ids);

    @Delete("DELETE FROM island_placements WHERE island_id = #{islandId} AND member_id = #{memberId}")
    void deletePlacements(@Param("memberId") long memberId, @Param("islandId") long islandId);

    @Insert("""
            <script>
            INSERT INTO island_placements (island_id, member_id, member_object_id, position_x, position_y, rotation)
            VALUES
            <foreach collection="placements" item="p" separator=",">
                (#{islandId}, #{memberId}, #{p.memberObjectId}, #{p.gridX}, #{p.gridY}, #{p.rotation})
            </foreach>
            </script>
            """)
    int insertPlacements(@Param("memberId") long memberId, @Param("islandId") long islandId,
                         @Param("placements") List<PlacementSaveRequest.Item> placements);

    @Update("""
            UPDATE islands SET version = version + 1, updated_at = CURRENT_TIMESTAMP
            WHERE island_id = #{islandId} AND member_id = #{memberId} AND version = #{expectedVersion}
            """)
    int bumpVersion(@Param("memberId") long memberId, @Param("islandId") long islandId,
                    @Param("expectedVersion") int expectedVersion);

    @Select("SELECT updated_at FROM islands WHERE island_id = #{islandId} AND member_id = #{memberId}")
    Instant findUpdatedAt(@Param("memberId") long memberId, @Param("islandId") long islandId);

    @Update("""
            UPDATE islands SET name = #{name}, is_public = #{publicIsland}, version = version + 1
            WHERE island_id = #{islandId} AND member_id = #{memberId} AND version = #{version}
            """)
    int updateInfo(@Param("islandId") long islandId, @Param("memberId") long memberId,
                   @Param("name") String name, @Param("publicIsland") boolean publicIsland, @Param("version") int version);

    String SHARED_COLUMNS = """
            SELECT i.island_id, i.member_id, i.name, i.description, i.grid_width AS width, i.grid_height AS height,
                   i.theme, i.is_public, i.version
            FROM islands i JOIN members m ON m.member_id = i.member_id
            WHERE m.status = 'ACTIVE' AND
            """;

    @Select(SHARED_COLUMNS + " i.island_id = #{islandId}")
    SharedIsland findById(@Param("islandId") long islandId);

    @Select(SHARED_COLUMNS + " i.member_id = #{memberId}")
    SharedIsland findByMember(@Param("memberId") long memberId);

    @Select(SHARED_COLUMNS + " i.island_id = #{islandId} FOR UPDATE")
    SharedIsland lockById(@Param("islandId") long islandId);

    @Select("""
            SELECT COUNT(*) AS like_count, COALESCE(MAX(member_id = #{viewerId,jdbcType=BIGINT}), 0) AS liked
            FROM island_likes WHERE island_id = #{islandId}
            """)
    Likes findLikes(@Param("islandId") long islandId, @Param("viewerId") Long viewerId);

    @Insert("""
            INSERT INTO island_likes (island_id, member_id) VALUES (#{islandId}, #{memberId})
            ON DUPLICATE KEY UPDATE island_like_id = island_like_id
            """)
    void addLike(@Param("islandId") long islandId, @Param("memberId") long memberId);

    @Delete("DELETE FROM island_likes WHERE island_id = #{islandId} AND member_id = #{memberId}")
    void removeLike(@Param("islandId") long islandId, @Param("memberId") long memberId);

    record SharedIsland(long islandId, long memberId, String name, String description, int width, int height,
                        String theme, boolean isPublic, int version) {}

    record Likes(long likeCount, boolean liked) {}

    record ObjectSize(long memberObjectId, int width, int height, boolean rotatable) {}

    record Island(long islandId, String name, String description, int width, int height, String theme,
                  boolean isPublic, int version) {}

    record Placement(long placementId, long memberObjectId, long objectId, String name, String imageUrl,
                     int width, int height, int gridX, int gridY, int rotation) {}
}
