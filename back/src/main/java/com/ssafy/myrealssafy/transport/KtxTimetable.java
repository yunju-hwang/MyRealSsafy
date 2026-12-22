package com.ssafy.myrealssafy.transport;

import com.ssafy.myrealssafy.global.api.ApiException;
import jakarta.validation.constraints.NotNull;
import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.regex.Pattern;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Service;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;
import org.springframework.web.util.UriComponentsBuilder;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class KtxTimetable {
    private static final Logger log = LoggerFactory.getLogger(KtxTimetable.class);
    private static final Pattern GATEWAY_CODE = Pattern.compile(
            "(?:<(?:returnReasonCode|resultCode)>\\s*|\"(?:returnReasonCode|resultCode)\"\\s*:\\s*\"?)([0-9]{1,4})(?=\\D|$)");
    private static final String ENDPOINT = "https://apis.data.go.kr/1613000/TrainInfo/GetStrtpntAlocFndTrainInfo";
    private static final String KTX_GRADE = "00";
    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("uuuuMMddHHmmss")
            .withResolverStyle(java.time.format.ResolverStyle.STRICT);
    private static final int PAGE_SIZE = 100;
    private final RestClient http;
    private final JsonMapper json;
    private final String key;

    KtxTimetable(@Value("${TAGO_TRAIN_API_KEY:}") String key, JsonMapper json) {
        var factory = new JdkClientHttpRequestFactory(HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(3)).build());
        factory.setReadTimeout(Duration.ofSeconds(5));
        this.http = RestClient.builder().requestFactory(factory).build();
        this.key = key.strip();
        this.json = json;
    }

    public List<Train> recommend(Query query) {
        if (query.origin() == query.destination() || query.date().isBefore(LocalDate.now(KOREA))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_KTX_QUERY", "서울역과 부산역, 조회 가능한 출발일을 선택해 주세요.");
        }
        if (key.isBlank()) throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "KTX_API_NOT_CONFIGURED", "TAGO 열차정보 인증키를 설정해 주세요.");
        var rows = new ArrayList<Train>();
        try {
            int page = 0;
            JsonNode body;
            List<JsonNode> items;
            do {
                body = fetch(query, ++page);
                JsonNode node = body.path("items").path("item");
                items = node.isArray() ? node.valueStream().toList() : node.isObject() ? List.of(node) : List.of();
                for (var item : items) {
                    Train train = parse(item, query.origin(), query.destination());
                    if (train != null && train.departureAt().toLocalDate().equals(query.date())) rows.add(train);
                }
            } while (!items.isEmpty() && page * PAGE_SIZE < body.path("totalCount").asInt(0) && page < 5);
        } catch (RestClientResponseException ex) {
            log.warn("TAGO TrainInfo HTTP {}, gateway code {}", ex.getStatusCode().value(), gatewayCode(ex.getResponseBodyAsString()));
            throw upstreamFailure();
        } catch (RestClientException ex) {
            log.warn("TAGO TrainInfo request failed: {} ({})", ex.getClass().getSimpleName(),
                    ex.getCause() == null ? "no cause" : ex.getCause().getClass().getSimpleName());
            throw upstreamFailure();
        } catch (JacksonException ex) {
            log.warn("TAGO TrainInfo returned an invalid JSON response");
            throw upstreamFailure();
        }
        return select(query, rows, LocalDateTime.now(KOREA));
    }

    private JsonNode fetch(Query query, int page) {
        var uri = UriComponentsBuilder.fromUriString(ENDPOINT).queryParam("serviceKey", "{key}")
                .queryParam("depPlaceId", query.origin().nodeId).queryParam("arrPlaceId", query.destination().nodeId)
                .queryParam("depPlandTime", query.date().format(DateTimeFormatter.BASIC_ISO_DATE))
                .queryParam("trainGradeCode", KTX_GRADE).queryParam("pageNo", page)
                .queryParam("numOfRows", PAGE_SIZE).queryParam("_type", "json")
                .encode().buildAndExpand(Map.of("key", key)).toUri();
        String response = http.get().uri(uri).retrieve().body(String.class);
        if (response == null || response.isBlank()) throw upstreamFailure();
        if (response.stripLeading().startsWith("<")) {
            log.warn("TAGO TrainInfo returned XML, gateway code {}", gatewayCode(response));
            throw upstreamFailure();
        }
        JsonNode root = json.readTree(response).path("response");
        String code = root.path("header").path("resultCode").asText("");
        if (!"00".equals(code) && !"0000".equals(code)) {
            log.warn("TAGO TrainInfo result code {}", code.matches("[0-9]{1,4}") ? code : "unknown");
            throw upstreamFailure();
        }
        var body = root.path("body");
        if (!body.path("totalCount").asText("").matches("[0-9]{1,9}")) throw upstreamFailure();
        return body;
    }

    private static String gatewayCode(String response) {
        var matcher = GATEWAY_CODE.matcher(response);
        return matcher.find() ? matcher.group(1) : "unknown";
    }

    static List<Train> select(Query query, List<Train> rows, LocalDateTime now) {
        LocalDateTime target = query.date().atTime(query.time());
        Comparator<Train> order = query.mode() == TimeMode.ARRIVE_BY
                ? Comparator.comparing(Train::arrivalAt).reversed() : Comparator.comparing(Train::departureAt);
        return rows.stream().distinct().filter(row -> !row.departureAt().isBefore(now))
                .filter(row -> query.mode() == TimeMode.ARRIVE_BY ? !row.arrivalAt().isAfter(target) : !row.departureAt().isBefore(target))
                .sorted(order.thenComparing(Train::trainNumber)).limit(10).toList();
    }

    static Train parse(JsonNode row, Station origin, Station destination) {
        String grade = row.path("traingradename").asText("").strip();
        String number = row.path("trainno").asText("").strip();
        if (!grade.toUpperCase(java.util.Locale.ROOT).startsWith("KTX") || number.isEmpty()) return null;
        try {
            var departure = LocalDateTime.parse(row.path("depplandtime").asText(""), TIMESTAMP);
            var arrival = LocalDateTime.parse(row.path("arrplandtime").asText(""), TIMESTAMP);
            if (!arrival.isAfter(departure)) return null;
            long fare = row.path("adultcharge").asLong(0);
            return new Train(number, grade, origin, destination, departure, arrival, fare > 0 ? fare : null, "TAGO");
        } catch (java.time.DateTimeException ex) {
            return null;
        }
    }

    private static ApiException upstreamFailure() {
        return new ApiException(HttpStatus.BAD_GATEWAY, "KTX_TIMETABLE_UNAVAILABLE", "TAGO 열차 시간표를 조회하지 못했습니다.");
    }

    public enum Station {
        SEOUL("NAT010000", "11", 37.5547, 126.9707), BUSAN("NAT014445", "26", 35.1151, 129.0414);
        private final String nodeId;
        public final String regionCode;
        public final double latitude;
        public final double longitude;

        Station(String nodeId, String regionCode, double latitude, double longitude) {
            this.nodeId = nodeId;
            this.regionCode = regionCode;
            this.latitude = latitude;
            this.longitude = longitude;
        }
    }

    public enum TimeMode { DEPART_AFTER, ARRIVE_BY }

    public record Query(@NotNull Station origin, @NotNull Station destination,
                        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                        @NotNull @DateTimeFormat(iso = DateTimeFormat.ISO.TIME) LocalTime time, @NotNull TimeMode mode) {}

    public record Train(String trainNumber, String grade, Station origin, Station destination,
                        LocalDateTime departureAt, LocalDateTime arrivalAt, Long adultFare, String source) {}
}
