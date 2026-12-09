package com.ssafy.myrealssafy.admin;

import com.ssafy.myrealssafy.admin.AdminVisitHistoryMapper.Filter;
import com.ssafy.myrealssafy.admin.AdminVisitHistoryMapper.Reward;
import com.ssafy.myrealssafy.admin.AdminVisitHistoryMapper.Visit;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AdminVisitHistoryService {
    private final AdminVisitHistoryMapper mapper;

    AdminVisitHistoryService(AdminVisitHistoryMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public Page<Visit> visits(Filter filter, int page, int size) {
        validatePeriod(filter);
        long total = mapper.countVisits(filter);
        long offset = (long) page * size;
        return page(offset < total ? mapper.visits(filter, size, offset) : List.of(), page, size, total);
    }

    @Transactional(readOnly = true)
    public Page<Reward> rewards(Filter filter, int page, int size) {
        validatePeriod(filter);
        long total = mapper.countRewards(filter);
        long offset = (long) page * size;
        return page(offset < total ? mapper.rewards(filter, size, offset) : List.of(), page, size, total);
    }

    private static void validatePeriod(Filter filter) {
        // 시작은 포함하고 끝은 제외해 연속된 조회 구간이 겹치지 않도록 한다.
        if (filter.from() != null && filter.to() != null && !filter.from().isBefore(filter.to())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "조회 종료 시각은 시작 시각보다 늦어야 합니다.");
        }
    }

    private static <T> Page<T> page(List<T> content, int page, int size, long total) {
        long totalPages = total / size + (total % size == 0 ? 0 : 1);
        return new Page<>(content, page, size, total, totalPages, (long) page + 1 < totalPages);
    }

    record Page<T>(List<T> content, int page, int size, long totalElements, long totalPages, boolean hasNext) {}
}
