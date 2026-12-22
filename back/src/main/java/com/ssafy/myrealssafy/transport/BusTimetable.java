package com.ssafy.myrealssafy.transport;

import com.ssafy.myrealssafy.global.api.ApiException;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
public class BusTimetable {
    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("uuuuMMddHHmmss")
            .withResolverStyle(ResolverStyle.STRICT);
    private final TagoApi tago;

    BusTimetable(TagoApi tago) { this.tago = tago; }

    TerminalPage terminals(Type type, String keyword, String cityCode, int page, int size) {
        if (type == Type.EXPRESS && cityCode != null) {
            throw invalid("고속버스 터미널은 이름으로 검색해 주세요.");
        }
        var filters = new LinkedHashMap<String, String>();
        if (keyword != null && !keyword.isBlank()) filters.put("terminalNm", keyword.strip());
        if (cityCode != null) filters.put("cityCode", cityCode);
        var result = tago.fetch(type.service, type.path + "/" + type.terminals, filters, page + 1, size);
        var terminals = result.items().stream().map(BusTimetable::terminal).filter(java.util.Objects::nonNull).toList();
        return new TerminalPage(terminals, page, size, result.total(), (long) (page + 1) * size < result.total());
    }

    List<Trip> trips(Type type, Query query) {
        var now = LocalDateTime.now(KOREA);
        if (query.originId().equals(query.destinationId()) || query.date().isBefore(now.toLocalDate())) {
            throw invalid("다른 출발·도착 터미널과 조회 가능한 날짜를 선택해 주세요.");
        }
        if ((query.time() == null) != (query.mode() == null)) throw invalid("시각과 검색 기준을 함께 지정해 주세요.");
        return select(query, schedule(type, query.originId(), query.destinationId(), query.date()), now);
    }

    /** 하루치 배차를 모두 조회한다. TAGO는 버스 배차를 며칠 앞까지만 공개하므로 먼 날짜는 빈 목록이 된다. */
    List<Trip> schedule(Type type, String originId, String destinationId, LocalDate date) {
        return tago.fetchAll(type.service, type.path + "/" + type.schedule, Map.of("depTerminalId", originId,
                        "arrTerminalId", destinationId, "depPlandTime", date.format(DateTimeFormatter.BASIC_ISO_DATE))).stream()
                .map(row -> trip(type, row)).filter(java.util.Objects::nonNull).distinct().toList();
    }

