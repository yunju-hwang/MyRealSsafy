package com.ssafy.myrealssafy.visit;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
interface RegionArrivalMapper {
    @Select("""
            SELECT r.region_code, r.region_name, m.member_object_id, o.object_id, o.name, o.image_url
            FROM region_arrival_claims c
            JOIN region_arrival_rewards r ON r.region_code = c.region_code
            JOIN member_objects m ON m.member_object_id = c.member_object_id AND m.member_id = c.member_id
            JOIN island_objects o ON o.object_id = m.object_id
            WHERE c.member_id = #{memberId} AND c.region_code = #{regionCode}
            """)
    Claim findClaim(@Param("memberId") long memberId, @Param("regionCode") String regionCode);

    @Select("""
            SELECT r.region_code, r.region_name, o.object_id, o.name, o.image_url FROM region_arrival_rewards r
            JOIN island_objects o ON o.object_id = r.object_id AND o.is_active = TRUE
            WHERE r.region_code = #{regionCode}
            """)
    AvailableReward findReward(String regionCode);

    @Insert("""
            INSERT INTO region_arrival_alerts (member_id, region_code) VALUES (#{memberId}, #{regionCode})
            """)
    void insertAlert(@Param("memberId") long memberId, @Param("regionCode") String regionCode);

    @Select("SELECT EXISTS(SELECT 1 FROM region_arrival_alerts WHERE member_id = #{memberId} AND region_code = #{regionCode})")
    boolean hasAlert(@Param("memberId") long memberId, @Param("regionCode") String regionCode);

    @Insert("INSERT INTO member_objects (member_id, object_id) VALUES (#{memberId}, #{objectId})")
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "member_object_id")
    int insertObject(InventoryInsert object);

    @Insert("INSERT INTO region_arrival_claims (member_id, region_code, member_object_id) VALUES (#{memberId}, #{regionCode}, #{id})")
    int insertClaim(@Param("memberId") long memberId, @Param("regionCode") String regionCode, @Param("id") long id);

    class InventoryInsert {
        final long memberId;
        final long objectId;
        Long id;

        InventoryInsert(long memberId, long objectId) {
            this.memberId = memberId;
            this.objectId = objectId;
        }
    }

    record Claim(String regionCode, String regionName, long memberObjectId, long objectId, String name, String imageUrl) {}
    record AvailableReward(String regionCode, String regionName, long objectId, String name, String imageUrl) {}
}
