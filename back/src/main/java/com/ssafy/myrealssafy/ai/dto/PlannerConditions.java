package com.ssafy.myrealssafy.ai.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** origin은 "서울 강남구"처럼 시·군·구나 역 수준의 출발지이고, budgetUndecided는 예산을 정하지 않겠다고 답한 경우다. nights는 "3박 4일"의 3이다. */
public record PlannerConditions(Long regionId, LocalDate startDate, LocalDate endDate, Integer travelerCount,
                                BigDecimal budget, String transportType, List<String> preferences,
                                String origin, Boolean roundTrip, LocalTime departureTime, Boolean budgetUndecided,
                                Integer nights) {
    public PlannerConditions(Long regionId, LocalDate startDate, LocalDate endDate, Integer travelerCount,
                             BigDecimal budget, String transportType, List<String> preferences) {
        this(regionId, startDate, endDate, travelerCount, budget, transportType, preferences, null, null, null, null, null);
    }

    public PlannerConditions merge(PlannerConditions update) {
        var start = update.startDate == null ? startDate : update.startDate;
        var end = update.endDate == null ? endDate : update.endDate;
        // 종료일을 직접 말하면 이전 기간을 잊고, 기간을 말했거나 시작일만 바꾸면 기간으로 종료일을 계산한다.
        var stay = update.nights != null ? update.nights : update.endDate != null ? null : nights;
        if (stay != null && start != null) end = start.plusDays(stay);
        return new PlannerConditions(
                update.regionId == null ? regionId : update.regionId,
                start, end,
                update.travelerCount == null ? travelerCount : update.travelerCount,
                update.budget == null ? budget : update.budget,
                update.transportType == null ? transportType : update.transportType,
                update.preferences == null ? preferences : update.preferences,
                update.origin == null || update.origin.isBlank() ? origin : update.origin.strip(),
                update.roundTrip == null ? roundTrip : update.roundTrip,
                update.departureTime == null ? departureTime : update.departureTime,
                update.budgetUndecided == null ? budgetUndecided : update.budgetUndecided, stay);
    }
}
