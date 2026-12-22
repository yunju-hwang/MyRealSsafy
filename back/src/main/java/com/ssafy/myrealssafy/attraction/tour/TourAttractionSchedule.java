package com.ssafy.myrealssafy.attraction.tour;

import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.Map;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;
import tools.jackson.databind.JsonNode;

@Service
public class TourAttractionSchedule {
    private static final Map<Integer, String> HOURS_FIELDS = Map.of(
            12, "usetime", 14, "usetimeculture", 15, "playtime",
            28, "usetimeleports", 38, "opentime", 39, "opentimefood");
    private static final Schedule EMPTY = new Schedule(null, null, null);
    private final TourApiClient client;
    private final Map<Key, Cached> cache = Collections.synchronizedMap(new LinkedHashMap<>(32, 0.75f, true) {
        @Override
        protected boolean removeEldestEntry(Map.Entry<Key, Cached> eldest) { return size() > 1024; }
    });

    TourAttractionSchedule(@Value("${TOUR_API_KEY:}") String key) {
        client = key.isBlank() ? null : new TourApiClient(key.strip());
    }

    public Schedule find(long contentId, int typeId) {
        if (client == null || contentId <= 0 || !HOURS_FIELDS.containsKey(typeId)) return EMPTY;
        var key = new Key(contentId, typeId);
        var cached = cache.get(key);
        if (cached != null && cached.expiresAt().isAfter(Instant.now())) return cached.schedule();

        Schedule schedule;
        Duration ttl;
        try {
            schedule = client.introduction(contentId, typeId).items().stream()
                    .filter(item -> item.path("contentid").asLong() == contentId)
                    .findFirst().map(item -> parse(item, typeId)).orElse(EMPTY);
            ttl = Duration.ofMinutes(30);
        } catch (IllegalStateException ex) {
            schedule = cached == null ? EMPTY : cached.schedule();
            ttl = Duration.ofMinutes(1);
        }
        cache.put(key, new Cached(schedule, Instant.now().plus(ttl)));
        return schedule;
    }

    static Schedule parse(JsonNode item, int typeId) {
        LocalDate start = typeId == 15 ? date(item, "eventstartdate") : null;
        LocalDate end = typeId == 15 ? date(item, "eventenddate") : null;
        if (start != null && end != null && end.isBefore(start)) {
            start = null;
            end = null;
        }
        String field = HOURS_FIELDS.get(typeId);
        String hours = field == null ? "" : HtmlUtils.htmlUnescape(item.path(field).asText(""))
                .replaceAll("(?i)<br\\s*/?>", "\n").replaceAll("<[^>]*>", "").strip();
        return new Schedule(start, end, hours.isEmpty() ? null : hours);
    }

    private static LocalDate date(JsonNode item, String field) {
        try {
            return LocalDate.parse(item.path(field).asText(""), DateTimeFormatter.BASIC_ISO_DATE);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    public record Schedule(LocalDate eventStartDate, LocalDate eventEndDate, String operatingHours) {}
    private record Key(long contentId, int typeId) {}
    private record Cached(Schedule schedule, Instant expiresAt) {}
}
