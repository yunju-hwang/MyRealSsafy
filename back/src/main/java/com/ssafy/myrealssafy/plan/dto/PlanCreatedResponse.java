package com.ssafy.myrealssafy.plan.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record PlanCreatedResponse(long planId, String title, long regionId, LocalDate startDate, LocalDate endDate,
                                  int travelerCount, BigDecimal budget, String description, String transportType,
                                  boolean isPublic, String status, int version, List<TravelDay> days) {
    public record TravelDay(int dayNumber, LocalDate travelDate) {}
}
