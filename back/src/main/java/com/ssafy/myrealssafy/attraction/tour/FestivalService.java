package com.ssafy.myrealssafy.attraction.tour;

import com.ssafy.myrealssafy.attraction.mapper.AttractionCatalogMapper;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.List;
import java.util.Objects;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
class FestivalService {
    private final AttractionCatalogMapper catalog;
    private final TourApiClient client;

    @Autowired
    FestivalService(AttractionCatalogMapper catalog, @Value("${TOUR_API_KEY:}") String key) {
        this(catalog, key.isBlank() ? null : new TourApiClient(key.strip()));
    }

    FestivalService(AttractionCatalogMapper catalog, TourApiClient client) {
        this.catalog = catalog;
        this.client = client;
    }

    FestivalPage list(Long regionId, LocalDate from, LocalDate to, int page, int size) {
        if (from.getYear() < 1900 || to.getYear() > 9999 || to.isBefore(from) || to.isAfter(from.plusDays(89))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "조회 기간은 시작일부터 최대 90일입니다.");
        }
        var codes = regionId == null ? new RegionCodes(null, null) : resolveRegion(regionId);
        if (client == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "TourAPI 인증키를 설정해 주세요.");
        }
        TourApiClient.Page results;
        try {
            results = client.festivals(codes.province(), codes.district(), from, to, page + 1, size);
        } catch (IllegalStateException ex) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "EXTERNAL_API_ERROR", "TourAPI 행사 정보를 조회하지 못했습니다.");
        }
        var festivals = results.items().stream().map(FestivalService::parseFestival).filter(Objects::nonNull).toList();
        return new FestivalPage(festivals, page, size, results.total(), (long) (page + 1) * size < results.total());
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
                    imageUrl.startsWith("https://") || imageUrl.startsWith("http://") ? imageUrl : null);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private record RegionCodes(String province, String district) {}
    record Festival(long contentId, String title, LocalDate startDate, LocalDate endDate, String address, String imageUrl) {}
    record FestivalPage(List<Festival> content, int page, int size, int totalElements, boolean hasNext) {}
}
