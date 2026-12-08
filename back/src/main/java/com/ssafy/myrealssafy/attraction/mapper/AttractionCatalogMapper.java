package com.ssafy.myrealssafy.attraction.mapper;

import com.ssafy.myrealssafy.attraction.dto.AttractionSearch;
import com.ssafy.myrealssafy.attraction.dto.AttractionSummary;
import java.math.BigDecimal;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AttractionCatalogMapper {

    List<Region> findRegions(@Param("parentRegionId") Long parentRegionId);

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

    record DetailRow(long attractionId, String name, long regionId, String regionName, int typeId, String typeName,
                     String address, String detailAddress, BigDecimal latitude, BigDecimal longitude,
                     String description, String telephone, String homepageUrl, String environmentType,
                     boolean bookmarked) {}

    record Region(long regionId, Long parentRegionId, String regionCode, String regionName, int regionLevel) {}

    record AttractionType(int typeId, String typeName, String description) {}
}