    /** 사용자가 고른 운행편을 다시 조회해 도착 시각과 요금을 서버에서 확정한다. */
    public Ride ride(Type type, String originId, String destinationId, LocalDateTime departureAt) {
        var origin = BusTerminal.find(type, originId);
        var destination = BusTerminal.find(type, destinationId);
        var trip = departureAt.isBefore(LocalDateTime.now(KOREA)) ? null
                : schedule(type, originId, destinationId, departureAt.toLocalDate()).stream()
                        .filter(row -> row.departureAt().equals(departureAt) && row.arrivalAt() != null).findFirst().orElse(null);
        if (trip == null) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "BUS_SELECTION_UNAVAILABLE",
                    "선택한 버스를 현재 시간표에서 찾을 수 없습니다. 다시 조회해 주세요.");
        }
        return new Ride(type, originId, destinationId, origin.label, destination.label, trip.grade(), trip.departureAt(),
                trip.arrivalAt(), trip.adultFare(), destination.regionCode, destination.latitude, destination.longitude, false);
    }

    /** 터미널의 위도와 경도. */
    public static double[] location(Type type, String terminalId) {
        var terminal = BusTerminal.find(type, terminalId);
        return new double[] {terminal.latitude, terminal.longitude};
    }

    /** 지정한 시각 이후 가장 먼저 출발하는 편. 배차가 공개되지 않은 날짜면 내일 배차로 예상한 편이다. */
    public java.util.Optional<Ride> firstAfter(Type type, String originId, String destinationId, LocalDateTime after) {
        var tomorrow = LocalDate.now(KOREA).plusDays(1);
        var trips = schedule(type, originId, destinationId, after.toLocalDate());
        long shift = 0;
        if (trips.isEmpty() && after.toLocalDate().isAfter(tomorrow)) {
            // 배차는 며칠 앞까지만 공개되므로 먼 날짜는 내일 배차로 예상한다.
            shift = java.time.temporal.ChronoUnit.DAYS.between(tomorrow, after.toLocalDate());
            trips = schedule(type, originId, destinationId, tomorrow);
        }
        long days = shift;
        return trips.stream().filter(trip -> trip.arrivalAt() != null && trip.adultFare() != null && !trip.departureAt().plusDays(days).isBefore(after))
                .min(Comparator.comparing(Trip::departureAt)).map(trip -> expected(type, originId, destinationId, trip.grade(),
                        trip.departureAt().plusDays(days), trip.arrivalAt().plusDays(days), trip.adultFare(), days > 0));
    }

    static Ride expected(Type type, String originId, String destinationId, String grade, LocalDateTime departureAt, LocalDateTime arrivalAt,
                         long fare, boolean reference) {
        var origin = BusTerminal.find(type, originId);
        var destination = BusTerminal.find(type, destinationId);
        return new Ride(type, originId, destinationId, origin.label, destination.label, grade, departureAt, arrivalAt, fare,
                destination.regionCode, destination.latitude, destination.longitude, reference);
    }

    static List<Trip> select(Query query, List<Trip> trips, LocalDateTime now) {
        var target = query.time() == null ? null : query.date().atTime(query.time());
        Comparator<Trip> order = query.mode() == KtxTimetable.TimeMode.ARRIVE_BY
                ? Comparator.comparing(Trip::arrivalAt).reversed() : Comparator.comparing(Trip::departureAt);
        return trips.stream().distinct().filter(trip -> trip.departureAt().toLocalDate().equals(query.date()))
                .filter(trip -> !trip.departureAt().isBefore(now))
                .filter(trip -> target == null || (query.mode() == KtxTimetable.TimeMode.ARRIVE_BY
                        ? trip.arrivalAt() != null && !trip.arrivalAt().isAfter(target) : !trip.departureAt().isBefore(target)))
                .sorted(order.thenComparing(Trip::departureAt)).limit(20).toList();
    }

    static Terminal terminal(JsonNode row) {
        String id = value(row, "terminalId");
        String name = value(row, "terminalNm");
        return id.isBlank() || name.isBlank() ? null : new Terminal(id, name);
    }

    static Trip trip(Type type, JsonNode row) {
        var departure = time(value(row, "depPlandTime"));
        var arrival = time(value(row, "arrPlandTime"));
        if (departure == null) return null;
        if (arrival != null && arrival.isBefore(departure)) arrival = null;
        String rawFare = value(row, "charge");
        if (rawFare.isBlank()) rawFare = value(row, "adultCharge");
        Long fare = rawFare.matches("[0-9]{1,9}") ? Long.valueOf(rawFare) : null;
        return new Trip(type, value(row, "depPlaceNm"), value(row, "arrPlaceNm"), value(row, "gradeNm"),
                departure, arrival, fare != null && fare > 0 ? fare : null);
    }

    private static String value(JsonNode row, String field) {
        return row.path(field).asText(row.path(field.toLowerCase(Locale.ROOT)).asText("")).strip();
    }

    private static LocalDateTime time(String raw) {
        try {
            return LocalDateTime.parse(raw.length() == 12 ? raw + "00" : raw, TIMESTAMP);
        } catch (DateTimeParseException ex) {
            return null;
        }
    }

    private static ApiException invalid(String message) {
        return new ApiException(HttpStatus.BAD_REQUEST, "INVALID_BUS_QUERY", message);
    }

    public enum Type {
        EXPRESS(TagoApi.Service.EXPRESS_BUS, "ExpBusInfo", "GetExpBusTrminlList", "GetStrtpntAlocFndExpbusInfo"),
        INTERCITY(TagoApi.Service.INTERCITY_BUS, "SuburbsBusInfo", "GetSuberbsBusTrminlList", "GetStrtpntAlocFndSuberbsBusInfo");
        final TagoApi.Service service;
        final String path;
        final String terminals;
        final String schedule;

        Type(TagoApi.Service service, String path, String terminals, String schedule) {
            this.service = service;
            this.path = path;
            this.terminals = terminals;
            this.schedule = schedule;
        }
    }

    record Query(@NotNull @Pattern(regexp = "[A-Za-z0-9_-]{1,30}") String originId,
                 @NotNull @Pattern(regexp = "[A-Za-z0-9_-]{1,30}") String destinationId,
                 @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                 @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime time, KtxTimetable.TimeMode mode) {}

    record Terminal(String terminalId, String name) {}
    record TerminalPage(List<Terminal> content, int page, int size, int totalElements, boolean hasNext) {}
    record Trip(Type type, String originName, String destinationName, String grade, LocalDateTime departureAt,
                LocalDateTime arrivalAt, Long adultFare) {}

    /** 여행 제안에 저장하는 버스 이동편. 좌표는 도착 후 동선의 출발점으로 쓴다. reference가 true면 배차가 공개되기 전이라 최근 배차로 예상한 편이다. */
    public record Ride(Type type, String originId, String destinationId, String originName, String destinationName, String grade,
                       LocalDateTime departureAt, LocalDateTime arrivalAt, Long adultFare, String destinationRegionCode,
                       double destinationLatitude, double destinationLongitude, Boolean reference) {}
}
