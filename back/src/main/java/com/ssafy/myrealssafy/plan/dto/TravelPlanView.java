package com.ssafy.myrealssafy.plan.dto;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

public final class TravelPlanView {
    private TravelPlanView() {}

    public enum Status { DRAFT, CONFIRMED, IN_PROGRESS, COMPLETED, CANCELLED }

    public record Summary(long planId, String authorNickname, long regionId, String regionName, String title, String description,
                          LocalDate startDate, LocalDate endDate, int travelerCount, BigDecimal budget,
                          String transportType, boolean isPublic, Status status, int version) {}

    public record Page(List<Summary> content, int page, int size, long totalElements, long totalPages,
                       boolean hasNext) {}

    public record Detail(long planId, String authorNickname, long regionId, String regionName, String title, String description,
                         LocalDate startDate, LocalDate endDate, int travelerCount, BigDecimal budget,
                         String transportType, boolean isPublic, Status status, int version,
                         List<Day> days, ExpenseTotals expenseTotals, Progress progress, boolean isOwner, boolean canEdit) {
        public static Detail from(Summary plan, List<Day> days, ExpenseTotals totals, boolean isOwner) {
            return from(plan, days, totals, isOwner, isOwner);
        }

        public static Detail from(Summary plan, List<Day> days, ExpenseTotals totals, boolean isOwner, boolean canEdit) {
            var items = days.stream().flatMap(day -> day.items().stream()).toList();
            return new Detail(plan.planId(), plan.authorNickname(), plan.regionId(), plan.regionName(), plan.title(), plan.description(),
                    plan.startDate(), plan.endDate(), plan.travelerCount(), plan.budget(), plan.transportType(),
                    plan.isPublic(), plan.status(), plan.version(), days, totals, Progress.from(items), isOwner, canEdit);
        }
    }

    public record Day(long dayId, int dayNumber, LocalDate travelDate, String memo, List<Item> items) {}

    public record Item(long itemId, long dayId, long attractionId, String attractionName, String environmentType,
                       int visitOrder, LocalTime startTime, LocalTime endTime, Integer stayMinutes,
                       BigDecimal estimatedCost, String memo, String status) {}

    public record Progress(long visitedCount, long totalCount, int percentage) {
        public static Progress from(List<Item> items) {
            long visited = items.stream().filter(item -> "VISITED".equals(item.status())).count();
            long planned = items.stream().filter(item -> "PLANNED".equals(item.status())).count();
            // 생략한 일정은 방문 대상에서 제외한다.
            long total = visited + planned;
            int percentage = total == 0 ? 0 : (int) Math.round(100.0 * visited / total);
            return new Progress(visited, total, percentage);
        }
    }

    public record ExpenseTotals(BigDecimal estimatedTotal, BigDecimal actualTotal) {}
}
