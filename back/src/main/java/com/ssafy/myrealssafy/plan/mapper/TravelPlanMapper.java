package com.ssafy.myrealssafy.plan.mapper;

import com.ssafy.myrealssafy.plan.dto.PlanCreateRequest;
import com.ssafy.myrealssafy.plan.dto.PlanPatchRequest;
import com.ssafy.myrealssafy.plan.dto.PlanItemCreateRequest;
import com.ssafy.myrealssafy.plan.dto.PlanCreatedResponse.TravelDay;
import com.ssafy.myrealssafy.plan.dto.TravelPlanView.ExpenseTotals;
import com.ssafy.myrealssafy.plan.dto.TravelPlanView.Item;
import com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status;
import com.ssafy.myrealssafy.plan.dto.TravelPlanView.Summary;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface TravelPlanMapper {
    boolean regionExists(long regionId);

    void insertPlan(PlanInsert plan);

    int insertDays(@Param("planId") long planId, @Param("days") List<TravelDay> days);

    long countOwnedPlans(@Param("memberId") long memberId, @Param("status") Status status);

    List<Summary> findOwnedPlans(@Param("memberId") long memberId, @Param("status") Status status,
                                 @Param("descending") boolean descending, @Param("size") int size,
                                 @Param("offset") long offset);

    Summary findPlan(@Param("planId") long planId);

    boolean isOwner(@Param("planId") long planId, @Param("memberId") long memberId);

    String findSharedRole(@Param("planId") long planId, @Param("memberId") long memberId);

    List<DayRow> findDays(@Param("planId") long planId);

    List<Item> findItems(@Param("planId") long planId);

    ExpenseTotals sumExpenses(@Param("planId") long planId);

    PlanWriteState lockPlan(@Param("planId") long planId);

    int patchPlan(@Param("planId") long planId, @Param("request") PlanPatchRequest request,
                  @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    boolean hasOccupiedDaysOutside(@Param("planId") long planId,
                                  @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    void deleteDaysOutside(@Param("planId") long planId,
                           @Param("startDate") LocalDate startDate, @Param("endDate") LocalDate endDate);

    void offsetDayNumbers(@Param("planId") long planId, @Param("offset") int offset);

    void renumberDays(@Param("planId") long planId, @Param("startDate") LocalDate startDate);

    int hidePlan(@Param("planId") long planId);

    boolean containsDay(@Param("planId") long planId, @Param("dayId") long dayId);

    boolean activeAttractionExists(@Param("attractionId") long attractionId);

    int lastVisitOrder(@Param("dayId") long dayId);

    void shiftOrdersForInsert(@Param("dayId") long dayId, @Param("visitOrder") int visitOrder);

    int insertItem(ItemInsert item);

    ItemPosition lockItem(@Param("planId") long planId, @Param("itemId") long itemId);

    boolean hasVisitRecord(@Param("itemId") long itemId);

    int replaceWithIndoorAttraction(@Param("itemId") long itemId, @Param("beforeId") long beforeId,
                                    @Param("afterId") long afterId);

    int deleteItem(@Param("itemId") long itemId);

    void shiftOrdersAfterDelete(@Param("dayId") long dayId, @Param("visitOrder") int visitOrder);

    int advanceVersion(@Param("planId") long planId, @Param("version") int version);

    List<OrderedItem> lockOrderedItems(@Param("dayId") long dayId);

    int moveItemOrdersTemporarily(@Param("dayId") long dayId, @Param("offset") int offset,
                                  @Param("changes") List<OrderChange> changes);

    int applyItemOrders(@Param("dayId") long dayId, @Param("changes") List<OrderChange> changes);

    record OrderedItem(long itemId, int visitOrder, boolean visited) {}

    record OrderChange(long itemId, int visitOrder) {}

    record ItemPosition(long dayId, int visitOrder) {}

    final class ItemInsert {
        private final long dayId;
        private final PlanItemCreateRequest request;
        private Long itemId;

        public ItemInsert(long dayId, PlanItemCreateRequest request) {
            this.dayId = dayId;
            this.request = request;
        }

        public long getDayId() { return dayId; }
        public PlanItemCreateRequest getRequest() { return request; }
        public Long getItemId() { return itemId; }
        public void setItemId(Long itemId) { this.itemId = itemId; }
    }

    List<RouteStop> findRouteStops(@Param("dayId") long dayId);

    record RouteStop(long itemId, long attractionId, String name, BigDecimal latitude, BigDecimal longitude,
                     boolean visited) {}

    int changeStatus(@Param("planId") long planId, @Param("status") Status status, @Param("version") int version);

    int changeVisibility(@Param("planId") long planId, @Param("isPublic") boolean isPublic,
                         @Param("version") int version);

    int copyItems(@Param("sourcePlanId") long sourcePlanId, @Param("targetPlanId") long targetPlanId);

    record PlanWriteState(long memberId, LocalDate startDate, LocalDate endDate, int version, Status status) {}

    record DayRow(long dayId, int dayNumber, LocalDate travelDate, String memo) {}

    final class PlanInsert {
        private final long memberId;
        private final PlanCreateRequest request;
        private Long planId;

        public PlanInsert(long memberId, PlanCreateRequest request) {
            this.memberId = memberId;
            this.request = request;
        }

        public long getMemberId() { return memberId; }
        public PlanCreateRequest getRequest() { return request; }
        public Long getPlanId() { return planId; }
        public void setPlanId(Long planId) { this.planId = planId; }
    }
}
