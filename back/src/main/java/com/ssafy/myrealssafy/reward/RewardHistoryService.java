package com.ssafy.myrealssafy.reward;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class RewardHistoryService {
    private final RewardHistoryMapper mapper;

    RewardHistoryService(RewardHistoryMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public Page list(long memberId, int page, int size, String sort) {
        boolean descending = switch (sort) {
            case "grantedAt,desc" -> true;
            case "grantedAt,asc" -> false;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "지원하지 않는 보상 이력 정렬 방식입니다.");
        };
        long count = mapper.count(memberId);
        long offset = (long) page * size;
        var content = offset < count ? mapper.findPage(memberId, descending, size, offset) : List.<RewardHistoryMapper.Entry>of();
        long totalPages = count / size + (count % size == 0 ? 0 : 1);
        return new Page(content, page, size, count, totalPages, (long) page + 1 < totalPages);
    }

    record Page(List<RewardHistoryMapper.Entry> content, int page, int size,
                long totalElements, long totalPages, boolean hasNext) {}
}
