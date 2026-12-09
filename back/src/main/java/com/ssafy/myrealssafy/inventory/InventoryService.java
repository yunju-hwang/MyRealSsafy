package com.ssafy.myrealssafy.inventory;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.time.Instant;
import java.util.List;
import java.util.stream.Collectors;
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

    @Transactional(readOnly = true)
    public Memory memory(long memberId, long memberObjectId) {
        var row = mapper.findMemory(memberId, memberObjectId);
        if (row == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "MEMBER_OBJECT_NOT_FOUND", "보유 오브젝트를 찾을 수 없습니다.");
        }
        var visit = row.visitId() == null ? null : new Visit(row.visitId(), row.attractionId(), row.attractionName(), row.visitedAt());
        var record = row.recordId() == null ? null : new Diary(row.recordId(), row.title(), row.content(), mapper.findPhotos(row.recordId()));
        return new Memory(row.memberObjectId(), row.objectId(), row.name(), row.imageUrl(), visit, record);
    }

    @Transactional(readOnly = true)
    public Catalog catalog(long memberId) {
        var objects = mapper.findCollectibles(memberId);
        var rules = mapper.findAcquisitions().stream().collect(Collectors.groupingBy(InventoryMapper.Acquisition::objectId));
        var entries = objects.stream().map(object -> new CatalogItem(object.objectId(), object.name(), object.imageUrl(),
                object.category(), object.width(), object.height(), object.collected(),
                rules.getOrDefault(object.objectId(), List.of()))).toList();
        long collected = objects.stream().filter(InventoryMapper.Collectible::collected).count();
        int percentage = entries.isEmpty() ? 0 : (int) Math.round(collected * 100.0 / entries.size());
        return new Catalog(entries, collected, entries.size(), percentage);
    }

    record Memory(long memberObjectId, long objectId, String name, String imageUrl, Visit visit, Diary record) {}
    record Visit(long visitId, long attractionId, String attractionName, Instant visitedAt) {}
    record Diary(long recordId, String title, String content, List<InventoryMapper.Photo> photos) {}
    record Catalog(List<CatalogItem> content, long collectedCount, int totalCount, int percentage) {}
    record CatalogItem(long objectId, String name, String imageUrl, String category, int width, int height,
                       boolean collected, List<InventoryMapper.Acquisition> acquisitionConditions) {}

    record Page(List<InventoryMapper.Item> content, int page, int size, long totalElements, long totalPages, boolean hasNext) {}
}
