package com.ssafy.myrealssafy.plan.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public final class TravelPlanView {
    private TravelPlanView() {}

    public enum Status { DRAFT, CONFIRMED, IN_PROGRESS, COMPLETED, CANCELLED }

    public record Summary(long planId, long regionId, String regionName, String title, String description,
                          LocalDate startDate, LocalDate endDate, int travelerCount, BigDecimal budget,
                          String transportType, boolean isPublic, Status status, int version) {}

    public record Page(List<Summary> content, int page, int size, long totalElements, long totalPages,
                       boolean hasNext) {}

    public record Detail(long planId, long regionId, String regionName, String title, String description,
                         LocalDate startDate, LocalDate endDate, int travelerCount, BigDecimal budget,
                         String transportType, boolean isPublic, Status status, int version,
                         List<Day> days, ExpenseTotals expenseTotals) {
        public static Detail from(Summary plan, List<Day> days, ExpenseTotals totals) {
            return new Detail(plan.planId(), plan.regionId(), plan.regionName(), plan.title(), plan.description(),
                    plan.startDate(), plan.endDate(), plan.travelerCount(), plan.budget(), plan.transportType(),
                    plan.isPublic(), plan.status(), plan.version(), days, totals);
        }
    }

    public record Day(long dayId, int dayNumber, LocalDate travelDate, String memo, List<Item> items) {}

    public record Item(long itemId, long dayId, long attractionId, String attractionName, String environmentType,
                       int visitOrder, LocalTime startTime, LocalTime endTime, Integer stayMinutes,
                       BigDecimal estimatedCost, String memo, String status) {}

    public record ExpenseTotals(BigDecimal estimatedTotal, BigDecimal actualTotal) {}
}
