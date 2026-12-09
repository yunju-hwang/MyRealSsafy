package com.ssafy.myrealssafy.admin;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AdminAttractionService {
    private final AdminAttractionMapper mapper;

    AdminAttractionService(AdminAttractionMapper mapper) { this.mapper = mapper; }

    @Transactional(readOnly = true)
    public Page list(Boolean active, String keyword, int page, int size, String sort) {
        boolean descending = switch (sort) {
            case "createdAt,desc" -> true;
            case "createdAt,asc" -> false;
            default -> throw invalid("지원하지 않는 관광지 정렬 방식입니다.");
        };
        String term = keyword == null || keyword.isBlank() ? null : keyword.strip();
        long count = mapper.count(active, term);
        long offset = (long) page * size;
        var content = offset < count ? mapper.list(active, term, descending, size, offset)
                : List.<AdminAttractionMapper.Row>of();
        long pages = count / size + (count % size == 0 ? 0 : 1);
        return new Page(content, page, size, count, pages, (long) page + 1 < pages);
    }

    @Transactional
    public AdminAttractionMapper.Row create(AdminAttractionController.Write request) {
        if (request.contentId() == null || request.regionId() == null || request.typeId() == null
                || request.title() == null || request.latitude() == null || request.longitude() == null) {
            throw invalid("관광지 필수 정보를 입력해 주세요.");
        }
        validate(request);
        var row = new AdminAttractionMapper.NewAttraction(new AdminAttractionController.Write(
                request.contentId(), request.regionId(), request.typeId(), request.title(), request.address(),
                request.latitude(), request.longitude(), request.description(),
                request.indoorType() == null ? AdminAttractionController.Indoor.UNKNOWN : request.indoorType(),
                request.isActive() == null || request.isActive()));
        try {
            if (mapper.insert(row) != 1 || row.id == null) throw new IllegalStateException("관광지 저장에 실패했습니다.");
        } catch (DuplicateKeyException ex) {
            throw new ApiException(HttpStatus.CONFLICT, "ATTRACTION_CONTENT_CONFLICT", "이미 등록된 콘텐츠 ID입니다.");
        }
        return mapper.find(row.id);
    }

    @Transactional
    public AdminAttractionMapper.Row update(long id, AdminAttractionController.Write request) {
        var row = lock(id);
        if (request.contentId() != null && row.contentId() != request.contentId()) {
            throw invalid("TourAPI 연동에 사용하는 콘텐츠 ID는 변경할 수 없습니다.");
        }
        if (request.emptyPatch()) throw invalid("수정할 관광지 정보를 입력해 주세요.");
        validate(request);
        mapper.update(id, request);
        return mapper.find(id);
    }

    @Transactional
    public AdminAttractionMapper.Row changeActive(long id, boolean active) {
        var current = lock(id);
        if (current.isActive() == active) return current;
        mapper.setActive(id, active);
        return mapper.find(id);
    }

    private AdminAttractionMapper.Row lock(long id) {
        var row = mapper.lock(id);
        if (row == null) throw new ApiException(HttpStatus.NOT_FOUND, "ATTRACTION_NOT_FOUND", "관광지를 찾을 수 없습니다.");
        return row;
    }

    private void validate(AdminAttractionController.Write request) {
        if (request.title() != null && request.title().isBlank()) throw invalid("관광지명을 입력해 주세요.");
        if ((request.regionId() != null && !mapper.regionExists(request.regionId()))
                || (request.typeId() != null && !mapper.typeExists(request.typeId()))) {
            throw invalid("등록된 지역과 관광지 유형을 지정해 주세요.");
        }
    }

    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message);
    }

    record Page(List<AdminAttractionMapper.Row> content, int page, int size, long totalElements, long totalPages,
                boolean hasNext) {}
}
