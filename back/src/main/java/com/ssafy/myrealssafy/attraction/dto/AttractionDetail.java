package com.ssafy.myrealssafy.attraction.dto;

import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper.DetailRow;
import com.ssafy.myrealssafy.attraction.tour.TourAttractionSchedule.Schedule;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record AttractionDetail(long attractionId, String name, long regionId, String regionName,
                               int typeId, String typeName, String address, String detailAddress,
                               BigDecimal latitude, BigDecimal longitude, String description,
                               String telephone, String homepageUrl, String environmentType,
                               List<String> imageUrls, boolean bookmarked, LocalDate eventStartDate,
                               LocalDate eventEndDate, String operatingHours) {

    public static AttractionDetail from(DetailRow row, List<String> imageUrls, Schedule schedule) {
        return new AttractionDetail(row.attractionId(), row.name(), row.regionId(), row.regionName(),
                row.typeId(), row.typeName(), row.address(), row.detailAddress(), row.latitude(), row.longitude(),
                row.description(), row.telephone(), row.homepageUrl(), row.environmentType(), imageUrls, row.bookmarked(),
                schedule.eventStartDate(), schedule.eventEndDate(), schedule.operatingHours());
    }
}
