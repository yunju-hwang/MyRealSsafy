package com.ssafy.myrealssafy.attraction.tour;

import java.io.IOException;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.ObjectMapper;

class TourApiClient {
    private static final String BASE_URL = "https://apis.data.go.kr/B551011/KorService2/";
    private static final String HUB_BASE_URL = "https://apis.data.go.kr/B551011/LocgoHubTarService1/";
    private final HttpClient http = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(5)).build();
    private final ObjectMapper json = new ObjectMapper();
    private final String key;

    TourApiClient(String key) {
        this.key = key;
    }

    List<JsonNode> regions(String province) {
        Map<String, String> filters = new LinkedHashMap<>();
        filters.put("lDongListYn", "N");
        if (province != null) {
            filters.put("lDongRegnCd", province);
        }
        return request("ldongCode2", filters, 1, 100).items();
    }

    Page attractions(String province, Integer type, int page, int size) {
        Map<String, String> filters = new LinkedHashMap<>();
        filters.put("lDongRegnCd", province);
        if (type != null) {
            filters.put("contentTypeId", type.toString());
        }
        return request("areaBasedList2", filters, page, size);
    }

    Page festivals(String province, String district, LocalDate from, LocalDate to, int page, int size) {
        Map<String, String> filters = new LinkedHashMap<>();
        filters.put("eventStartDate", from.format(DateTimeFormatter.BASIC_ISO_DATE));
        filters.put("eventEndDate", to.format(DateTimeFormatter.BASIC_ISO_DATE));
        if (province != null) filters.put("lDongRegnCd", province);
        if (district != null) filters.put("lDongSignguCd", district);
        return request("searchFestival2", filters, page, size);
    }

    private Page request(String operation, Map<String, String> filters, int page, int size) {
        return request(BASE_URL, operation, filters, page, size);
    }

    Page introduction(long contentId, int typeId) {
        return request("detailIntro2", Map.of("contentId", Long.toString(contentId),
                "contentTypeId", Integer.toString(typeId)), 1, 1);
    }

    Page rooms(long contentId) {
        return request("detailInfo2", Map.of("contentId", Long.toString(contentId), "contentTypeId", "32"), 1, 50);
    }

    Page hubRankings(String baseYm, String districtCode, int page, int size) {
        return request(HUB_BASE_URL, "areaBasedList1",
                Map.of("baseYm", baseYm, "areaCd", districtCode.substring(0, 2), "signguCd", districtCode), page, size);
    }

    private Page request(String baseUrl, String operation, Map<String, String> filters, int page, int size) {
        UriComponentsBuilder uri = UriComponentsBuilder.fromUriString(baseUrl + operation)
                .queryParam("MobileOS", "ETC").queryParam("MobileApp", "MyRealSsafy")
                .queryParam("_type", "json").queryParam("pageNo", page).queryParam("numOfRows", size)
                .queryParam("serviceKey", "{serviceKey}");
        filters.forEach((name, value) -> uri.queryParam(name, value));
        URI target = uri.encode().buildAndExpand(Map.of("serviceKey", key)).toUri();

        try {
            HttpResponse<String> response = http.send(HttpRequest.newBuilder(target)
                    .timeout(Duration.ofSeconds(15)).GET().build(), HttpResponse.BodyHandlers.ofString());
            if (response.statusCode() != 200) {
                throw new IllegalStateException("TourAPI HTTP " + response.statusCode() + " (" + operation + ")");
            }
            return parse(json.readTree(response.body()), operation);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("TourAPI 요청이 중단됐습니다.");
        } catch (IOException | tools.jackson.core.JacksonException ex) {
            // 예외 원문에는 인증키가 포함된 요청 URL이 들어갈 수 있다.
            throw new IllegalStateException("TourAPI 연결 또는 JSON 응답을 확인해 주세요 (" + operation + ").");
        }
    }

    static Page parse(JsonNode root, String operation) {
        JsonNode response = root.path("response");
        String code = response.path("header").path("resultCode").asText();
        if (!"0000".equals(code) && !"00".equals(code)) {
            throw new IllegalStateException("TourAPI 요청 실패 (" + operation + ", 코드 "
                    + (code.matches("[0-9]{2,4}") ? code : "확인 불가") + ").");
        }

        JsonNode body = response.path("body");
        String total = body.path("totalCount").asText();
        if (!total.matches("[0-9]{1,9}")) {
            throw new IllegalStateException("TourAPI 응답에 올바른 전체 건수가 없습니다.");
        }
        int totalCount = Integer.parseInt(total);
        JsonNode item = body.path("items").path("item");
        if (item.isArray()) {
            return new Page(totalCount, item.valueStream().toList());
        }
        if (item.isObject()) {
            return new Page(totalCount, List.of(item));
        }
        if (totalCount == 0 || body.path("items").isString() && body.path("items").asText().isEmpty()) {
            return new Page(totalCount, List.of());
        }
        throw new IllegalStateException("TourAPI 응답에서 관광 데이터 목록을 읽을 수 없습니다.");
    }

    record Page(int total, List<JsonNode> items) {}
}
