package com.ssafy.myrealssafy.ai.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

public record PlannerConditions(Long regionId, LocalDate startDate, LocalDate endDate, Integer travelerCount,
                                BigDecimal budget, String transportType, List<String> preferences) {
    public PlannerConditions merge(PlannerConditions update) {
        return new PlannerConditions(
                update.regionId == null ? regionId : update.regionId,
                update.startDate == null ? startDate : update.startDate,
                update.endDate == null ? endDate : update.endDate,
                update.travelerCount == null ? travelerCount : update.travelerCount,
                update.budget == null ? budget : update.budget,
                update.transportType == null ? transportType : update.transportType,
                update.preferences == null ? preferences : update.preferences);
    }
}
