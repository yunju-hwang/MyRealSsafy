package com.ssafy.myrealssafy.transport;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/** 국내선 항공편. 요금은 TAGO가 제공하는 일반석 운임이며 실시간 판매가와 다를 수 있다. */
@Service
public class FlightTimetable {
    private static final String OPERATION = "DmstcFlightNvgInfo/GetFlightOpratInfoList";
    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("uuuuMMddHHmm").withResolverStyle(ResolverStyle.STRICT);
    private final TagoApi tago;

    FlightTimetable(TagoApi tago) { this.tago = tago; }

    /** 아직 출발하지 않은 항공편을 출발 시각순으로 돌려준다. */
    public List<Flight> flights(Airport origin, Airport destination, LocalDate date) {
        var now = LocalDateTime.now(KOREA);
        if (origin == destination || date.isBefore(now.toLocalDate())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_FLIGHT_QUERY", "서로 다른 공항과 조회 가능한 날짜를 선택해 주세요.");
        }
        return tago.fetchAll(TagoApi.Service.FLIGHT, OPERATION, Map.of("depAirportId", origin.id, "arrAirportId", destination.id,
                        "depPlandTime", date.format(DateTimeFormatter.BASIC_ISO_DATE))).stream()
                .map(row -> parse(row, origin, destination)).filter(Objects::nonNull).distinct()
                .filter(flight -> flight.departureAt().toLocalDate().equals(date) && !flight.departureAt().isBefore(now))
                .sorted(Comparator.comparing(Flight::departureAt)).toList();
    }

    static Flight parse(JsonNode row, Airport origin, Airport destination) {
        String number = row.path("vihicleId").asText("").strip();
        String airline = row.path("airlineNm").asText("").replaceAll("\\s+", "");
        if (number.isEmpty()) return null;
        try {
            var departure = LocalDateTime.parse(row.path("depPlandTime").asText(""), TIMESTAMP);
            var arrival = LocalDateTime.parse(row.path("arrPlandTime").asText(""), TIMESTAMP);
            if (!arrival.isAfter(departure)) return null;
            long fare = row.path("economyCharge").asLong(0);
            return new Flight(airline, number, origin, destination, departure, arrival, fare > 0 ? fare : null);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    public enum Airport {
        GIMPO("NAARKSS", "김포공항", "11", 37.5587, 126.7945),
        INCHEON("NAARKSI", "인천공항", "28", 37.4602, 126.4407),
        GIMHAE("NAARKPK", "김해공항", "26", 35.1795, 128.9382),
        JEJU("NAARKPC", "제주공항", "50", 33.5070, 126.4929),
        GWANGJU("NAARKJJ", "광주공항", "12", 35.1264, 126.8089),
        DAEGU("NAARKTN", "대구공항", "27", 35.8941, 128.6589),
        CHEONGJU("NAARKTU", "청주공항", "43", 36.7166, 127.4990),
        ULSAN("NAARKPU", "울산공항", "31", 35.5935, 129.3517),
        YEOSU("NAARKJY", "여수공항", "12", 34.8423, 127.6169),
        SACHEON("NAARKPS", "사천공항", "48", 35.0885, 128.0703),
        POHANG("NAARKTH", "포항경주공항", "47", 35.9879, 129.4205),
        GUNSAN("NAARKJK", "군산공항", "52", 35.9038, 126.6159),
        WONJU("NAARKNW", "원주공항", "51", 37.4381, 127.9604),
        YANGYANG("NAARKNY", "양양공항", "51", 38.0613, 128.6692),
        MUAN("NAARKJB", "무안공항", "12", 34.9914, 126.3828);
        private final String id;
        public final String label;
        public final String regionCode;
        public final double latitude;
        public final double longitude;

        Airport(String id, String label, String regionCode, double latitude, double longitude) {
            this.id = id;
            this.label = label;
            this.regionCode = regionCode;
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    public record Flight(String airline, String flightNumber, Airport origin, Airport destination, LocalDateTime departureAt,
                         LocalDateTime arrivalAt, Long adultFare) {}
}
