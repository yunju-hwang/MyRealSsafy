package com.ssafy.myrealssafy.admin;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
interface AdminRewardMapper {
    String OBJECT = """
            SELECT object_id, object_code, name, description, category, rarity, image_url, width, height,
                   is_rotatable, is_active, created_at, updated_at FROM island_objects
            """;
    String RULE = """
            SELECT reward_id, attraction_id, type_id, object_id, condition_type, is_active, created_at, updated_at
            FROM attraction_rewards
            """;
    @Select("SELECT COUNT(*) FROM island_objects")
    long countObjects();

    @Select("<script>" + OBJECT + """
            ORDER BY <choose>
                <when test="descending">created_at DESC, object_id DESC</when>
                <otherwise>created_at ASC, object_id ASC</otherwise>
            </choose> LIMIT #{size} OFFSET #{offset}</script>
            """)
    List<ObjectRow> objects(@Param("descending") boolean descending, @Param("size") int size, @Param("offset") long offset);

    @Select(OBJECT + " WHERE object_id = #{id} FOR UPDATE")
    ObjectRow lockObject(long id);

    @Select(OBJECT + " WHERE object_id = #{id}")
    ObjectRow findObject(long id);

    @Select("SELECT EXISTS(SELECT 1 FROM member_objects WHERE object_id = #{id})")
    boolean isOwned(long id);

    @Insert("""
            INSERT INTO island_objects (object_code, name, description, category, rarity, image_url,
                                        width, height, is_rotatable, is_active)
            VALUES (#{data.objectCode}, #{data.name}, #{data.description}, #{data.category}, #{data.rarity},
                    #{data.imageUrl}, #{data.width}, #{data.height}, #{data.isRotatable}, #{data.isActive})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "object_id")
    int insertObject(NewObject row);

    @Update("""
            UPDATE island_objects SET object_code = #{data.objectCode}, name = #{data.name}, description = #{data.description},
                category = #{data.category}, rarity = #{data.rarity}, image_url = #{data.imageUrl}, width = #{data.width},
                height = #{data.height}, is_rotatable = #{data.isRotatable}, is_active = #{data.isActive}
            WHERE object_id = #{id}
            """)
    void updateObject(@Param("id") long id, @Param("data") AdminRewardController.ObjectRequest data);

    @Select("SELECT COUNT(*) FROM attraction_rewards")
    long countRules();

    @Select("<script>" + RULE + """
            ORDER BY <choose>
                <when test="descending">created_at DESC, reward_id DESC</when>
                <otherwise>created_at ASC, reward_id ASC</otherwise>
            </choose> LIMIT #{size} OFFSET #{offset}</script>
            """)
    List<RuleRow> rules(@Param("descending") boolean descending, @Param("size") int size, @Param("offset") long offset);

    @Select(RULE + " WHERE reward_id = #{id} FOR UPDATE")
    RuleRow lockRule(long id);

    @Select(RULE + " WHERE reward_id = #{id}")
    RuleRow findRule(long id);

    @Select("SELECT EXISTS(SELECT 1 FROM reward_histories WHERE reward_id = #{id})")
    boolean hasGrants(long id);

    @Select("SELECT EXISTS(SELECT 1 FROM attractions WHERE attraction_id = #{id})")
    boolean attractionExists(long id);

    @Select("SELECT EXISTS(SELECT 1 FROM attraction_types WHERE type_id = #{id})")
    boolean typeExists(int id);

    @Insert("""
            INSERT INTO attraction_rewards (attraction_id, type_id, object_id, condition_type, is_active)
            VALUES (#{data.attractionId}, #{data.typeId}, #{data.objectId}, 'FIRST_VISIT', #{data.isActive})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "reward_id")
    int insertRule(NewRule row);

    @Update("""
            UPDATE attraction_rewards SET attraction_id = #{data.attractionId}, type_id = #{data.typeId},
                object_id = #{data.objectId}, is_active = #{data.isActive}
            WHERE reward_id = #{id}
            """)
    void updateRule(@Param("id") long id, @Param("data") AdminRewardController.RuleRequest data);

    record ObjectRow(long objectId, String objectCode, String name, String description, String category,
                     AdminRewardController.Rarity rarity, String imageUrl, int width, int height,
                     boolean isRotatable, boolean isActive, Instant createdAt, Instant updatedAt) {}
    record RuleRow(long rewardId, Long attractionId, Integer typeId, long objectId,
                   String conditionType, boolean isActive, Instant createdAt, Instant updatedAt) {}
    class NewObject {
        public Long id;
        public final AdminRewardController.ObjectRequest data;
        NewObject(AdminRewardController.ObjectRequest data) { this.data = data; }
    }
    class NewRule {
        public Long id;
        public final AdminRewardController.RuleRequest data;
        NewRule(AdminRewardController.RuleRequest data) { this.data = data; }
    }
}
