package com.ssafy.myrealssafy.inventory;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class InventoryService {
    private final InventoryMapper mapper;

    InventoryService(InventoryMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public Page list(long memberId, Boolean placed, String category, int page, int size, String sort) {
        boolean descending = switch (sort) {
            case "acquiredAt,desc" -> true;
            case "acquiredAt,asc" -> false;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "지원하지 않는 인벤토리 정렬 방식입니다.");
        };
        String filter = category == null || category.isBlank() ? null : category.strip();
        long count = mapper.count(memberId, placed, filter);
        long offset = (long) page * size;
        List<InventoryMapper.Item> content = offset < count
                ? mapper.list(memberId, placed, filter, descending, size, offset) : List.of();
        long totalPages = count / size + (count % size == 0 ? 0 : 1);
        return new Page(content, page, size, count, totalPages, (long) page + 1 < totalPages);
    }

    record Page(List<InventoryMapper.Item> content, int page, int size, long totalElements, long totalPages, boolean hasNext) {}
}
