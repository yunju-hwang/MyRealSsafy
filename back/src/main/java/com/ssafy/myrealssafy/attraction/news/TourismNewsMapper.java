package com.ssafy.myrealssafy.attraction.news;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
interface TourismNewsMapper {
    String FILTER = "<where><if test='regionId != null'>region_id = #{regionId}</if></where>";

    @Select("<script>SELECT COUNT(*) FROM tourism_news " + FILTER + "</script>")
    long count(@Param("regionId") Long regionId);

    @Select("""
            <script>
            SELECT news_id, region_id, title, summary, source_name, source_url, thumbnail_url, published_at, collected_at
            FROM tourism_news
            """ + FILTER + """
            ORDER BY COALESCE(published_at, collected_at) DESC, news_id DESC
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<News> list(@Param("regionId") Long regionId, @Param("size") int size, @Param("offset") long offset);

    record News(long newsId, Long regionId, String title, String summary, String sourceName, String sourceUrl,
                String thumbnailUrl, Instant publishedAt, Instant collectedAt) {}
}
