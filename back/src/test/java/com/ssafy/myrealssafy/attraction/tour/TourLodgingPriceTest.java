package com.ssafy.myrealssafy.attraction.tour;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

class TourLodgingPriceTest {
    @Test
    void usesCheapestCombinationForWholeGroupAndIgnoresMissingFees() {
        var rooms = List.of(room("60000", "2"), room("100000", "4"), room("0", "2"), room("500", "2"));
        assertEquals(60_000, TourLodgingPrice.cheapest(rooms, 2).getAsLong());
        assertEquals(100_000, TourLodgingPrice.cheapest(rooms, 4).getAsLong());
        assertTrue(TourLodgingPrice.cheapest(List.of(room("0", "2")), 2).isEmpty());
    }

    private static JsonNode room(String fee, String capacity) {
        return JsonMapper.builder().build().readTree("{\"roomoffseasonminfee1\":\"%s\",\"roombasecount\":\"%s\"}".formatted(fee, capacity));
    }
}
