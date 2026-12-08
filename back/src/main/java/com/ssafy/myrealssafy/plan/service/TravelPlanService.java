package com.ssafy.myrealssafy.plan.service;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.plan.dto.PlanCreateRequest;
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
        long dayCount = ChronoUnit.DAYS.between(request.startDate(), request.endDate()) + 1;
        if (dayCount < 1 || dayCount > MAX_TRAVEL_DAYS
                || request.startDate().getYear() < 1000 || request.endDate().getYear() > 9999) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_PLAN_DATE_RANGE",
                    "여행 기간은 시작일과 종료일을 포함해 1~366일이어야 합니다.");
        }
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
        List<TravelDay> days = IntStream.range(0, (int) dayCount)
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
}
