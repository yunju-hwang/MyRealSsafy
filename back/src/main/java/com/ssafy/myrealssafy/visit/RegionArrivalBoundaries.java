package com.ssafy.myrealssafy.visit;

import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.io.IOException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import org.springframework.core.io.ClassPathResource;
import org.springframework.stereotype.Component;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Component
class RegionArrivalBoundaries {
    private static final double METERS_PER_DEGREE = 111_000;
    private final Map<String, Boundary> boundaries;

    RegionArrivalBoundaries(JsonMapper mapper) throws IOException {
        var loaded = new HashMap<String, Boundary>();
        try (var input = new ClassPathResource("region-arrival/seoul-busan.geojson").getInputStream()) {
            for (var feature : mapper.readTree(input).path("features")) {
                var geometry = feature.path("geometry");
                var coordinates = geometry.path("coordinates");
                var area = new Path2D.Double(Path2D.WIND_EVEN_ODD);
                var edges = new ArrayList<Line2D.Double>();
                switch (geometry.path("type").asText()) {
                    case "Polygon" -> addPolygon(coordinates, area, edges);
                    case "MultiPolygon" -> coordinates.forEach(polygon -> addPolygon(polygon, area, edges));
                    default -> throw new IllegalStateException("Unsupported region boundary geometry");
                }
                loaded.put(feature.path("properties").path("shapeISO").asText().substring(3),
                        new Boundary(area, List.copyOf(edges)));
            }
        }
        if (!loaded.keySet().equals(java.util.Set.of("11", "26"))) {
            throw new IllegalStateException("Seoul and Busan boundaries are required");
        }
        boundaries = Map.copyOf(loaded);
    }

    String regionAt(double latitude, double longitude, double accuracy) {
        double longitudeScale = METERS_PER_DEGREE * Math.cos(Math.toRadians(latitude));
        for (var entry : boundaries.entrySet()) {
            var boundary = entry.getValue();
            if (!boundary.area().contains(longitude, latitude)) continue;
            boolean nearBorder = boundary.edges().stream().anyMatch(edge -> Line2D.ptSegDist(
                    (edge.x1 - longitude) * longitudeScale, (edge.y1 - latitude) * METERS_PER_DEGREE,
                    (edge.x2 - longitude) * longitudeScale, (edge.y2 - latitude) * METERS_PER_DEGREE,
                    0, 0) <= accuracy);
            if (!nearBorder) return entry.getKey();
        }
        return null;
    }

    private static void addPolygon(JsonNode polygon, Path2D.Double area, List<Line2D.Double> edges) {
        for (var ring : polygon) {
            var first = ring.get(0);
            area.moveTo(first.get(0).asDouble(), first.get(1).asDouble());
            for (int index = 1; index < ring.size(); index++) {
                var previous = ring.get(index - 1);
                var next = ring.get(index);
                area.lineTo(next.get(0).asDouble(), next.get(1).asDouble());
                edges.add(new Line2D.Double(previous.get(0).asDouble(), previous.get(1).asDouble(),
                        next.get(0).asDouble(), next.get(1).asDouble()));
            }
            area.closePath();
        }
    }

    private record Boundary(Path2D.Double area, List<Line2D.Double> edges) {}
}
