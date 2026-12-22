package com.ssafy.myrealssafy.place;

import static org.junit.jupiter.api.Assertions.assertEquals;

import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class KakaoPlacesTest {
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void readsPlacesAndUsesSecureLink() {
        var places = KakaoPlaces.parse(json.readTree("""
                {"documents":[{"id":"1","place_name":"해목","category_name":"음식점 > 일식","road_address_name":"","address_name":"부산 우동",
                  "phone":"051","place_url":"http://place.map.kakao.com/1","x":"129.15","y":"35.16"},{"id":"2","place_name":""}]}
                """));
        assertEquals(1, places.size());
        assertEquals("부산 우동", places.get(0).address());
        assertEquals("https://place.map.kakao.com/1", places.get(0).url());
    }

    @Test
    void worksWithoutKey() {
        assertEquals(List.of(), new KakaoPlaces("", "", json).nearby(KakaoPlaces.Group.CAFE, 35.1, 129.1, 1_000));
    }
}
