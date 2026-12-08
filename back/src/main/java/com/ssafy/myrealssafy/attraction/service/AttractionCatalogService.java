package com.ssafy.myrealssafy.attraction.service;

import com.ssafy.myrealssafy.attraction.dto.AttractionDetail;
import com.ssafy.myrealssafy.attraction.dto.AttractionSearch;
import com.ssafy.myrealssafy.attraction.dto.AttractionSearch.EnvironmentType;
import com.ssafy.myrealssafy.attraction.dto.AttractionSummary;
import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper;
import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper.AttractionType;
import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper.Region;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class AttractionCatalogService {

    private static final double EARTH_RADIUS_METERS = 6_371_000;
    private static final int VISIT_RADIUS_METERS = 200;

    private final AttractionCatalogMapper mapper;

    public AttractionCatalogService(AttractionCatalogMapper mapper) {
        this.mapper = mapper;
    }

    public List<Region> regions(Long parentRegionId) {
        return mapper.findRegions(parentRegionId);
    }

    public List<AttractionType> types() {
        return mapper.findTypes();
    }

    @Transactional(readOnly = true)
    public AttractionPage search(Long regionId, Integer typeId, String keyword, EnvironmentType environmentType,
                                 int page, int size, String sort, Long memberId) {
        boolean descending = switch (sort) {
            case "name,asc" -> false;
            case "name,desc" -> true;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "지원하지 않는 관광지 정렬 방식입니다.");
        };
        String term = keyword == null || keyword.isBlank() ? null : keyword.strip();
        var query = new AttractionSearch(regionId, typeId, term, environmentType, descending, size, (long) page * size);
        long total = mapper.count(query);
        List<AttractionSummary> content = query.offset() < total ? mapper.findPage(query, memberId) : List.of();
        long totalPages = total / size + (total % size == 0 ? 0 : 1);
        return new AttractionPage(content, page, size, total, totalPages, (long) page + 1 < totalPages);
    }

    @Transactional(readOnly = true)
    public AttractionDetail detail(long attractionId, Long memberId) {
        var row = mapper.findDetail(attractionId, memberId);
        if (row == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "ATTRACTION_NOT_FOUND", "관광지를 찾을 수 없습니다.");
        }
        return AttractionDetail.from(row, mapper.findImageUrls(attractionId));
    }

    public NearbyPage nearby(double latitude, double longitude, int radius, Long typeId, int page, int size) {
        // 위도 범위로 후보를 줄이고, 실제 반경과 방문 거리 기준은 구면 거리로 판단한다.
        double latitudeDelta = Math.toDegrees(radius / EARTH_RADIUS_METERS);
        List<NearbyAttraction> matches = mapper.findNearbyCandidates(
                        Math.nextDown(latitude - latitudeDelta), Math.nextUp(latitude + latitudeDelta), typeId)
                .stream()
                .map(candidate -> {
                    double distance = distanceMeters(latitude, longitude,
                            candidate.latitude().doubleValue(), candidate.longitude().doubleValue());
                    return new NearbyAttraction(candidate.attractionId(), candidate.name(), candidate.latitude(),
                            candidate.longitude(), distance, distance <= VISIT_RADIUS_METERS);
                })
                .filter(attraction -> attraction.distanceMeters() <= radius)
                .sorted(Comparator.comparingDouble(NearbyAttraction::distanceMeters)
                        .thenComparingLong(NearbyAttraction::attractionId))
                .toList();

        int total = matches.size();
        int from = (int) Math.min((long) page * size, total);
        int to = from + Math.min(size, total - from);
        long totalPages = (total + (long) size - 1) / size;
        return new NearbyPage(matches.subList(from, to), page, size, total, totalPages, (long) page + 1 < totalPages);
    }

    private static double distanceMeters(double latitude, double longitude, double targetLatitude,
                                         double targetLongitude) {
        double deltaLatitude = Math.toRadians(targetLatitude - latitude);
        double deltaLongitude = Math.toRadians(Math.IEEEremainder(targetLongitude - longitude, 360.0));
        double sinLatitude = Math.sin(deltaLatitude / 2);
        double sinLongitude = Math.sin(deltaLongitude / 2);
        double haversine = sinLatitude * sinLatitude + Math.cos(Math.toRadians(latitude))
                * Math.cos(Math.toRadians(targetLatitude)) * sinLongitude * sinLongitude;
        return 2 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(Math.max(0, Math.min(1, haversine))));
    }

    public record NearbyAttraction(long attractionId, String name, BigDecimal latitude, BigDecimal longitude,
                                   double distanceMeters, boolean withinVisitRadius) {}

    public record NearbyPage(List<NearbyAttraction> content, int page, int size, long totalElements,
                             long totalPages, boolean hasNext) {}

    @Transactional(readOnly = true)
    public AttractionPage bookmarks(long memberId, int page, int size, String sort) {
        boolean descending = switch (sort) {
            case "createdAt,desc" -> true;
            case "createdAt,asc" -> false;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "지원하지 않는 찜 목록 정렬 방식입니다.");
        };
        long offset = (long) page * size;
        long total = mapper.countBookmarks(memberId);
        List<AttractionSummary> content = offset < total
                ? mapper.findBookmarks(memberId, size, offset, descending) : List.of();
        long totalPages = total / size + (total % size == 0 ? 0 : 1);
        return new AttractionPage(content, page, size, total, totalPages, (long) page + 1 < totalPages);
    }

    public void addBookmark(long memberId, long attractionId) {
        try {
            // 활성 관광지만 등록하고, 동시 요청의 중복은 DB의 유니크 키로 막는다.
            if (mapper.insertBookmark(memberId, attractionId) == 0) {
                throw new ApiException(HttpStatus.NOT_FOUND, "ATTRACTION_NOT_FOUND", "관광지를 찾을 수 없습니다.");
            }
        } catch (DuplicateKeyException exception) {
            throw new ApiException(HttpStatus.CONFLICT, "BOOKMARK_ALREADY_EXISTS", "이미 찜한 관광지입니다.");
        }
    }

    public void removeBookmark(long memberId, long attractionId) {
        mapper.deleteBookmark(memberId, attractionId);
    }

    public record AttractionPage(List<AttractionSummary> content, int page, int size, long totalElements,
                                 long totalPages, boolean hasNext) {}
}
