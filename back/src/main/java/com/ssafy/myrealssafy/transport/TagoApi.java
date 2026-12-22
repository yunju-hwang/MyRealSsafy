package com.ssafy.myrealssafy.transport;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.net.http.HttpClient;
import java.time.Duration;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeMap;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 국토교통부 TAGO 열차·고속버스·시외버스·시내버스 API의 공통 호출부. */
@Component
class TagoApi {
    private static final Logger log = LoggerFactory.getLogger(TagoApi.class);
    private static final Pattern GATEWAY_CODE = Pattern.compile(
            "(?:<(?:returnReasonCode|resultCode)>\\s*|\"(?:returnReasonCode|resultCode)\"\\s*:\\s*\"?)([0-9]{1,4})(?=\\D|$)");
    private static final String BASE_URL = "https://apis.data.go.kr/1613000/";
    private static final int PAGE_SIZE = 200;
    private static final int MAX_PAGES = 5;
    private static final long CACHE_NANOS = Duration.ofMinutes(10).toNanos();
    private static final int CACHE_LIMIT = 500;
    // TAGO는 초당 요청 수를 제한하므로 서버 전체의 호출 간격을 벌린다.
    private static final long INTERVAL_MILLIS = 100;

    private final RestClient http;
    private final JsonMapper json;
    private final Map<Service, String> keys;
    private final Map<String, Cached> cache = new ConcurrentHashMap<>();
    private long nextCallAt;

