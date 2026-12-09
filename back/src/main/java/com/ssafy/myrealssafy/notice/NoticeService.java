package com.ssafy.myrealssafy.notice;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class NoticeService {
    private final NoticeMapper mapper;

    NoticeService(NoticeMapper mapper) { this.mapper = mapper; }

    @Transactional(readOnly = true)
    public Page list(int page, int size, String sort) {
        boolean descending = switch (sort) {
            case "createdAt,desc" -> true;
            case "createdAt,asc" -> false;
            default -> throw invalid("지원하지 않는 공지 정렬 방식입니다.");
        };
        long total = mapper.count();
        long offset = (long) page * size;
        var content = offset < total ? mapper.list(descending, size, offset) : List.<NoticeMapper.Summary>of();
        long pages = total / size + (total % size == 0 ? 0 : 1);
        return new Page(content, page, size, total, pages, (long) page + 1 < pages);
    }

    @Transactional
    public NoticeMapper.Detail read(long id) {
        if (mapper.incrementViews(id) != 1) throw missing();
        return mapper.find(id);
    }

    @Transactional
    public NoticeMapper.Detail create(long memberId, NoticeController.Create request) {
        var row = new NoticeMapper.NewNotice(memberId, request.title().strip(), request.content(),
                Boolean.TRUE.equals(request.isPinned()));
        if (mapper.insert(row) != 1 || row.id == null) throw new IllegalStateException("공지사항을 저장하지 못했습니다.");
        return mapper.find(row.id);
    }

    @Transactional
    public NoticeMapper.Detail update(long id, NoticeController.Patch request) {
        if ((request.title() == null && request.content() == null && request.isPinned() == null)
                || (request.title() != null && request.title().isBlank())
                || (request.content() != null && request.content().isBlank())) {
            throw invalid("수정할 공지 정보를 확인해 주세요.");
        }
        if (mapper.lock(id) == null) throw missing();
        mapper.update(id, request.title() == null ? null : request.title().strip(), request.content(), request.isPinned());
        return mapper.find(id);
    }

    public void delete(long id) {
        if (mapper.delete(id) != 1) throw missing();
    }

    private static ApiException missing() {
        return new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "공지사항을 찾을 수 없습니다.");
    }

    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message);
    }

    record Page(List<NoticeMapper.Summary> content, int page, int size, long totalElements, long totalPages,
                boolean hasNext) {}
}
