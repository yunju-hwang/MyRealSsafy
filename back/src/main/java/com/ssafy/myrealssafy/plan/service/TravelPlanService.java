package com.ssafy.myrealssafy.plan.service;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.plan.dto.PlanCreateRequest;
import com.ssafy.myrealssafy.plan.dto.PlanPatchRequest;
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
import java.time.LocalDate;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TravelPlanService {
    private static final int MAX_TRAVEL_DAYS = 366;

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
    public Detail detail(long memberId, long planId) {
        var plan = mapper.findPlan(planId);
        if (plan == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "PLAN_NOT_FOUND", "여행 계획을 찾을 수 없습니다.");
        }
        // 공개 여부와 소유권을 확인한 뒤 일정과 경비를 읽는다.
        if (!plan.isPublic() && !mapper.isOwner(planId, memberId)) {
            throw new ApiException(HttpStatus.FORBIDDEN, "PLAN_FORBIDDEN", "여행 계획을 볼 권한이 없습니다.");
        }
        var itemsByDay = mapper.findItems(planId).stream().collect(Collectors.groupingBy(Item::dayId));
        var days = mapper.findDays(planId).stream().map(day ->
                new Day(day.dayId(), day.dayNumber(), day.travelDate(), day.memo(),
                        itemsByDay.getOrDefault(day.dayId(), List.of()))).toList();
        return Detail.from(plan, days, mapper.sumExpenses(planId));
    }

    @Transactional
    public PlanVersion patch(long memberId, long planId, PlanPatchRequest request) {
        var current = lockOwnedPlan(memberId, planId);
        if (current.version() != request.expectedVersion()) {
            throw versionConflict();
        }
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
        if (!start.equals(current.startDate()) || !end.equals(current.endDate())) {
            adjustDays(planId, start, end, dayCount);
        }
        if (mapper.patchPlan(planId, request, start, end) != 1) {
            throw versionConflict();
        }
        return new PlanVersion(planId, current.version() + 1);
    }

    @Transactional
    public void remove(long memberId, long planId) {
        lockOwnedPlan(memberId, planId);
        // 조회에서만 제외하고 방문 인증, 보상, 일정의 참조 관계는 유지한다.
        mapper.hidePlan(planId);
    }

    private TravelPlanMapper.PlanWriteState lockOwnedPlan(long memberId, long planId) {
        var plan = mapper.lockPlan(planId);
        if (plan == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "PLAN_NOT_FOUND", "여행 계획을 찾을 수 없습니다.");
        }
        if (plan.memberId() != memberId) {
            throw new ApiException(HttpStatus.FORBIDDEN, "PLAN_FORBIDDEN", "여행 계획의 소유자만 변경할 수 있습니다.");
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

    public record PlanVersion(long planId, int version) {}
}