    TagoApi(@Value("${TAGO_TRAIN_API_KEY:}") String trainKey,
            @Value("${TAGO_EXPRESS_BUS_API_KEY:}") String expressKey,
            @Value("${TAGO_INTERCITY_BUS_API_KEY:}") String intercityKey,
            @Value("${TAGO_CITY_BUS_API_KEY:}") String cityKey,
            @Value("${TAGO_FLIGHT_API_KEY:}") String flightKey, @Value("${TAGO_FERRY_API_KEY:}") String ferryKey, JsonMapper json) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.http = RestClient.builder().requestFactory(factory).build();
        this.json = json;
        // 공공데이터포털 인증키는 계정 단위라서 버스 키를 비워 두면 열차 키를 함께 사용한다.
        this.keys = Map.of(Service.TRAIN, trainKey.strip(), Service.EXPRESS_BUS, keyOr(expressKey, trainKey),
                Service.INTERCITY_BUS, keyOr(intercityKey, trainKey), Service.CITY_BUS, keyOr(cityKey, trainKey),
                Service.FLIGHT, keyOr(flightKey, trainKey),
                Service.FERRY, keyOr(ferryKey, trainKey));
    }

    static String keyOr(String key, String fallback) {
        return key.isBlank() ? fallback.strip() : key.strip();
    }

    /** 모든 페이지를 읽어 돌려주며 성공한 응답은 10분 동안 재사용한다. */
    List<JsonNode> fetchAll(Service service, String operation, Map<String, String> filters) {
        String cacheKey = operation + new TreeMap<>(filters);
        var cached = cache.get(cacheKey);
        if (cached != null && System.nanoTime() - cached.storedAt() < CACHE_NANOS) return cached.items();
        var items = new ArrayList<JsonNode>();
        for (int page = 1; page <= MAX_PAGES; page++) {
            var result = fetch(service, operation, filters, page, PAGE_SIZE);
            items.addAll(result.items());
            if (result.items().isEmpty() || page * PAGE_SIZE >= result.total()) break;
        }
        if (cache.size() >= CACHE_LIMIT) {
            cache.values().removeIf(entry -> System.nanoTime() - entry.storedAt() >= CACHE_NANOS);
            if (cache.size() >= CACHE_LIMIT) cache.clear();
        }
        cache.put(cacheKey, new Cached(List.copyOf(items), System.nanoTime()));
        return List.copyOf(items);
    }

    Page fetch(Service service, String operation, Map<String, String> filters, int page, int size) {
        String key = keys.get(service);
        if (key.isBlank()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, service.prefix + "_API_NOT_CONFIGURED",
                    "TAGO " + service.label + " 인증키를 설정해 주세요.");
        }
        try {
            var url = UriComponentsBuilder.fromUriString(BASE_URL + operation).queryParam("serviceKey", "{serviceKey}")
                    .queryParam("_type", "json").queryParam("pageNo", page).queryParam("numOfRows", size);
            var values = new HashMap<String, Object>(filters);
            filters.keySet().forEach(name -> url.queryParam(name, "{" + name + "}"));
            values.put("serviceKey", key);
            var uri = url.encode().buildAndExpand(values).toUri();
            awaitTurn();
            return parse(service, http.get().uri(uri).retrieve().body(String.class));
        } catch (RestClientResponseException ex) {
            throw rejected(service, ex.getStatusCode().value(), gatewayCode(ex.getResponseBodyAsString()));
        } catch (RestClientException ex) {
            log.warn("TAGO {} request failed: {}", service, ex.getClass().getSimpleName());
            throw unavailable(service);
        }
    }

    Page parse(Service service, String response) {
        if (response == null || response.isBlank()) throw unavailable(service);
        if (response.stripLeading().startsWith("<")) throw rejected(service, 200, gatewayCode(response));
        try {
            var root = json.readTree(response).path("response");
            String code = root.path("header").path("resultCode").asText("");
            if (!"00".equals(code) && !"0000".equals(code)) throw rejected(service, 200, gatewayCode(response));
            var body = root.path("body");
            if (!body.path("totalCount").asText("").matches("[0-9]{1,9}")) throw unavailable(service);
            var row = body.path("items").path("item");
            List<JsonNode> items = row.isArray() ? row.valueStream().toList() : row.isObject() ? List.of(row) : List.of();
            return new Page(items, body.path("totalCount").asInt());
        } catch (JacksonException ex) {
            log.warn("TAGO {} returned an invalid JSON response", service);
            throw unavailable(service);
        }
    }

    private static ApiException rejected(Service service, int status, String code) {
        log.warn("TAGO {} rejected the request: HTTP {}, gateway code {}", service, status, code);
        return switch (code) {
            case "20", "30", "31" -> new ApiException(HttpStatus.SERVICE_UNAVAILABLE, service.prefix + "_API_NOT_APPROVED",
                    "TAGO " + service.label + " 활용신청 승인과 인증키를 확인해 주세요.");
            case "22", "23" -> new ApiException(HttpStatus.SERVICE_UNAVAILABLE, service.prefix + "_API_LIMIT_EXCEEDED",
                    "TAGO " + service.label + " 호출 한도를 초과했습니다. 잠시 후 다시 시도해 주세요.");
            default -> unavailable(service);
        };
    }

    private static ApiException unavailable(Service service) {
        return new ApiException(HttpStatus.BAD_GATEWAY, service.prefix + "_TIMETABLE_UNAVAILABLE",
                "TAGO " + service.label + "를 조회하지 못했습니다.");
    }

    private static String gatewayCode(String response) {
        var matcher = GATEWAY_CODE.matcher(response);
        return matcher.find() ? matcher.group(1) : "unknown";
    }

    private void awaitTurn() {
        long wait;
        synchronized (this) {
            long now = System.currentTimeMillis();
            long turn = Math.max(now, nextCallAt);
            nextCallAt = turn + INTERVAL_MILLIS;
            wait = turn - now;
        }
        try {
            Thread.sleep(wait);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
    }

    enum Service {
        TRAIN("KTX", "열차정보"), EXPRESS_BUS("BUS", "고속버스정보"), INTERCITY_BUS("BUS", "시외버스정보"),
        CITY_BUS("CITY_BUS", "시내버스정보"), FLIGHT("FLIGHT", "국내항공정보"),
        FERRY("FERRY", "국내선박정보");
        private final String prefix;
        private final String label;

        Service(String prefix, String label) {
            this.prefix = prefix;
            this.label = label;
        }
    }

    record Page(List<JsonNode> items, int total) {}
    private record Cached(List<JsonNode> items, long storedAt) {}
}
