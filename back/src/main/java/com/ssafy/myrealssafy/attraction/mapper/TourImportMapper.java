package com.ssafy.myrealssafy.attraction.mapper;

import com.ssafy.myrealssafy.attraction.tour.TourAttraction;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface TourImportMapper {
    void upsertRegion(@Param("code") String code, @Param("name") String name, @Param("parentId") Long parentId);
    long findRegionId(String code);
    void upsertType(@Param("id") int id, @Param("name") String name);
    Long lockAttractionId(long contentId);
    void insert(@Param("row") TourAttraction row, @Param("regionId") long regionId);
    void update(@Param("row") TourAttraction row, @Param("regionId") long regionId);
    void addImageIfMissing(@Param("contentId") long contentId, @Param("url") String url);
}
