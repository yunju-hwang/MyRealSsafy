package com.ssafy.myrealssafy.attraction.tour;

import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.time.LocalDate;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
public class FestivalService {
    private static final int UPSTREAM_PAGE_SIZE = 100;
    private final AttractionCatalogMapper catalog;
    private final TourApiClient client;
    private final Map<Period, Snapshot> snapshots = Collections.synchronizedMap(new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Period, Snapshot> eldest) { return size() > 64; }
    });

    @Autowired
    FestivalService(AttractionCatalogMapper catalog, @Value("${TOUR_API_KEY:}") String key) {
        this(catalog, key.isBlank() ? null : new TourApiClient(key.strip()));
    }

    FestivalService(AttractionCatalogMapper catalog, TourApiClient client) {
        this.catalog = catalog;
        this.client = client;
    }

    /** 기간과 하루라도 겹치는 지역 행사를 시작일 순으로 돌려준다. */
    public List<Festival> during(long regionId, LocalDate from, LocalDate to) { return list(regionId, from, to, null, 0, 200).content(); }

    FestivalPage list(Long regionId, LocalDate from, LocalDate to, int page, int size) {
        return list(regionId, from, to, null, page, size);
    }

    FestivalPage list(Long regionId, LocalDate from, LocalDate to, String keyword, int page, int size) {
        if (from.getYear() < 1900 || to.getYear() > 9999 || to.isBefore(from) || to.isAfter(from.plusDays(89))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "조회 기간은 시작일부터 최대 90일입니다.");
        }
        var codes = regionId == null ? new RegionCodes(null, null) : resolveRegion(regionId);
        if (client == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "TourAPI 인증키를 설정해 주세요.");
        }
        var period = new Period(codes, from, to);
        var snapshot = snapshots.get(period);
        if (snapshot == null || !snapshot.expiresAt().isAfter(Instant.now())) {
            snapshot = new Snapshot(load(period), Instant.now().plus(Duration.ofMinutes(10)));
            snapshots.put(period, snapshot);
        }
        String term = keyword == null ? "" : keyword.strip().toLowerCase();
        var festivals = term.isEmpty()
                ? snapshot.festivals()
                : snapshot.festivals().stream()
                        .filter(f -> f.title().toLowerCase().contains(term)
                                || (f.address() != null && f.address().toLowerCase().contains(term)))
                        .toList();
        int start = Math.min(page * size, festivals.size());
        int end = Math.min(start + size, festivals.size());
        var slice = festivals.subList(start, end);
        var linked = attachAttractionIds(slice);
        return new FestivalPage(linked, page, size, festivals.size(), end < festivals.size());
    }

    private List<Festival> attachAttractionIds(List<Festival> slice) {
        if (slice.isEmpty()) return slice;
        var contentIds = slice.stream().map(Festival::contentId).toList();
        var links = catalog.findIdsByContentIds(contentIds);
        if (links == null || links.isEmpty()) return slice;
        Map<Long, Long> idByContent = new LinkedHashMap<>();
        for (var link : links) {
            idByContent.putIfAbsent(link.contentId(), link.attractionId());
        }
        return slice.stream()
                .map(f -> {
                    Long attractionId = idByContent.get(f.contentId());
                    return attractionId == null ? f : f.withAttractionId(attractionId);
                })
                .toList();
    }

    private List<Festival> load(Period period) {
        Map<Long, Festival> collected = new LinkedHashMap<>();
        try {
            int page = 0;
            TourApiClient.Page result;
            do {
                result = client.festivals(period.codes().province(), period.codes().district(),
                        period.from(), period.to(), ++page, UPSTREAM_PAGE_SIZE);
                for (var item : result.items()) {
                    var festival = parseFestival(item);
                    if (festival != null && !festival.endDate().isBefore(period.from())
                            && !festival.startDate().isAfter(period.to())) collected.putIfAbsent(festival.contentId(), festival);
                }
            } while (!result.items().isEmpty() && (long) page * UPSTREAM_PAGE_SIZE < result.total());
        } catch (IllegalStateException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "EXTERNAL_API_ERROR", "TourAPI 행사 정보를 조회하지 못했습니다.");
        }
        return collected.values().stream().sorted(Comparator.comparing(Festival::startDate)
                .thenComparing(Festival::endDate).thenComparingLong(Festival::contentId)).toList();
    }

    private RegionCodes resolveRegion(long regionId) {
        var region = catalog.findRegion(regionId);
        if (region == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "지역을 찾을 수 없습니다.");
        }
        String code = region.regionCode();
        if (code.matches("[0-9]{2}")) return new RegionCodes(code, null);
        // TourAPI 수입기가 저장한 5자리 코드는 시도 두 자리와 시군구 세 자리의 조합이다.
        if (code.matches("[0-9]{5}")) return new RegionCodes(code.substring(0, 2), code.substring(2));
        throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "TourAPI 법정동 지역을 선택해 주세요.");
    }

    static Festival parseFestival(JsonNode item) {
        long id = item.path("contentid").asLong(-1);
        String title = item.path("title").asText("").strip();
        if (id <= 0 || title.isEmpty()) return null;
        try {
            LocalDate start = LocalDate.parse(item.path("eventstartdate").asText(""), DateTimeFormatter.BASIC_ISO_DATE);
            LocalDate end = LocalDate.parse(item.path("eventenddate").asText(""), DateTimeFormatter.BASIC_ISO_DATE);
            if (end.isBefore(start)) return null;
            String address = item.path("addr1").asText("").strip();
            String imageUrl = item.path("firstimage").asText("").strip();
            return new Festival(id, title, start, end, address.isEmpty() ? null : address,
                    imageUrl.startsWith("https://") || imageUrl.startsWith("http://") ? imageUrl : null,
                    coordinate(item, "mapy"), coordinate(item, "mapx"));
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private static Double coordinate(JsonNode item, String field) {
        double value = item.path(field).asDouble(0);
        return value == 0 ? null : value;
    }

    private record RegionCodes(String province, String district) {}
    private record Period(RegionCodes codes, LocalDate from, LocalDate to) {}
    private record Snapshot(List<Festival> festivals, Instant expiresAt) {}
    public record Festival(long contentId, String title, LocalDate startDate, LocalDate endDate, String address, String imageUrl,
                           Double latitude, Double longitude, Long attractionId) {
        public Festival(long contentId, String title, LocalDate startDate, LocalDate endDate, String address, String imageUrl,
                        Double latitude, Double longitude) {
            this(contentId, title, startDate, endDate, address, imageUrl, latitude, longitude, null);
        }

        public Festival withAttractionId(Long id) {
            return new Festival(contentId, title, startDate, endDate, address, imageUrl, latitude, longitude, id);
        }
    }
    record FestivalPage(List<Festival> content, int page, int size, int totalElements, boolean hasNext) {}
}
