package com.ssafy.myrealssafy.attraction.tour;

import com.ssafy.myrealssafy.global.geo.GeoDistance;
import java.math.BigDecimal;
import java.sql.Types;
import java.text.Normalizer;
import java.time.YearMonth;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.stream.Collectors;
import org.springframework.boot.WebApplicationType;
import org.springframework.boot.builder.SpringApplicationBuilder;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;
import tools.jackson.databind.JsonNode;

public class TourHubImportCommand {
    private static final DateTimeFormatter MONTH_FORMAT = DateTimeFormatter.ofPattern("uuuuMM");
    private static final int PAGE_SIZE = 100;
    private static final double MATCH_RADIUS_METERS = 350;
    private static final double AMBIGUOUS_DISTANCE_METERS = 50;

    public static void main(String[] args) {
        if (args.length > 2) throw new IllegalArgumentException("기준 월과 시도 코드 또는 ALL을 입력해 주세요.");
        String month = args.length > 0 && !args[0].isBlank()
                ? YearMonth.parse(args[0], MONTH_FORMAT).format(MONTH_FORMAT)
                : YearMonth.now(ZoneId.of("Asia/Seoul")).minusMonths(1).format(MONTH_FORMAT);
        String selectedArea = args.length > 1 ? args[1] : "26";
        if (!selectedArea.matches("[0-9]{2}|ALL")) throw new IllegalArgumentException("시도 코드 또는 ALL을 입력해 주세요.");
        var client = new TourApiClient(apiKey("TOUR_HUB_API_KEY"));
        var regionClient = new TourApiClient(apiKey("TOUR_API_KEY"));
        var provinceCodes = regionClient.regions(null).stream().map(item -> item.path("code").asText())
                .filter(code -> code.matches("[0-9]{2}|[0-9]{5}"))
                .filter(code -> "ALL".equals(selectedArea) || code.startsWith(selectedArea)).distinct().toList();
        if (provinceCodes.isEmpty()) throw new IllegalStateException("수집할 시도 코드를 찾을 수 없습니다.");

        try (var context = new SpringApplicationBuilder(TourImportCommand.ImportConfiguration.class)
                .web(WebApplicationType.NONE).run()) {
            var jdbc = context.getBean(JdbcTemplate.class);
            var transaction = new TransactionTemplate(context.getBean(PlatformTransactionManager.class));
            var failed = new ArrayList<String>();
            for (String province : provinceCodes) {
                try {
                    var districts = districtCodes(regionClient, province);
                    var hubs = districts.stream().flatMap(district -> fetch(client, month, district).stream()).toList();
                    if (hubs.isEmpty()) throw new IllegalStateException("선택한 월의 데이터가 없습니다.");
                    save(jdbc, transaction, month, province.substring(0, 2), hubs);
                } catch (IllegalStateException failure) {
                    failed.add(province);
                    System.err.printf("Hub rankings failed: province=%s reason=%s%n", province, failure.getMessage());
                }
            }
            if (!failed.isEmpty()) throw new IllegalStateException("중심 관광지 수집 실패 지역: " + failed);
        }
    }

    private static List<String> districtCodes(TourApiClient regionClient, String province) {
        // 세종은 법정동 코드 목록에서 시도 대신 5자리 시군구 코드로 제공된다.
        if (province.length() == 5) return List.of(province);
        return regionClient.regions(province).stream().map(item -> item.path("code").asText())
                .filter(code -> code.matches("[0-9]{3}")).map(code -> province + code).distinct().toList();
    }

    private static void save(JdbcTemplate jdbc, TransactionTemplate transaction, String month, String area, List<Hub> hubs) {
        var attractions = jdbc.query("""
                SELECT a.attraction_id, a.title, a.latitude, a.longitude, r.region_code
                FROM attractions a JOIN regions r ON r.region_id = a.region_id
                JOIN regions p ON p.region_id = COALESCE(r.parent_region_id, r.region_id)
                WHERE p.region_code IN (?, ?) AND a.is_active = TRUE
                """, (row, index) -> new LocalAttraction(row.getLong("attraction_id"), row.getString("title"),
                row.getDouble("latitude"), row.getDouble("longitude"), row.getString("region_code")),
                area, area.equals("36") ? "36110" : area)
                .stream().collect(Collectors.groupingBy(row -> normalizedName(row.name())));
        var ranked = hubs.stream().map(hub -> new RankedHub(hub,
                match(hub, attractions.getOrDefault(normalizedName(hub.name()), List.of())))).toList();
        var districts = hubs.stream().map(Hub::district).distinct().toList();
        transaction.executeWithoutResult(status -> {
            for (String district : districts) {
                jdbc.update("DELETE FROM attraction_hub_rankings WHERE base_ym = ? AND district_code = ?", month, district);
            }
            jdbc.batchUpdate("""
                    INSERT INTO attraction_hub_rankings
                        (base_ym, area_code, district_code, hub_code, hub_name, hub_rank, latitude, longitude, attraction_id)
                    VALUES (?, ?, ?, ?, ?, ?, ?, ?, ?)
                    """, ranked, PAGE_SIZE, (statement, row) -> {
                Hub hub = row.hub();
                statement.setString(1, month);
                statement.setString(2, area);
                statement.setString(3, hub.district());
                statement.setString(4, hub.code());
                statement.setString(5, hub.name());
                statement.setInt(6, hub.rank());
                statement.setBigDecimal(7, hub.latitude());
                statement.setBigDecimal(8, hub.longitude());
                statement.setObject(9, row.attractionId(), Types.BIGINT);
            });
        });
        long matched = ranked.stream().filter(row -> row.attractionId() != null).count();
        System.out.printf("Hub rankings: area=%s month=%s districts=%d stored=%d matched=%d unmatched=%d%n",
                area, month, districts.size(), ranked.size(), matched, ranked.size() - matched);
    }

