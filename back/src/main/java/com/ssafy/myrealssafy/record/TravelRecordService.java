package com.ssafy.myrealssafy.record;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.net.URI;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class TravelRecordService {
    private final TravelRecordMapper mapper;

    TravelRecordService(TravelRecordMapper mapper) { this.mapper = mapper; }

    @Transactional
    public Detail create(long memberId, Long visitId, String title, String content, Visibility visibility, ContentFormat contentFormat) {
        var format = contentFormat == null ? ContentFormat.PLAIN_TEXT : contentFormat;
        if (visitId == null) {
            var record = new TravelRecordMapper.FreeInsert(memberId, title.strip(), content, visibility == Visibility.PUBLIC, format);
            if (mapper.insertFree(record) != 1 || record.recordId == null) {
                throw new IllegalStateException("여행 일기를 저장하지 못했습니다.");
            }
            return detail(mapper.find(record.recordId), List.of());
        }
        var owner = mapper.lockVisitOwner(visitId);
        if (owner == null) throw new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "방문 기록을 찾을 수 없습니다.");
        requireOwner(memberId, owner);
        if (mapper.existsForVisit(visitId)) {
            throw new ApiException(HttpStatus.CONFLICT, "RECORD_ALREADY_EXISTS", "이 방문에 작성된 일기가 이미 있습니다.");
        }
        mapper.insert(visitId, title.strip(), content, visibility == Visibility.PUBLIC, format);
        return detail(mapper.findByVisit(visitId), List.of());
    }

    @Transactional(readOnly = true)
    public Page list(long memberId, int page, int size, String sort) {
        boolean descending = switch (sort) {
            case "createdAt,desc" -> true;
            case "createdAt,asc" -> false;
            default -> throw invalid("지원하지 않는 여행 일기 정렬 방식입니다.");
        };
        long count = mapper.count(memberId);
        long offset = (long) page * size;
        var content = offset >= count ? List.<Summary>of() : mapper.list(memberId, descending, size, offset).stream()
                .map(TravelRecordService::summary).toList();
        long totalPages = count / size + (count % size == 0 ? 0 : 1);
        return new Page(content, page, size, count, totalPages, (long) page + 1 < totalPages);
    }

    @Transactional(readOnly = true)
    public Detail get(Long viewerId, long recordId) {
        var row = mapper.find(recordId);
        if (row == null || (!row.isPublic() && (viewerId == null || viewerId != row.memberId()))) throw missing();
        return detail(row, mapper.photos(recordId));
    }

    @Transactional
    public Detail update(long memberId, long recordId, String title, String content, Visibility visibility, ContentFormat contentFormat) {
        lockOwned(memberId, recordId);
        if ((title == null && content == null && visibility == null && contentFormat == null) || (title != null && title.isBlank())) {
            throw invalid("수정할 일기 정보를 확인해 주세요.");
        }
        mapper.update(recordId, title == null ? null : title.strip(), content,
                visibility == null ? null : visibility == Visibility.PUBLIC, contentFormat);
        return detail(mapper.find(recordId), mapper.photos(recordId));
    }

    @Transactional
    public void delete(long memberId, long recordId) {
        lockOwned(memberId, recordId);
        mapper.deletePhotos(recordId);
        mapper.softDelete(recordId);
    }

    @Transactional
    public TravelRecordMapper.Photo addPhoto(long memberId, long recordId, String imageUrl, int displayOrder) {
        lockOwned(memberId, recordId);
        String url = validatePhotoUrl(imageUrl);
        if (mapper.photos(recordId).size() >= 10) throw invalid("사진은 최대 10장까지 등록할 수 있습니다.");
        var row = new TravelRecordMapper.PhotoInsert(recordId, url, displayOrder);
        if (mapper.insertPhoto(row) != 1 || row.photoId == null) {
            throw new IllegalStateException("일기 사진을 저장하지 못했습니다.");
        }
        return new TravelRecordMapper.Photo(row.photoId, url, displayOrder);
    }

    @Transactional
    public void removePhoto(long memberId, long recordId, long photoId) {
        lockOwned(memberId, recordId);
        if (mapper.deletePhoto(recordId, photoId) != 1) {
            throw new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "여행 사진을 찾을 수 없습니다.");
        }
    }

    private void lockOwned(long memberId, long recordId) {
        var owner = mapper.lockOwner(recordId);
        if (owner == null) throw missing();
        requireOwner(memberId, owner);
    }

    private static void requireOwner(long memberId, long owner) {
        if (memberId != owner) throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "본인의 여행 일기만 관리할 수 있습니다.");
    }

    static String validatePhotoUrl(String url) {
        String value = url.strip();
        try {
            var uri = URI.create(value);
            if (value.startsWith("/") && !value.startsWith("//") && !value.contains("\\")
                    && uri.getRawAuthority() == null) return value;
            if (uri.getHost() != null && uri.getUserInfo() == null
                    && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme()))) return value;
        } catch (IllegalArgumentException ex) {
            throw invalid("사진 URL을 확인해 주세요.");
        }
        throw invalid("사진 URL을 확인해 주세요.");
    }

    private static Detail detail(TravelRecordMapper.Row row, List<TravelRecordMapper.Photo> photos) {
        return new Detail(row.recordId(), row.visitId(), row.attractionId(), row.attractionName(), row.title(),
                row.content(), row.contentFormat(), visibility(row), row.createdAt(), row.updatedAt(), photos);
    }

    private static Summary summary(TravelRecordMapper.Row row) {
        return new Summary(row.recordId(), row.visitId(), row.attractionId(), row.attractionName(), row.title(),
                row.contentFormat(), visibility(row), row.createdAt(), row.updatedAt());
    }

    private static Visibility visibility(TravelRecordMapper.Row row) { return row.isPublic() ? Visibility.PUBLIC : Visibility.PRIVATE; }
    private static ApiException invalid(String message) { return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message); }
    private static ApiException missing() { return new ApiException(HttpStatus.NOT_FOUND, "RECORD_NOT_FOUND", "여행 일기를 찾을 수 없습니다."); }

    enum Visibility { PUBLIC, PRIVATE }
    enum ContentFormat { PLAIN_TEXT, MARKDOWN }
    record Summary(long recordId, Long visitId, Long attractionId, String attractionName, String title,
                   ContentFormat contentFormat, Visibility visibility, Instant createdAt, Instant updatedAt) {}
    record Detail(long recordId, Long visitId, Long attractionId, String attractionName, String title, String content,
                  ContentFormat contentFormat, Visibility visibility, Instant createdAt, Instant updatedAt, List<TravelRecordMapper.Photo> photos) {}
    record Page(List<Summary> content, int page, int size, long totalElements, long totalPages, boolean hasNext) {}
}
