package com.ssafy.myrealssafy.attraction.mapper;

import com.ssafy.myrealssafy.attraction.dto.AttractionSearch;
import com.ssafy.myrealssafy.attraction.dto.AttractionSummary;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AttractionCatalogMapper {

    List<Region> findRegions(@Param("parentRegionId") Long parentRegionId);

    List<AttractionType> findTypes();

    long count(@Param("search") AttractionSearch search);

    List<AttractionSummary> findPage(@Param("search") AttractionSearch search, @Param("memberId") Long memberId);

    record Region(long regionId, Long parentRegionId, String regionCode, String regionName, int regionLevel) {}

    record AttractionType(int typeId, String typeName, String description) {}
}
