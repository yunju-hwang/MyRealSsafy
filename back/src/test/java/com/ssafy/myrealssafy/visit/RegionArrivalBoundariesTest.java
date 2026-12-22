package com.ssafy.myrealssafy.visit;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotEquals;

import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class RegionArrivalBoundariesTest {
    @Test
    void includesBusanDistrictsOutsideTheCoarseProvinceOutline() throws Exception {
        var boundaries = new RegionArrivalBoundaries(JsonMapper.builder().build());
        assertEquals("26", boundaries.regionAt(35.244, 129.222)); // 기장군청
        assertEquals("26", boundaries.regionAt(35.324, 129.177)); // 정관읍
        assertEquals("26", boundaries.regionAt(35.173, 128.938)); // 김해공항
        assertNotEquals("26", boundaries.regionAt(35.2285, 128.8894)); // 김해시청
    }
}
