package com.ssafy.myrealssafy.transport;

import com.ssafy.myrealssafy.global.api.ApiException;
import jakarta.validation.constraints.NotNull;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

@Service
public class KtxTimetable {
    private static final String OPERATION = "TrainInfo/GetStrtpntAlocFndTrainInfo";
    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");
    private static final DateTimeFormatter TIMESTAMP = DateTimeFormatter.ofPattern("uuuuMMddHHmmss")
            .withResolverStyle(java.time.format.ResolverStyle.STRICT);
    private final TagoApi tago;

    KtxTimetable(TagoApi tago) { this.tago = tago; }

    /** KTX 계열(산천·이음·청룡 포함)만 시각 조건에 맞춰 추천한다. */
    public List<Train> recommend(Query query) {
        var trains = trains(query.origin(), query.destination(), query.date()).stream().filter(Train::isKtx).toList();
        return select(query, trains, LocalDateTime.now(KOREA));
    }

    /** 아직 출발하지 않은 모든 등급의 열차를 출발 시각순으로 돌려준다. */
    public List<Train> trains(Station origin, Station destination, LocalDate date) {
        var now = LocalDateTime.now(KOREA);
        if (origin == destination || date.isBefore(now.toLocalDate())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_KTX_QUERY", "서로 다른 출발·도착역과 조회 가능한 출발일을 선택해 주세요.");
        }
        return tago.fetchAll(TagoApi.Service.TRAIN, OPERATION, Map.of("depPlaceId", origin.nodeId,
                        "arrPlaceId", destination.nodeId, "depPlandTime", date.format(DateTimeFormatter.BASIC_ISO_DATE))).stream()
                .map(row -> parseAny(row, origin, destination)).filter(java.util.Objects::nonNull).distinct()
                .filter(train -> train.departureAt().toLocalDate().equals(date) && !train.departureAt().isBefore(now))
                .sorted(Comparator.comparing(Train::departureAt)).toList();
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
        Train train = parseAny(row, origin, destination);
        return train == null || !train.isKtx() ? null : train;
    }

    static Train parseAny(JsonNode row, Station origin, Station destination) {
        String grade = row.path("traingradename").asText("").strip();
        String number = row.path("trainno").asText("").strip();
        if (grade.isEmpty() || number.isEmpty()) return null;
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

    /** 역 코드는 TAGO 역 목록 조회 결과이며 좌표는 가까운 역을 찾는 데 사용한다. */
    public enum Station {
        SEOUL("NAT010000", "서울", "11", 37.5547, 126.9707),
        YONGSAN("NAT010032", "용산", "11", 37.5298, 126.9646),
        CHEONGNYANGNI("NAT130126", "청량리", "11", 37.5806, 127.0483),
        YEONGDEUNGPO("NAT010091", "영등포", "11", 37.5156, 126.9075),
        SUSEO("NATH30000", "수서", "11", 37.4869, 127.1018),
        SUWON("NAT010415", "수원", "41", 37.2655, 127.0002),
        GWANGMYEONG("NATH10219", "광명", "41", 37.4162, 126.8848),
        CHEONAN_ASAN("NATH10960", "천안아산", "44", 36.7944, 127.1045),
        OSONG("NAT050044", "오송", "43", 36.6200, 127.3270),
        JECHEON("NAT021549", "제천", "43", 37.1271, 128.2060),
        DAEJEON("NAT011668", "대전", "30", 36.3314, 127.4334),
        SEODAEJEON("NAT030057", "서대전", "30", 36.3225, 127.4031),
        GIMCHEON_GUMI("NATH12383", "김천구미", "47", 36.1130, 128.1807),
        ANDONG("NAT022558", "안동", "47", 36.5745, 128.6780),
        GYEONGJU("NATH13421", "경주", "47", 35.7983, 129.1390),
        POHANG("NAT8B0351", "포항", "47", 36.0712, 129.3427),
        DONGDAEGU("NAT013271", "동대구", "27", 35.8790, 128.6285),
        SEODAEGU("NAT013189", "서대구", "27", 35.8814, 128.5417),
        ULSAN("NATH13717", "울산", "31", 35.5513, 129.1379),
        TAEHWAGANG("NAT750726", "태화강", "31", 35.5388, 129.3540),
        BUSAN("NAT014445", "부산", "26", 35.1151, 129.0414),
        GUPO("NAT014281", "구포", "26", 35.2053, 128.9973),
        SINHAEUNDAE("NAT750189", "신해운대", "26", 35.1818, 129.1766),
        MIRYANG("NAT013841", "밀양", "48", 35.4749, 128.7714),
        CHANGWON_JUNGANG("NAT880281", "창원중앙", "48", 35.2424, 128.7012),
        MASAN("NAT880345", "마산", "48", 35.2362, 128.5770),
        JINJU("NAT881014", "진주", "48", 35.1501, 128.1183),
        IKSAN("NAT030879", "익산", "52", 35.9402, 126.9461),
        JEONJU("NAT040257", "전주", "52", 35.8501, 127.1624),
        JEONGEUP("NAT031314", "정읍", "52", 35.5755, 126.8430),
        NAMWON("NAT040868", "남원", "52", 35.4113, 127.3612),
        GWANGJU_SONGJEONG("NAT031857", "광주송정", "12", 35.1377, 126.7901),
        MOKPO("NAT032563", "목포", "12", 34.7921, 126.3876),
        SUNCHEON("NAT041595", "순천", "12", 34.9456, 127.5033),
        YEOSU("NAT041993", "여수EXPO", "12", 34.7530, 127.7488),
        CHUNCHEON("NAT140873", "춘천", "51", 37.8846, 127.7168),
        WONJU("NAT020947", "원주", "51", 37.3164, 127.9228),
        GANGNEUNG("NAT601936", "강릉", "51", 37.7645, 128.8994),
        DONGHAE("NAT601485", "동해", "51", 37.4982, 129.1238);
        final String nodeId;
        public final String label;
        public final String regionCode;
        public final double latitude;
        public final double longitude;

        Station(String nodeId, String label, String regionCode, double latitude, double longitude) {
            this.nodeId = nodeId;
            this.label = label;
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
                        LocalDateTime departureAt, LocalDateTime arrivalAt, Long adultFare, String source) {
        boolean isKtx() { return grade.toUpperCase(java.util.Locale.ROOT).startsWith("KTX"); }
    }
}
