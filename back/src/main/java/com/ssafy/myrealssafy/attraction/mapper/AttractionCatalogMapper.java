package com.ssafy.myrealssafy.attraction.mapper;

import com.ssafy.myrealssafy.attraction.dto.AttractionSearch;
import com.ssafy.myrealssafy.attraction.dto.AttractionSummary;
import java.math.BigDecimal;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface AttractionCatalogMapper {

    List<Region> findRegions(@Param("parentRegionId") Long parentRegionId);

    @Select("SELECT region_id, parent_region_id, region_code, region_name, region_level FROM regions WHERE region_id = #{regionId}")
    Region findRegion(@Param("regionId") long regionId);

    List<AttractionType> findTypes();

    long count(@Param("search") AttractionSearch search);

    List<AttractionSummary> findPage(@Param("search") AttractionSearch search, @Param("memberId") Long memberId);

    DetailRow findDetail(@Param("attractionId") long attractionId, @Param("memberId") Long memberId);

    List<String> findImageUrls(@Param("attractionId") long attractionId);

    List<NearbyCandidate> findNearbyCandidates(@Param("minLatitude") double minLatitude,
            @Param("maxLatitude") double maxLatitude, @Param("typeId") Long typeId);

    record NearbyCandidate(long attractionId, String name, BigDecimal latitude, BigDecimal longitude) {}

    int insertBookmark(@Param("memberId") long memberId, @Param("attractionId") long attractionId);

    void deleteBookmark(@Param("memberId") long memberId, @Param("attractionId") long attractionId);

    long countBookmarks(@Param("memberId") long memberId);

    List<AttractionSummary> findBookmarks(@Param("memberId") long memberId, @Param("size") int size,
            @Param("offset") long offset, @Param("descending") boolean descending);

    List<RecommendationRow> findRecommendations(@Param("regionId") Long regionId, @Param("typeId") Integer typeId,
            @Param("scores") Map<Integer, Integer> scores, @Param("size") int size);

    List<ContentLink> findIdsByContentIds(@Param("contentIds") List<Long> contentIds);

    List<RecommendationRow> findBookmarkedRecommendations(@Param("memberId") long memberId, @Param("regionId") long regionId);

    record RecommendationRow(long attractionId, String name, int typeId, String address,
                             BigDecimal latitude, BigDecimal longitude, int score, long popularity,
                             Integer hubRank, Integer landmarkPriority, String environmentType) {
        public RecommendationRow(long attractionId, String name, int typeId, String address,
                                 BigDecimal latitude, BigDecimal longitude, int score, long popularity) {
            this(attractionId, name, typeId, address, latitude, longitude, score, popularity, null, null, "UNKNOWN");
        }
    }

    record DetailRow(long attractionId, String name, long regionId, String regionName, int typeId, String typeName,
                     String address, String detailAddress, BigDecimal latitude, BigDecimal longitude,
                     String description, String telephone, String homepageUrl, String environmentType,
                     boolean bookmarked, long contentId) {}

    record ContentLink(long attractionId, long contentId) {}

    record Region(long regionId, Long parentRegionId, String regionCode, String regionName, int regionLevel) {}

    record AttractionType(int typeId, String typeName, String description) {}
}
