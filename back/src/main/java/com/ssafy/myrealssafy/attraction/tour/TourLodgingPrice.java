package com.ssafy.myrealssafy.attraction.tour;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.OptionalLong;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/** 한국관광공사 숙박 상세의 비수기 주중 객실 요금. 등록하지 않은 숙소가 많아 값이 없을 수 있다. */
@Service
public class TourLodgingPrice {
    private final TourApiClient client;
    private final Map<Long, Cached> cache = Collections.synchronizedMap(new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Cached> eldest) { return size() > 2048; }
    });

    TourLodgingPrice(@Value("${TOUR_API_KEY:}") String key) {
        client = key.isBlank() ? null : new TourApiClient(key.strip());
    }

    /** 인원을 모두 수용하는 데 필요한 1박 최저 요금. */
    public OptionalLong perNight(long contentId, int travelers) {
        if (client == null || contentId <= 0) return OptionalLong.empty();
        var cached = cache.get(contentId);
        if (cached == null || cached.expiresAt().isBefore(Instant.now())) {
            try {
                cached = new Cached(client.rooms(contentId).items(), Instant.now().plus(Duration.ofDays(1)));
            } catch (IllegalStateException ex) {
                cached = new Cached(List.of(), Instant.now().plus(Duration.ofMinutes(5)));
            }
            cache.put(contentId, cached);
        }
        return cheapest(cached.rooms(), travelers);
    }

    static OptionalLong cheapest(List<JsonNode> rooms, int travelers) {
        return rooms.stream().mapToLong(room -> {
            long fee = number(room, "roomoffseasonminfee1");
            long capacity = Math.max(1, number(room, "roombasecount") == 0 ? 2 : number(room, "roombasecount"));
            // 오타로 보이는 지나치게 낮은 금액은 요금으로 인정하지 않는다.
            return fee < 10_000 ? 0 : fee * ((travelers + capacity - 1) / capacity);
        }).filter(fee -> fee > 0).min();
    }

    private static long number(JsonNode room, String field) {
        String value = room.path(field).asText("").replace(",", "").strip();
        return value.matches("[0-9]{1,8}") ? Long.parseLong(value) : 0;
    }

    private record Cached(List<JsonNode> rooms, Instant expiresAt) {}
}