    private static String apiKey(String name) {
        String key = System.getenv(name);
        if (key == null || key.isBlank()) throw new IllegalStateException(name + " 인증키를 설정해 주세요.");
        return decodeKey(key.strip());
    }

    private static String decodeKey(String key) {
        if (!key.contains("%")) return key;
        try {
            return java.net.URLDecoder.decode(key.replace("+", "%2B"), java.nio.charset.StandardCharsets.UTF_8);
        } catch (IllegalArgumentException ex) {
            throw new IllegalArgumentException("TOUR_HUB_API_KEY 인증키 인코딩을 확인해 주세요.");
        }
    }

    private static List<Hub> fetch(TourApiClient client, String month, String district) {
        var first = client.hubRankings(month, district, 1, PAGE_SIZE);
        int total = first.total();
        if (total > 1000) {
            throw new IllegalStateException("중심 관광지 응답 건수를 확인해 주세요. month=" + month + " district=" + district);
        }
        // 100위 동순위가 있으면 두 번째 페이지에도 항목이 들어온다.
        List<Hub> hubs = new ArrayList<>(total);
        int lastPage = (total + PAGE_SIZE - 1) / PAGE_SIZE;
        for (int page = 1; page <= lastPage; page++) {
            var result = page == 1 ? first : client.hubRankings(month, district, page, PAGE_SIZE);
            if (result.total() != total || result.items().size() != Math.min(PAGE_SIZE, total - hubs.size())) {
                throw new IllegalStateException("중심 관광지 응답 페이지가 일치하지 않습니다. district=" + district + " page=" + page);
            }
            for (JsonNode item : result.items()) hubs.add(parse(item, month, district));
        }
        if (hubs.stream().map(Hub::code).distinct().count() != hubs.size()) {
            throw new IllegalStateException("중복된 중심 관광지 코드가 있습니다. district=" + district);
        }
        return hubs;
    }

    private static Hub parse(JsonNode item, String month, String district) {
        try {
            String code = item.path("hubTatsCd").asText();
            String name = item.path("hubTatsNm").asText().strip();
            int rank = Integer.parseInt(item.path("hubRank").asText());
            BigDecimal latitude = new BigDecimal(item.path("mapY").asText());
            BigDecimal longitude = new BigDecimal(item.path("mapX").asText());
            if (!month.equals(item.path("baseYm").asText()) || !district.equals(item.path("signguCd").asText())
                    || !code.matches("[a-zA-Z0-9_-]{1,64}") || name.isEmpty() || name.length() > 255
                    || rank < 1 || rank > 100 || latitude.abs().doubleValue() > 90 || longitude.abs().doubleValue() > 180) {
                throw new IllegalArgumentException();
            }
            return new Hub(district, code, name, rank, latitude, longitude);
        } catch (IllegalArgumentException failure) {
            throw new IllegalStateException("중심 관광지 행의 필드를 확인해 주세요. district=" + district);
        }
    }

    static String normalizedName(String name) {
        String normalized = Normalizer.normalize(name, Normalizer.Form.NFKC)
                .toLowerCase(Locale.ROOT).replaceAll("[^\\p{L}\\p{N}]", "");
        return switch (normalized) {
            case "n서울타워", "남산타워" -> "남산서울타워";
            default -> normalized;
        };
    }

    static Long match(Hub hub, List<LocalAttraction> candidates) {
        var nearby = candidates.stream()
                .filter(row -> hub.district().equals(row.district()) || hub.district().substring(0, 2).equals(row.district()))
                .map(row -> new Match(row.id(), GeoDistance.meters(
                        hub.latitude().doubleValue(), hub.longitude().doubleValue(), row.latitude(), row.longitude())))
                .filter(row -> row.meters() <= MATCH_RADIUS_METERS)
                .sorted(Comparator.comparingDouble(Match::meters)).limit(2).toList();
        if (nearby.isEmpty() || nearby.size() == 2 && nearby.get(1).meters() - nearby.get(0).meters() < AMBIGUOUS_DISTANCE_METERS) {
            return null;
        }
        return nearby.get(0).id();
    }

    record Hub(String district, String code, String name, int rank, BigDecimal latitude, BigDecimal longitude) {}
    record LocalAttraction(long id, String name, double latitude, double longitude, String district) {}
    private record RankedHub(Hub hub, Long attractionId) {}
    private record Match(long id, double meters) {}
}
