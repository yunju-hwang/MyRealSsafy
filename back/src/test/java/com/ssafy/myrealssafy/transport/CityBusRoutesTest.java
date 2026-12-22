package com.ssafy.myrealssafy.transport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class CityBusRoutesTest {
    private final JsonMapper json = JsonMapper.builder().build();
    private final List<JsonNode> route = List.of(node("B", 3, 35.120), node("A", 1, 35.100), node("M", 2, 35.110));

    @Test
    void findsDirectRouteThroughStopAndRouteLookups() {
        var tago = mock(TagoApi.class);
        when(tago.fetchAll(any(), eq("BusSttnInfoInqireService/getCrdntPrxmtSttnList"), any())).thenAnswer(call -> {
            Map<String, String> filters = call.getArgument(2);
            return List.of(filters.get("gpsLati").equals("35.1") ? node("A", 0, 35.100) : node("B", 0, 35.120));
        });
        when(tago.fetchAll(any(), eq("BusSttnInfoInqireService/getSttnThrghRouteList"), any()))
                .thenReturn(List.of(json.readTree("{\"routeid\":\"R1\",\"routeno\":1003,\"routetp\":\"급행버스\"}")));
        when(tago.fetchAll(any(), eq("BusRouteInfoInqireService/getRouteAcctoThrghSttnList"), any())).thenReturn(route);
        var direct = new CityBusRoutes(tago).findDirect(35.1, 129.0, 35.12, 129.0).orElseThrow();
        assertEquals("1003", direct.routeNumber());
        assertEquals("A정류소", direct.boardingStop());
        assertEquals("B정류소", direct.alightingStop());
        assertEquals(2, direct.stopCount());
        assertEquals(CityBusRoutes.WAIT_MINUTES + direct.walkMinutes() + direct.rideMinutes(), direct.totalMinutes());
    }

    @Test
    void rejectsRouteRunningInOppositeDirection() {
        var a = new CityBusRoutes.Stop("A", "A정류소", "21", 100);
        var b = new CityBusRoutes.Stop("B", "B정류소", "21", 100);
        assertNull(CityBusRoutes.ride(new CityBusRoutes.Route("R1", "1003", "", "21"), route, List.of(b), List.of(a)));
    }

    private JsonNode node(String id, int order, double latitude) {
        return json.readTree("""
                {"nodeid":"%s","nodenm":"%s정류소","nodeord":%d,"gpslati":%s,"gpslong":129.0,"citycode":21}
                """.formatted(id, id, order, latitude));
    }
}
