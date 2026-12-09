package com.ssafy.myrealssafy.hotplace;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.net.URI;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class HotPlaceService {
    private final HotPlaceMapper mapper;

    HotPlaceService(HotPlaceMapper mapper) { this.mapper = mapper; }

    @Transactional
    public HotPlaceMapper.Place create(long memberId, HotPlaceRequest request) {
        if (request.title() == null || request.latitude() == null || request.longitude() == null) {
            throw invalid("장소명과 좌표를 입력해 주세요.");
        }
        validate(request);
        var row = new HotPlaceMapper.NewPlace(memberId, request);
        if (mapper.insert(row) != 1 || row.id == null) throw new IllegalStateException("핫플레이스를 저장하지 못했습니다.");
        return get(memberId, row.id);
    }

    @Transactional(readOnly = true)
    public HotPlaceMapper.Place get(Long viewerId, long id) {
        var place = mapper.find(id);
        if (place == null || (!place.isPublic() && (viewerId == null || place.memberId() != viewerId))) throw missing();
        return place;
    }

    @Transactional(readOnly = true)
    public Page list(Long viewerId, Long memberId, Boolean isPublic, int page, int size, String sort) {
        boolean descending = switch (sort) {
            case "createdAt,desc" -> true;
            case "createdAt,asc" -> false;
            default -> throw invalid("지원하지 않는 핫플레이스 정렬 방식입니다.");
        };
        long offset = (long) page * size;
        long count = mapper.count(viewerId, memberId, isPublic);
        var content = offset < count ? mapper.list(viewerId, memberId, isPublic, descending, size, offset)
                : List.<HotPlaceMapper.Place>of();
        long pages = count / size + (count % size == 0 ? 0 : 1);
        return new Page(content, page, size, count, pages, (long) page + 1 < pages);
    }

    @Transactional
    public HotPlaceMapper.Place update(long memberId, long id, HotPlaceRequest request) {
        lockOwned(id, memberId);
        if (request.empty()) throw invalid("수정할 장소 정보를 입력해 주세요.");
        validate(request);
        mapper.update(id, memberId, request);
        return get(memberId, id);
    }

    @Transactional
    public void delete(long memberId, long id) {
        lockOwned(id, memberId);
        if (mapper.delete(id, memberId) != 1) throw missing();
    }

    private void lockOwned(long id, long memberId) {
        var owner = mapper.lockOwner(id);
        if (owner == null) throw missing();
        if (owner != memberId) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "등록한 회원만 핫플레이스를 관리할 수 있습니다.");
        }
    }

    private static void validate(HotPlaceRequest request) {
        if (request.title() != null && request.title().isBlank()) throw invalid("장소명을 입력해 주세요.");
        var date = request.visitedDate();
        if (date != null && (date.getYear() < 1000 || date.isAfter(LocalDate.now(ZoneId.of("Asia/Seoul"))))) {
            throw invalid("방문 날짜를 확인해 주세요.");
        }
        if (request.imageUrl() != null && !validImageUrl(request.imageUrl())) throw invalid("사진 URL을 확인해 주세요.");
    }

    private static boolean validImageUrl(String value) {
        try {
            var uri = URI.create(value);
            return (value.startsWith("/") && !value.startsWith("//") && uri.getRawAuthority() == null)
                    || (uri.getHost() != null && uri.getUserInfo() == null
                    && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private static ApiException missing() {
        return new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "핫플레이스를 찾을 수 없습니다.");
    }

    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message);
    }

    record Page(List<HotPlaceMapper.Place> content, int page, int size, long totalElements, long totalPages,
                boolean hasNext) {}
}
