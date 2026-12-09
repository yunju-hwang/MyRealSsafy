package com.ssafy.myrealssafy.admin;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
interface AdminAttractionMapper {
    String SELECT = """
            SELECT attraction_id, content_id, region_id, type_id, title, address, latitude, longitude,
                   description, indoor_type, is_active, created_at, updated_at FROM attractions
            """;
    String FILTER = """
            <where>
                <if test="active != null">is_active = #{active}</if>
                <if test="keyword != null">AND LOCATE(#{keyword}, title) &gt; 0</if>
            </where>
            """;

    @Select("<script>SELECT COUNT(*) FROM attractions " + FILTER + "</script>")
    long count(@Param("active") Boolean active, @Param("keyword") String keyword);

    @Select("<script>" + SELECT + FILTER + """
            ORDER BY <choose>
               <when test="descending">created_at DESC, attraction_id DESC</when>
               <otherwise>created_at ASC, attraction_id ASC</otherwise>
            </choose> LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<Row> list(@Param("active") Boolean active, @Param("keyword") String keyword,
                   @Param("descending") boolean descending, @Param("size") int size, @Param("offset") long offset);

    @Select(SELECT + " WHERE attraction_id = #{id}")
    Row find(long id);

    @Select(SELECT + " WHERE attraction_id = #{id} FOR UPDATE")
    Row lock(long id);

    @Select("SELECT EXISTS(SELECT 1 FROM regions WHERE region_id = #{id})")
    boolean regionExists(long id);

    @Select("SELECT EXISTS(SELECT 1 FROM attraction_types WHERE type_id = #{id})")
    boolean typeExists(int id);

    @Insert("""
            INSERT INTO attractions (content_id, region_id, type_id, title, address, latitude, longitude,
                                     description, indoor_type, is_active)
            VALUES (#{data.contentId}, #{data.regionId}, #{data.typeId}, TRIM(#{data.title}), #{data.address},
                    #{data.latitude}, #{data.longitude}, #{data.description}, #{data.indoorType}, #{data.isActive})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "attraction_id")
    int insert(NewAttraction row);

    @Update("""
            <script>
            UPDATE attractions
            <set>
                <if test="data.regionId != null">region_id = #{data.regionId},</if>
                <if test="data.typeId != null">type_id = #{data.typeId},</if>
                <if test="data.title != null">title = TRIM(#{data.title}),</if>
                <if test="data.address != null">address = #{data.address},</if>
                <if test="data.latitude != null">latitude = #{data.latitude},</if>
                <if test="data.longitude != null">longitude = #{data.longitude},</if>
                <if test="data.description != null">description = #{data.description},</if>
                <if test="data.indoorType != null">indoor_type = #{data.indoorType},</if>
                <if test="data.isActive != null">is_active = #{data.isActive},</if>
                updated_at = CURRENT_TIMESTAMP
            </set>
            WHERE attraction_id = #{id}
            </script>
            """)
    void update(@Param("id") long id, @Param("data") AdminAttractionController.Write data);

    @Update("UPDATE attractions SET is_active = #{active} WHERE attraction_id = #{id}")
    void setActive(@Param("id") long id, @Param("active") boolean active);

    record Row(long attractionId, long contentId, long regionId, int typeId, String title, String address,
               BigDecimal latitude, BigDecimal longitude, String description, String indoorType, boolean isActive,
               Instant createdAt, Instant updatedAt) {}

    class NewAttraction {
        public Long id;
        public final AdminAttractionController.Write data;
        NewAttraction(AdminAttractionController.Write data) { this.data = data; }
    }
}
