package com.ssafy.myrealssafy.place;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

/** 카카오 로컬 API로 주변 음식점과 카페를 찾는다. 별점과 리뷰 수는 제공되지 않으며, 실패하면 빈 목록을 돌려준다. */
@Service
public class KakaoPlaces {
    private static final Logger log = LoggerFactory.getLogger(KakaoPlaces.class);
    private final RestClient http;
    private final JsonMapper json;
    private final String key;
    private volatile Instant pausedUntil = Instant.EPOCH;
    private final Map<String, Cached> cache = Collections.synchronizedMap(new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<String, Cached> eldest) { return size() > 1_000; }
    });

    KakaoPlaces(@Value("${app.place.kakao-key}") String key, @Value("${app.social.kakao-id}") String loginKey, JsonMapper json) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build());
        factory.setReadTimeout(Duration.ofSeconds(3));
        this.http = RestClient.builder().requestFactory(factory).baseUrl("https://dapi.kakao.com").build();
        this.json = json;
        // 카카오 로그인에 쓰는 REST API 키로도 로컬 API를 호출할 수 있다.
        this.key = key.isBlank() ? loginKey.strip() : key.strip();
    }

    /** 카카오가 정한 노출 순서를 그대로 유지해 최대 15곳을 돌려준다. */
    public List<Place> nearby(Group group, double latitude, double longitude, int radius) {
        if (key.isBlank() || Instant.now().isBefore(pausedUntil)) return List.of();
        // 약 100m 단위로 묶어 같은 관광지 주변을 다시 조회하지 않는다.
        String x = "%.3f".formatted(longitude), y = "%.3f".formatted(latitude);
        String cacheKey = group + ":" + x + ":" + y + ":" + radius;
        var cached = cache.get(cacheKey);
        if (cached != null && cached.expiresAt().isAfter(Instant.now())) return cached.places();
        try {
            String body = http.get().uri(uri -> uri.path("/v2/local/search/category.json").queryParam("category_group_code", group.code)
                            .queryParam("x", x).queryParam("y", y).queryParam("radius", radius).queryParam("size", 15).build())
                    .header("Authorization", "KakaoAK " + key).retrieve().body(String.class);
            var places = parse(json.readTree(body));
            cache.put(cacheKey, new Cached(places, Instant.now().plus(Duration.ofHours(1))));
            return places;
        } catch (RestClientException | JacksonException | IllegalArgumentException ex) {
            log.warn("Kakao local search failed: {}", ex.getClass().getSimpleName());
            pausedUntil = Instant.now().plusSeconds(60);
            return List.of();
        }
    }

    /** 지역명이나 역 이름을 좌표로 바꾼다. 주소로 찾지 못하면 장소 이름으로 찾는다. */
    public java.util.Optional<Location> locate(String text) {
        if (key.isBlank() || text == null || text.isBlank()) return java.util.Optional.empty();
        for (String path : List.of("/v2/local/search/address.json", "/v2/local/search/keyword.json")) {
            try {
                String body = http.get().uri(uri -> uri.path(path).queryParam("query", "{query}").queryParam("size", 1).build(text.strip()))
                        .header("Authorization", "KakaoAK " + key).retrieve().body(String.class);
                var first = json.readTree(body).path("documents").path(0);
                if (first.path("y").asDouble(0) != 0) return java.util.Optional.of(new Location(first.path("y").asDouble(), first.path("x").asDouble()));
            } catch (RestClientException | JacksonException | IllegalArgumentException ex) {
                log.warn("Kakao location search failed: {}", ex.getClass().getSimpleName());
                return java.util.Optional.empty();
            }
        }
        return java.util.Optional.empty();
    }

    static List<Place> parse(JsonNode root) {
        return root.path("documents").valueStream().filter(row -> !row.path("place_name").asText("").isBlank())
                .filter(row -> row.path("y").asDouble(0) != 0 && row.path("x").asDouble(0) != 0)
                .map(row -> new Place(row.path("id").asText(""), row.path("place_name").asText(""), row.path("category_name").asText(""),
                        row.path("road_address_name").asText("").isBlank() ? row.path("address_name").asText("") : row.path("road_address_name").asText(""),
                        row.path("phone").asText(""), row.path("place_url").asText("").replaceFirst("^http:", "https:"),
                        row.path("y").asDouble(), row.path("x").asDouble())).toList();
    }

    public enum Group {
        RESTAURANT("FD6"), CAFE("CE7");
        private final String code;
        Group(String code) { this.code = code; }
    }

    public record Place(String id, String name, String category, String address, String phone, String url, double latitude, double longitude) {}
    public record Location(double latitude, double longitude) {}
    private record Cached(List<Place> places, Instant expiresAt) {}
}
