package com.ssafy.myrealssafy.plan.service;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.plan.dto.PlanCreateRequest;
import com.ssafy.myrealssafy.plan.dto.PlanPatchRequest;
import com.ssafy.myrealssafy.plan.dto.PlanStatusRequest;
import com.ssafy.myrealssafy.plan.dto.PlanVisibilityRequest;
import com.ssafy.myrealssafy.plan.dto.PlanItemCreateRequest;
import com.ssafy.myrealssafy.plan.dto.PlanItemOrderRequest;
import com.ssafy.myrealssafy.plan.dto.PlanCreatedResponse;
import com.ssafy.myrealssafy.plan.dto.PlanCreatedResponse.TravelDay;
import com.ssafy.myrealssafy.plan.dto.TravelPlanView.Day;
import com.ssafy.myrealssafy.plan.dto.TravelPlanView.Detail;
import com.ssafy.myrealssafy.plan.dto.TravelPlanView.Item;
import com.ssafy.myrealssafy.plan.dto.TravelPlanView.Page;
import com.ssafy.myrealssafy.plan.dto.TravelPlanView.Status;
import com.ssafy.myrealssafy.plan.dto.TravelPlanView.Summary;
import com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper;
import com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.PlanInsert;
import com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.ItemInsert;
import com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.OrderChange;
import com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.OrderedItem;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.function.Function;
import java.util.stream.IntStream;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TravelPlanService {
    private static final int MAX_TRAVEL_DAYS = 366;
    private static final ZoneId TRAVEL_ZONE = ZoneId.of("Asia/Seoul");

    private final TravelPlanMapper mapper;

    public TravelPlanService(TravelPlanMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional
    public PlanCreatedResponse create(long memberId, PlanCreateRequest request) {
        int dayCount = validateDateRange(request.startDate(), request.endDate());
        if (!mapper.regionExists(request.regionId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "REGION_NOT_FOUND", "여행 지역을 찾을 수 없습니다.");
        }

        String transportType = request.transportType() == null || request.transportType().isBlank()
                ? "CAR" : request.transportType().strip();
        var normalized = new PlanCreateRequest(request.title().strip(), request.regionId(), request.startDate(),
                request.endDate(), request.travelerCount(), request.budget(), request.description(),
                transportType, Boolean.TRUE.equals(request.isPublic()));
        var plan = new PlanInsert(memberId, normalized);
        mapper.insertPlan(plan);
        List<TravelDay> days = IntStream.range(0, dayCount)
                .mapToObj(index -> new TravelDay(index + 1, request.startDate().plusDays(index))).toList();
        // 날짜별 일정 저장이 실패하면 방금 생성한 여행 계획도 같은 트랜잭션에서 롤백한다.
        if (plan.getPlanId() == null || mapper.insertDays(plan.getPlanId(), days) != dayCount) {
            throw new IllegalStateException("여행 계획과 날짜별 일정을 저장하지 못했습니다.");
        }
        return new PlanCreatedResponse(plan.getPlanId(), normalized.title(), request.regionId(),
                request.startDate(), request.endDate(), request.travelerCount(), request.budget(), request.description(),
                transportType, Boolean.TRUE.equals(request.isPublic()), "DRAFT", 0, days);
    }

    @Transactional(readOnly = true)
    public Page list(long memberId, Status status, int page, int size, String sort) {
        boolean descending = switch (sort) {
            case "startDate,desc" -> true;
            case "startDate,asc" -> false;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "지원하지 않는 여행 계획 정렬 방식입니다.");
        };
        long offset = (long) page * size;
        long total = mapper.countOwnedPlans(memberId, status);
        List<Summary> content = offset < total
                ? mapper.findOwnedPlans(memberId, status, descending, size, offset) : List.of();
        long totalPages = total / size + (total % size == 0 ? 0 : 1);
        return new Page(content, page, size, total, totalPages, (long) page + 1 < totalPages);
    }

    @Transactional(readOnly = true)
    public Detail detail(Long memberId, long planId) {
        var plan = mapper.findPlan(planId);
        if (plan == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "PLAN_NOT_FOUND", "여행 계획을 찾을 수 없습니다.");
        }
        // 공개 여부와 소유권을 확인한 뒤 일정과 경비를 읽는다.
        boolean owner = memberId != null && mapper.isOwner(planId, memberId);
        String sharedRole = memberId == null || owner ? null : mapper.findSharedRole(planId, memberId);
        if (!plan.isPublic() && !owner && sharedRole == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "PLAN_FORBIDDEN", "여행 계획을 볼 권한이 없습니다.");
        }
        var itemsByDay = mapper.findItems(planId).stream().collect(Collectors.groupingBy(Item::dayId));
        var days = mapper.findDays(planId).stream().map(day ->
                new Day(day.dayId(), day.dayNumber(), day.travelDate(), day.memo(),
                        itemsByDay.getOrDefault(day.dayId(), List.of()))).toList();
        return Detail.from(plan, days, mapper.sumExpenses(planId), owner, owner || "EDITOR".equals(sharedRole));
    }

    @Transactional
    public PlanVersion patch(long memberId, long planId, PlanPatchRequest request) {
        var current = lockPlanVersion(memberId, planId, request.expectedVersion(), request.isPublic() != null);
        if (request.title() != null && request.title().isBlank()) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "여행 제목을 입력해 주세요.");
        }
        if (request.title() == null && request.description() == null && request.startDate() == null
                && request.endDate() == null && request.budget() == null && request.status() == null
                && request.isPublic() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "수정할 여행 계획 정보를 입력해 주세요.");
        }

        LocalDate start = request.startDate() == null ? current.startDate() : request.startDate();
        LocalDate end = request.endDate() == null ? current.endDate() : request.endDate();
        int dayCount = validateDateRange(start, end);
        if (request.status() != null) {
            validateStatusChange(current.status(), request.status(), start);
        }
        if (!start.equals(current.startDate()) || !end.equals(current.endDate())) {
            adjustDays(planId, start, end, dayCount);
        }
        if (mapper.patchPlan(planId, request, start, end) != 1) {
            throw versionConflict();
        }
        return new PlanVersion(planId, current.version() + 1);
    }

    @Transactional
    public PlanStatusChanged changeStatus(long memberId, long planId, PlanStatusRequest request) {
        var current = lockPlanVersion(memberId, planId, request.expectedVersion());
        if (current.status() == request.status()) {
            return new PlanStatusChanged(planId, current.status(), current.version());
        }
        validateStatusChange(current.status(), request.status(), current.startDate());
        if (mapper.changeStatus(planId, request.status(), current.version()) != 1) {
            throw versionConflict();
        }
        return new PlanStatusChanged(planId, request.status(), current.version() + 1);
    }

    @Transactional
    public PlanVisibility changeVisibility(long memberId, long planId, PlanVisibilityRequest request) {
        var current = lockPlanVersion(memberId, planId, request.expectedVersion(), true);
        int updated = mapper.changeVisibility(planId, request.isPublic(), current.version());
        String detailPath = request.isPublic() ? "/api/v1/plans/" + planId : null;
        return new PlanVisibility(planId, request.isPublic(), current.version() + updated, detailPath);
    }

    @Transactional
    public PlanCopied copy(long memberId, long sourcePlanId) {
        // 원본 공개 설정과 일정이 복제 도중 바뀌지 않도록 같은 계획 잠금을 사용한다.
        var sourceOwner = mapper.lockPlan(sourcePlanId);
        if (sourceOwner == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "PLAN_NOT_FOUND", "여행 계획을 찾을 수 없습니다.");
        }
        var source = mapper.findPlan(sourcePlanId);
        if (sourceOwner.memberId() != memberId && !source.isPublic()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "PLAN_FORBIDDEN", "여행 계획을 복제할 권한이 없습니다.");
        }

        var request = new PlanCreateRequest(source.title(), source.regionId(), source.startDate(), source.endDate(),
                source.travelerCount(), null, null, source.transportType(), false);
        var copy = new PlanInsert(memberId, request);
        mapper.insertPlan(copy);
        if (copy.getPlanId() == null) {
            throw new IllegalStateException("여행 계획을 복제하지 못했습니다.");
        }
        List<TravelDay> days = mapper.findDays(sourcePlanId).stream()
                .map(day -> new TravelDay(day.dayNumber(), day.travelDate())).toList();
        if (!days.isEmpty() && mapper.insertDays(copy.getPlanId(), days) != days.size()) {
            throw new IllegalStateException("날짜별 일정을 복제하지 못했습니다.");
        }
        mapper.copyItems(sourcePlanId, copy.getPlanId());
        return new PlanCopied(copy.getPlanId(), sourcePlanId, Status.DRAFT, false, 0);
    }

    public record PlanVisibility(long planId, boolean isPublic, int version, String detailPath) {}

    public record PlanCopied(long planId, long sourcePlanId, Status status, boolean isPublic, int version) {}

    private static void validateStatusChange(Status current, Status requested, LocalDate startDate) {
        if (current == requested) {
            return;
        }
        // 일반 수정과 전용 상태 변경 경로가 같은 전환 규칙을 사용한다.
        boolean allowed = switch (current) {
            case DRAFT -> requested == Status.CONFIRMED || requested == Status.CANCELLED;
            case CONFIRMED -> requested == Status.IN_PROGRESS || requested == Status.CANCELLED;
            case IN_PROGRESS -> requested == Status.COMPLETED || requested == Status.CANCELLED;
            case COMPLETED, CANCELLED -> false;
        };
        if (!allowed || requested == Status.IN_PROGRESS && LocalDate.now(TRAVEL_ZONE).isBefore(startDate)) {
            throw new ApiException(HttpStatus.CONFLICT, "PLAN_STATUS_CONFLICT",
                    "현재 상태 또는 여행 시작일에는 요청한 상태로 변경할 수 없습니다.");
        }
    }

    public record PlanStatusChanged(long planId, Status status, int version) {}

    @Transactional
    public void remove(long memberId, long planId) {
        lockOwnedPlan(memberId, planId);
        // 조회에서만 제외하고 방문 인증, 보상, 일정의 참조 관계는 유지한다.
        mapper.hidePlan(planId);
    }

    @Transactional
    public ItemCreated addItem(long memberId, long planId, long dayId, PlanItemCreateRequest request) {
        lockPlanVersion(memberId, planId, request.expectedVersion());
        if (!mapper.containsDay(planId, dayId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "PLAN_DAY_NOT_FOUND", "여행 계획의 해당 일차를 찾을 수 없습니다.");
        }
        if (!mapper.activeAttractionExists(request.attractionId())) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ATTRACTION_NOT_FOUND", "관광지를 찾을 수 없습니다.");
        }
        if (request.startTime() != null && request.endTime() != null && request.endTime().isBefore(request.startTime())
                || request.startTime() != null && request.startTime().getNano() != 0
                || request.endTime() != null && request.endTime().getNano() != 0) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_PLAN_ITEM_TIME", "시작·종료 시각은 초 단위까지 입력하고 종료 시각은 시작 시각 이후여야 합니다.");
        }

        int lastOrder = mapper.lastVisitOrder(dayId);
        if (request.visitOrder() > (long) lastOrder + 1 || lastOrder == Integer.MAX_VALUE) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_VISIT_ORDER", "방문 순서는 기존 일정의 마지막 번호 다음까지 지정할 수 있습니다.");
        }
        if (request.visitOrder() <= lastOrder) {
            // 큰 순서부터 이동해 같은 날짜 안에서 방문 순서가 중복되지 않도록 한다.
            mapper.shiftOrdersForInsert(dayId, request.visitOrder());
        }
        var insert = new ItemInsert(dayId, request);
        if (mapper.insertItem(insert) != 1 || insert.getItemId() == null) {
            throw new IllegalStateException("세부 일정을 저장하지 못했습니다.");
        }
        return new ItemCreated(insert.getItemId(), advanceVersion(planId, request.expectedVersion()));
    }

    @Transactional
    public PlanVersion removeItem(long memberId, long planId, long itemId, int expectedVersion) {
        lockPlanVersion(memberId, planId, expectedVersion);
        var item = mapper.lockItem(planId, itemId);
        if (item == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "PLAN_ITEM_NOT_FOUND", "여행 계획의 세부 일정을 찾을 수 없습니다.");
        }
        if (mapper.hasVisitRecord(itemId)) {
            throw new ApiException(HttpStatus.CONFLICT, "PLAN_ITEM_HAS_VISIT", "방문 인증이 연결된 일정은 삭제할 수 없습니다.");
        }
        if (mapper.deleteItem(itemId) != 1) {
            throw new IllegalStateException("세부 일정을 삭제하지 못했습니다.");
        }
        mapper.shiftOrdersAfterDelete(item.dayId(), item.visitOrder());
        return new PlanVersion(planId, advanceVersion(planId, expectedVersion));
    }

    @Transactional
    public PlanVersion reorderItems(long memberId, long planId, PlanItemOrderRequest request) {
        lockPlanVersion(memberId, planId, request.expectedVersion());
        var seenDays = new HashSet<Long>();
        var reorders = new ArrayList<DayReorder>();
        for (var day : request.days()) {
            if (!seenDays.add(day.dayId())) {
                throw invalidItemOrder("같은 일차를 두 번 지정할 수 없습니다.");
            }
            if (!mapper.containsDay(planId, day.dayId())) {
                throw new ApiException(HttpStatus.NOT_FOUND, "PLAN_DAY_NOT_FOUND", "여행 계획의 해당 일차를 찾을 수 없습니다.");
            }
            var current = mapper.lockOrderedItems(day.dayId()).stream()
                    .collect(Collectors.toMap(OrderedItem::itemId, Function.identity()));
            var received = new HashSet<>(day.itemIds());
            if (received.size() != day.itemIds().size() || !received.equals(current.keySet())) {
                throw invalidItemOrder("해당 일차의 모든 일정 ID를 중복 없이 한 번씩 지정해 주세요.");
            }
            var changes = new ArrayList<OrderChange>();
            for (int index = 0; index < day.itemIds().size(); index++) {
                OrderedItem item = current.get(day.itemIds().get(index));
                int newOrder = index + 1;
                if (item.visitOrder() != newOrder) {
                    if (item.visited()) {
                        throw new ApiException(HttpStatus.CONFLICT, "PLAN_ITEM_HAS_VISIT", "방문한 일정의 순서를 바꿀 수 없습니다.");
                    }
                    changes.add(new OrderChange(item.itemId(), newOrder));
                }
            }
            if (!changes.isEmpty()) {
                int offset = current.values().stream().mapToInt(OrderedItem::visitOrder).max().orElseThrow();
                if (offset > Integer.MAX_VALUE / 2) {
                    throw invalidItemOrder("현재 방문 순서가 허용 범위를 벗어났습니다.");
                }
                reorders.add(new DayReorder(day.dayId(), offset, changes));
            }
        }

        // 순서를 맞바꿀 때 유니크 키가 충돌하지 않도록 바뀌는 일정만 임시 범위로 옮긴다.
        for (var day : reorders) {
            if (mapper.moveItemOrdersTemporarily(day.dayId(), day.offset(), day.changes()) != day.changes().size()
                    || mapper.applyItemOrders(day.dayId(), day.changes()) != day.changes().size()) {
                throw new IllegalStateException("세부 일정 순서를 저장하지 못했습니다.");
            }
        }
        int version = reorders.isEmpty() ? request.expectedVersion() : advanceVersion(planId, request.expectedVersion());
        return new PlanVersion(planId, version);
    }

    private static ApiException invalidItemOrder(String message) {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_VISIT_ORDER", message);
    }

    private record DayReorder(long dayId, int offset, List<OrderChange> changes) {}

    private int advanceVersion(long planId, int expectedVersion) {
        if (mapper.advanceVersion(planId, expectedVersion) != 1) {
            throw versionConflict();
        }
        return expectedVersion + 1;
    }

    private TravelPlanMapper.PlanWriteState lockPlanVersion(long memberId, long planId, int expectedVersion) {
        return lockPlanVersion(memberId, planId, expectedVersion, false);
    }

    private TravelPlanMapper.PlanWriteState lockPlanVersion(long memberId, long planId, int expectedVersion, boolean ownerOnly) {
        var current = lockPlanForChange(memberId, planId, ownerOnly);
        if (current.version() != expectedVersion) {
            throw versionConflict();
        }
        return current;
    }

    private TravelPlanMapper.PlanWriteState lockOwnedPlan(long memberId, long planId) {
        return lockPlanForChange(memberId, planId, true);
    }

    private TravelPlanMapper.PlanWriteState lockPlanForChange(long memberId, long planId, boolean ownerOnly) {
        var plan = mapper.lockPlan(planId);
        if (plan == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "PLAN_NOT_FOUND", "여행 계획을 찾을 수 없습니다.");
        }
        if (plan.memberId() != memberId && (ownerOnly || !"EDITOR".equals(mapper.findSharedRole(planId, memberId)))) {
            throw new ApiException(HttpStatus.FORBIDDEN, "PLAN_FORBIDDEN", "여행 계획을 변경할 권한이 없습니다.");
        }
        return plan;
    }

    private void adjustDays(long planId, LocalDate start, LocalDate end, int dayCount) {
        if (mapper.hasOccupiedDaysOutside(planId, start, end)) {
            throw new ApiException(HttpStatus.CONFLICT, "PLAN_DATE_CONFLICT", "일정 또는 메모가 있는 날짜를 여행 기간에서 뺄 수 없습니다.");
        }
        mapper.deleteDaysOutside(planId, start, end);
        var retainedDates = mapper.findDays(planId).stream().map(TravelPlanMapper.DayRow::travelDate)
                .collect(Collectors.toSet());
        if (!retainedDates.isEmpty()) {
            // 같은 계획 안의 일차 유니크 키가 재번호 부여 중 충돌하지 않도록 임시 범위를 사용한다.
            mapper.offsetDayNumbers(planId, MAX_TRAVEL_DAYS);
            mapper.renumberDays(planId, start);
        }
        List<TravelDay> added = IntStream.range(0, dayCount)
                .mapToObj(index -> new TravelDay(index + 1, start.plusDays(index)))
                .filter(day -> !retainedDates.contains(day.travelDate()))
                .toList();
        if (!added.isEmpty() && mapper.insertDays(planId, added) != added.size()) {
            throw new IllegalStateException("변경된 날짜별 일정을 저장하지 못했습니다.");
        }
    }

    private static int validateDateRange(LocalDate start, LocalDate end) {
        long days = ChronoUnit.DAYS.between(start, end) + 1;
        if (days < 1 || days > MAX_TRAVEL_DAYS || start.getYear() < 1000 || end.getYear() > 9999) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_PLAN_DATE_RANGE",
                    "여행 기간은 시작일과 종료일을 포함해 1~366일이어야 합니다.");
        }
        return (int) days;
    }

    private static ApiException versionConflict() {
        return new ApiException(HttpStatus.CONFLICT, "PLAN_VERSION_CONFLICT", "계획이 변경됐습니다. 다시 조회해 주세요.");
    }

    public record ItemCreated(long itemId, int version) {}

    public record PlanVersion(long planId, int version) {}
}
