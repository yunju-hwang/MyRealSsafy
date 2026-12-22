package com.ssafy.myrealssafy.weather;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Param;

@Mapper
interface WeatherMonitoringMapper {
    @Select("""
            SELECT p.plan_id, i.item_id, a.attraction_id, d.travel_date, i.start_time,
                   a.latitude, a.longitude, a.indoor_type
            FROM travel_plans p
            JOIN members m ON m.member_id = p.member_id
            JOIN travel_days d ON d.plan_id = p.plan_id
            JOIN travel_plan_items i ON i.day_id = d.day_id
            JOIN attractions a ON a.attraction_id = i.attraction_id
            WHERE p.status IN ('DRAFT', 'CONFIRMED', 'IN_PROGRESS') AND p.deleted_at IS NULL
              AND m.status = 'ACTIVE' AND a.is_active = TRUE AND i.status = 'PLANNED'
              AND p.start_date <= #{windowEnd} AND p.end_date >= #{today}
              AND d.travel_date BETWEEN #{today} AND #{forecastEnd}
            ORDER BY p.plan_id, i.item_id
            """)
    List<Target> findTargets(@Param("today") LocalDate today, @Param("windowEnd") LocalDate windowEnd,
                             @Param("forecastEnd") LocalDate forecastEnd);

    record Target(long planId, long itemId, long attractionId, LocalDate travelDate, LocalTime startTime,
                  BigDecimal latitude, BigDecimal longitude, String indoorType) {}
}
