package com.ssafy.myrealssafy.attraction.tour;

import java.time.Duration;
import java.time.Instant;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;

/** 한국관광공사에 등록된 음식점의 대표 메뉴. 가격은 제공되지 않는다. */
@Service
public class TourMenus {
    private final TourApiClient client;
    private final Map<Long, Cached> cache = Collections.synchronizedMap(new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Long, Cached> eldest) { return size() > 2048; }
    });

    TourMenus(@Value("${TOUR_API_KEY:}") String key) { client = key.isBlank() ? null : new TourApiClient(key.strip()); }

    public Optional<String> signature(long contentId) {
        if (client == null || contentId <= 0) return Optional.empty();
        var cached = cache.get(contentId);
        if (cached == null || cached.expiresAt().isBefore(Instant.now())) {
            try {
                String menu = client.introduction(contentId, 39).items().stream().findFirst().map(row -> clean(row.path("firstmenu").asText(""))).orElse("");
                cached = new Cached(menu, Instant.now().plus(Duration.ofDays(1)));
            } catch (IllegalStateException ex) {
                cached = new Cached("", Instant.now().plus(Duration.ofMinutes(5)));
            }
            cache.put(contentId, cached);
        }
        return cached.menu().isBlank() ? Optional.empty() : Optional.of(cached.menu());
    }

    static String clean(String raw) {
        String text = HtmlUtils.htmlUnescape(raw.replaceAll("<[^>]*>", " ")).replaceAll("\\s+", " ").strip();
        return text.length() > 100 ? text.substring(0, 100) : text;
    }

    private record Cached(String menu, Instant expiresAt) {}
}
