package com.ssafy.myrealssafy.transport;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.global.geo.GeoDistance;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/**
 * 제주행 여객선. TAGO 자료는 6분 만에 도착하는 등 도착 시각이 맞지 않고 요금도 비어 있거나 부정확해,
 * 믿을 수 있는 출발 항구·선박·출발 시각만 참고용으로 제공한다.
 */
@Service
public class FerryTimetable {
    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("uuuuMMddHHmm").withResolverStyle(ResolverStyle.STRICT);
    private final TagoApi tago;

    FerryTimetable(TagoApi tago) { this.tago = tago; }

    /** 출발지에서 가까운 항구부터 돌려주며, 조회하지 못하면 비어 있다. */
    public List<Ferry> toJeju(double latitude, double longitude, LocalDate date) {
        var found = new ArrayList<Ferry>();
        try {
            for (var port : Port.values()) {
                // 도로 굴곡을 더해 시속 60km로 추정한다.
                int access = (int) Math.ceil(GeoDistance.meters(latitude, longitude, port.latitude, port.longitude) * 1.3 / 1_000);
                tago.fetchAll(TagoApi.Service.FERRY, "DmstcShipNvgInfo/GetShipOpratInfoList", Map.of("depNodeId", port.id,
                                "depPlandTime", date.format(DateTimeFormatter.BASIC_ISO_DATE))).stream()
                        .map(row -> parse(row, port, access)).filter(Objects::nonNull).forEach(found::add);
            }
        } catch (ApiException ex) {
            // 배편은 참고 정보라 일부만 조회돼도 그대로 보여준다.
        }
        var now = LocalDateTime.now(KOREA);
        return found.stream().distinct().filter(item -> item.departureAt().toLocalDate().equals(date) && item.departureAt().isAfter(now))
                .sorted(Comparator.comparingInt(Ferry::accessMinutes).thenComparing(Ferry::departureAt)).limit(6).toList();
    }

    static Ferry parse(JsonNode row, Port port, int accessMinutes) {
        String arrival = row.path("arrPlaceNm").asText("");
        String ship = row.path("vihicleNm").asText("").strip();
        if (!(arrival.equals("제주도") || arrival.equals("제주국제")) || ship.isEmpty()) return null;
        try {
            return new Ferry(port.label, ship, LocalDateTime.parse(row.path("depPlandTime").asText(""), TIMESTAMP), accessMinutes);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    enum Port {
        WANDO("SEA31020", "완도항", 34.3175, 126.7555),
        MOKPO("SEA31012", "목포항 국제여객터미널", 34.7797, 126.3835),
        MOKPO_SAMHAK("SEA31013", "목포항 삼학부두", 34.7830, 126.3930),
        NOKDONG("SEA31910", "고흥 녹동항", 34.5253, 127.1350),
        JINDO("SEA35490", "진도항", 34.3760, 126.1330);
        private final String id;
        private final String label;
        private final double latitude;
        private final double longitude;

        Port(String id, String label, double latitude, double longitude) {
            this.id = id;
            this.label = label;
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    /** accessMinutes는 출발지에서 항구까지 자동차로 가는 추정 시간이다. */
    public record Ferry(String port, String ship, LocalDateTime departureAt, int accessMinutes) {}
}
