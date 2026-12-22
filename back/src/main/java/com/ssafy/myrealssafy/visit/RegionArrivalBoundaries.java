package com.ssafy.myrealssafy.visit;

import com.ssafy.myrealssafy.global.geo.GeoDistance;
import java.awt.geom.Path2D;
import java.io.IOException;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
class RegionArrivalBoundaries {
    private static final List<String> DISTRICT_RESOLUTION_REGIONS = List.of("11", "26", "50");
    private final Map<String, Path2D.Double> boundaries;

    RegionArrivalBoundaries(JsonMapper mapper) throws IOException {
        var loaded = new HashMap<String, Path2D.Double>();
        try (var input = new ClassPathResource("region-arrival/korea.geojson").getInputStream()) {
            for (var feature : mapper.readTree(input).path("features")) {
                var geometry = feature.path("geometry");
                var coordinates = geometry.path("coordinates");
                var area = new Path2D.Double(Path2D.WIND_EVEN_ODD);
                switch (geometry.path("type").asText()) {
                    case "Polygon" -> addPolygon(coordinates, area);
                    case "MultiPolygon" -> coordinates.forEach(polygon -> addPolygon(polygon, area));
                    default -> throw new IllegalStateException("Unsupported region boundary geometry");
                }
                String code = feature.path("properties").path("regionCode").asText();
                if (!code.matches("[0-9]{2}") || loaded.putIfAbsent(code, area) != null) {
                    throw new IllegalStateException("Invalid or duplicate region code");
                }
            }
        }
        if (loaded.size() != 17) {
            throw new IllegalStateException("All 17 province-level boundaries are required");
        }
        boundaries = Map.copyOf(loaded);
    }

    String regionAt(double latitude, double longitude) {
        // 국가지도집의 동도·서도 기준점 주변은 시도 GeoJSON에서 생략되어 있다.
        if (GeoDistance.meters(latitude, longitude, 37.240778, 131.869556) <= 400
                || GeoDistance.meters(latitude, longitude, 37.241833, 131.865167) <= 400) return "99";
        for (String code : DISTRICT_RESOLUTION_REGIONS) {
            if (boundaries.get(code).contains(longitude, latitude)) return code;
        }
        String code = boundaries.entrySet().stream().filter(entry -> entry.getValue().contains(longitude, latitude))
                .map(Map.Entry::getKey).sorted().findFirst().orElse(null);
        // 경북 원본 도형에서 동쪽으로 분리된 섬 폴리곤은 울릉도다.
        return "47".equals(code) && longitude > 130 ? "99" : code;
    }

    private static void addPolygon(JsonNode polygon, Path2D.Double area) {
        for (var ring : polygon) {
            var first = ring.get(0);
            area.moveTo(first.get(0).asDouble(), first.get(1).asDouble());
            for (int index = 1; index < ring.size(); index++) {
                var next = ring.get(index);
                area.lineTo(next.get(0).asDouble(), next.get(1).asDouble());
            }
            area.closePath();
        }
    }

}
