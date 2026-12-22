package com.ssafy.myrealssafy.attraction.tour;

import com.ssafy.myrealssafy.attraction.mapper.TourImportMapper;
import java.time.DateTimeException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.dao.DataAccessException;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

class TourImportService {
    private static final Logger log = LoggerFactory.getLogger(TourImportService.class);
    private final TourApiClient client;
    private final TourImportMapper mapper;
    private final TransactionTemplate transaction;

    TourImportService(TourApiClient client, TourImportMapper mapper, TransactionTemplate transaction) {
        this.client = client;
        this.mapper = mapper;
        this.transaction = transaction;
    }

    Result importPage(String province, Integer type, int page, int size) {
        Map<String, String> provinces = regionNames(client.regions(null), null);
        String provinceName = provinces.get(province);
        if (provinceName == null) {
            throw new IllegalArgumentException("TourAPI에서 해당 시도 코드를 찾을 수 없습니다.");
        }
        Map<String, String> districts = districts(province);
        return importPage(province, provinceName, districts, type, page, size);
    }

    int importAll(Integer type, int size) {
        Map<String, String> provinces = regionNames(client.regions(null), null);
        if (provinces.isEmpty()) {
            throw new IllegalStateException("TourAPI에서 수집할 시도 코드를 찾을 수 없습니다.");
        }
        int failures = 0;
        for (String province : provinces.keySet().stream().sorted().toList()) {
            Map<String, String> districts = districts(province);
            int page = 1;
            Result result;
            do {
                log.info("TourAPI 수집 요청: 시도={}, 페이지={}", province, page);
                result = importPage(province, provinces.get(province), districts, type, page, size);
                log.info("TourAPI 수집 결과: 시도={}, 페이지={}, 조회={}, 신규={}, 갱신={}, 실패={}",
                        province, page, result.received(), result.inserted(), result.updated(), result.failed());
                failures += result.failed();
                page++;
            } while (result.hasNext());
        }
        return failures;
    }

    private Result importPage(String province, String provinceName, Map<String, String> districts,
            Integer type, int page, int size) {
        TourApiClient.Page data = client.attractions(province, type, page, size);
        if (data.items().isEmpty() && (long) (page - 1) * size < data.total()) {
            throw new IllegalStateException("TourAPI 전체 건수에 포함된 페이지가 비어 있습니다.");
        }

        int inserted = 0;
        int updated = 0;
        int failed = 0;
        for (JsonNode item : data.items()) {
            try {
                TourAttraction row = TourAttraction.from(item, province);
                String districtName = districts.get(row.districtCode());
                if (!row.districtCode().isEmpty() && districtName == null) {
                    throw new IllegalArgumentException("시군구 코드를 찾을 수 없습니다.");
                }
                if (Boolean.TRUE.equals(transaction.execute(
                        status -> save(province, provinceName, row, districtName)))) {
                    inserted++;
                } else {
                    updated++;
                }
            } catch (IllegalArgumentException | DateTimeException | DataAccessException ex) {
                failed++;
                String id = item.path("contentid").asText();
                // 외부 필드 원문이나 SQL 오류 전문은 로그에 남기지 않는다.
                String reason = ex.getClass() == IllegalArgumentException.class
                        ? ex.getMessage() : ex.getClass().getSimpleName();
                log.warn("관광지 수집 실패: 시도={}, 페이지={}, contentId={}, 원인={}", province, page,
                        id.matches("[0-9]{1,19}") ? id : "확인 불가", reason);
            }
        }
        return new Result(data.total(), data.items().size(), inserted, updated, failed,
                (long) page * size < data.total());
    }

    private boolean save(String province, String provinceName, TourAttraction row, String districtName) {
        // 관광지 한 건의 지역·유형·이미지를 같은 트랜잭션에서 저장한다.
        mapper.upsertRegion(province, provinceName, null);
        long regionId = mapper.findRegionId(province);
        if (districtName != null) {
            String code = province + row.districtCode();
            mapper.upsertRegion(code, districtName, regionId);
            regionId = mapper.findRegionId(code);
        }
        mapper.upsertType(row.typeId(), TourAttraction.TYPES.get(row.typeId()));
        boolean inserted = mapper.lockAttractionId(row.contentId()) == null;
        if (inserted) {
            mapper.insert(row, regionId);
        } else {
            mapper.update(row, regionId);
        }
        if (row.image() != null) {
            mapper.addImageIfMissing(row.contentId(), row.image());
        }
        return inserted;
    }

    private Map<String, String> districts(String province) {
        return "36110".equals(province) ? Map.of() : regionNames(client.regions(province), province);
    }

    private static Map<String, String> regionNames(List<JsonNode> items, String province) {
        Map<String, String> names = new HashMap<>();
        for (JsonNode item : items) {
            String code = item.path("code").asText("").strip();
            String name = item.path("name").asText("").strip();
            // 상위 지역이 포함된 법정동 코드를 관광지 응답의 시도·시군구 코드와 맞춘다.
            if (province == null && code.matches("[0-9]{2}(?:0{3}|0{8})?")) {
                code = code.substring(0, 2);
            } else if (province != null && code.matches(province + "[0-9]{3}(?:0{5})?")) {
                code = code.substring(2, 5);
            }
            if (code.matches(province == null ? "[0-9]{2}|36110" : "[0-9]{3}")
                    && !name.isEmpty() && name.length() <= 100) {
                names.put(code, name);
            }
        }
        return names;
    }

    record Result(int total, int received, int inserted, int updated, int failed, boolean hasNext) {}
}
