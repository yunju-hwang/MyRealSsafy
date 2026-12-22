package com.ssafy.myrealssafy.transport;

import com.ssafy.myrealssafy.global.geo.GeoDistance;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import org.springframework.stereotype.Service;
import tools.jackson.databind.JsonNode;

/** TAGO 정류소·노선 정보로 두 지점을 환승 없이 잇는 시내버스를 찾는다. */
@Service
class CityBusRoutes {
    private static final String STOPS = "BusSttnInfoInqireService/";
    private static final String ROUTES = "BusRouteInfoInqireService/";
    private static final int NEAREST_STOPS = 4;
    private static final int MAX_ROUTES = 3;
    private static final double METERS_PER_MINUTE = 300; // 정차 시간을 포함해 시속 약 18km
    static final int WAIT_MINUTES = 8;
    private final TagoApi tago;

    CityBusRoutes(TagoApi tago) { this.tago = tago; }

    Optional<Direct> findDirect(double fromLatitude, double fromLongitude, double toLatitude, double toLongitude) {
        var boarding = nearest(fromLatitude, fromLongitude);
        if (boarding.isEmpty()) return Optional.empty();
        var alighting = nearest(toLatitude, toLongitude);
        if (alighting.isEmpty()) return Optional.empty();
        var departing = routes(boarding);
        if (departing.isEmpty()) return Optional.empty();
        var arriving = routes(alighting);
        // 정류소가 가까운 순서로 담겨 있으므로 앞쪽 노선부터 확인하면 호출 수를 줄일 수 있다.
        return departing.values().stream().filter(route -> arriving.containsKey(route.id())).limit(MAX_ROUTES)
                .map(route -> ride(route, stopsOf(route), boarding, alighting)).filter(Objects::nonNull)
                .min(Comparator.comparingInt(Direct::totalMinutes));
    }

    private List<Stop> nearest(double latitude, double longitude) {
        return tago.fetchAll(TagoApi.Service.CITY_BUS, STOPS + "getCrdntPrxmtSttnList",
                        Map.of("gpsLati", String.valueOf(latitude), "gpsLong", String.valueOf(longitude))).stream()
                .map(row -> stop(row, latitude, longitude)).filter(Objects::nonNull)
                .sorted(Comparator.comparingDouble(Stop::walkMeters)).limit(NEAREST_STOPS).toList();
    }

    private Map<String, Route> routes(List<Stop> stops) {
        var routes = new LinkedHashMap<String, Route>();
        for (var stop : stops) {
            for (var row : tago.fetchAll(TagoApi.Service.CITY_BUS, STOPS + "getSttnThrghRouteList",
                    Map.of("cityCode", stop.cityCode(), "nodeid", stop.id()))) {
                String id = row.path("routeid").asText("");
                if (!id.isBlank()) {
                    routes.putIfAbsent(id, new Route(id, row.path("routeno").asText(""), row.path("routetp").asText(""), stop.cityCode()));
                }
            }
        }
        return routes;
    }

    private List<JsonNode> stopsOf(Route route) {
        return tago.fetchAll(TagoApi.Service.CITY_BUS, ROUTES + "getRouteAcctoThrghSttnList",
                Map.of("cityCode", route.cityCode(), "routeId", route.id()));
    }

    /** 노선 순번에서 승차 정류소가 하차 정류소보다 앞서는 구간만 인정해 반대 방향 버스를 제외한다. */
    static Direct ride(Route route, List<JsonNode> rows, List<Stop> boarding, List<Stop> alighting) {
        var path = rows.stream().filter(row -> row.path("nodeord").asInt(0) > 0)
                .sorted(Comparator.comparingInt(row -> row.path("nodeord").asInt())).toList();
        var travelled = new ArrayList<Double>();
        double distance = 0;
        for (int i = 0; i < path.size(); i++) {
            if (i > 0) {
                distance += GeoDistance.meters(path.get(i - 1).path("gpslati").asDouble(), path.get(i - 1).path("gpslong").asDouble(),
                        path.get(i).path("gpslati").asDouble(), path.get(i).path("gpslong").asDouble());
            }
            travelled.add(distance);
        }
        Direct best = null;
        for (int from = 0; from < path.size(); from++) {
            var board = match(boarding, path.get(from));
            if (board == null) continue;
            for (int to = from + 1; to < path.size(); to++) {
                var alight = match(alighting, path.get(to));
                if (alight == null) continue;
                double meters = travelled.get(to) - travelled.get(from);
                int walk = TransportRecommender.walkMinutes(board.walkMeters() + alight.walkMeters());
                int ride = Math.max(2, (int) Math.ceil(meters / METERS_PER_MINUTE));
                if (best == null || walk + ride < best.walkMinutes() + best.rideMinutes()) {
                    best = new Direct(route.number(), route.type(), board.name(), alight.name(), to - from, Math.round(meters),
                            walk, ride, WAIT_MINUTES + walk + ride);
                }
            }
        }
        return best;
    }

    private static Stop match(List<Stop> stops, JsonNode row) {
        String id = row.path("nodeid").asText("");
        return stops.stream().filter(stop -> stop.id().equals(id)).findFirst().orElse(null);
    }

    static Stop stop(JsonNode row, double latitude, double longitude) {
        String id = row.path("nodeid").asText("");
        String cityCode = row.path("citycode").asText("");
        double stopLatitude = row.path("gpslati").asDouble(0);
        double stopLongitude = row.path("gpslong").asDouble(0);
        if (id.isBlank() || cityCode.isBlank() || stopLatitude == 0 || stopLongitude == 0) return null;
        return new Stop(id, row.path("nodenm").asText(""), cityCode,
                GeoDistance.meters(latitude, longitude, stopLatitude, stopLongitude));
    }

    record Stop(String id, String name, String cityCode, double walkMeters) {}
    record Route(String id, String number, String type, String cityCode) {}
    /** 소요 시간은 정류소 간 직선거리로 계산한 추정치다. */
    record Direct(String routeNumber, String routeType, String boardingStop, String alightingStop, int stopCount,
                  long distanceMeters, int walkMinutes, int rideMinutes, int totalMinutes) {}
}
