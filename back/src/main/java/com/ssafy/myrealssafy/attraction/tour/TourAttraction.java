package com.ssafy.myrealssafy.attraction.tour;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.time.format.ResolverStyle;
import java.util.Map;
import tools.jackson.databind.JsonNode;

public record TourAttraction(long contentId, int typeId, String title, String districtCode, String address,
        String detailAddress, BigDecimal latitude, BigDecimal longitude, String telephone,
        LocalDateTime modifiedAt, String image) {
    static final Map<Integer, String> TYPES = Map.of(
            12, "관광지", 14, "문화시설", 15, "축제공연행사", 25, "여행코스",
            28, "레포츠", 32, "숙박", 38, "쇼핑", 39, "음식점");
    private static final DateTimeFormatter MODIFIED_FORMAT =
            DateTimeFormatter.ofPattern("uuuuMMddHHmmss").withResolverStyle(ResolverStyle.STRICT);

    static TourAttraction from(JsonNode item, String province) {
        long id = Long.parseLong(field(item, "contentid", 19));
        int type = Integer.parseInt(field(item, "contenttypeid", 3));
        String title = field(item, "title", 255);
        boolean sejong = "36110".equals(province);
        String district = field(item, "lDongSignguCd", sejong ? 5 : 3);
        require(id > 0, "contentid");
        require(TYPES.containsKey(type), "contenttypeid");
        require(!title.isEmpty(), "title");
        require(province.equals(field(item, "lDongRegnCd", sejong ? 5 : 2)), "lDongRegnCd");
        require(district.matches(sejong ? "36110|" : "[0-9]{3}|"), "lDongSignguCd");
        if (sejong) district = "";
        BigDecimal latitude = coordinate(item, "mapy", 90);
        BigDecimal longitude = coordinate(item, "mapx", 180);
        if (latitude.signum() == 0 && longitude.signum() == 0) {
            throw new IllegalArgumentException("관광지 좌표가 누락됐습니다.");
        }
        String modified = field(item, "modifiedtime", 14);
        String image = field(item, "firstimage", 1000);
        return new TourAttraction(id, type, title, district, nullable(field(item, "addr1", 500)),
                nullable(field(item, "addr2", 255)), latitude, longitude, nullable(field(item, "tel", 50)),
                modified.isEmpty() ? null : LocalDateTime.parse(modified, MODIFIED_FORMAT),
                image.startsWith("https://") || image.startsWith("http://") ? image : null);
    }

    private static void require(boolean valid, String fieldName) {
        if (!valid) {
            throw new IllegalArgumentException("필수 관광지 필드 값 오류 (" + fieldName + ").");
        }
    }

    static String field(JsonNode item, String name, int maxLength) {
        String value = item.path(name).asText("").strip();
        if (value.length() > maxLength) {
            throw new IllegalArgumentException("TourAPI 필드 길이 초과 (" + name + ").");
        }
        return value;
    }

    private static BigDecimal coordinate(JsonNode item, String name, int limit) {
        BigDecimal value = new BigDecimal(field(item, name, 30));
        if (value.abs().compareTo(BigDecimal.valueOf(limit)) > 0) {
            throw new IllegalArgumentException("관광지 좌표 범위를 벗어났습니다.");
        }
        return value;
    }

    private static String nullable(String value) {
        return value.isEmpty() ? null : value;
    }
}
