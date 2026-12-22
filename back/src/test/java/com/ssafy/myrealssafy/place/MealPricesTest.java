package com.ssafy.myrealssafy.place;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.util.List;
import org.junit.jupiter.api.Test;

class MealPricesTest {
    private final MealPrices prices = new MealPrices();

    @Test
    void matchesStoreByRoadAddressAndName() {
        var store = prices.find("부잣집밀면 본점", "부산 부산진구 새싹로8번길 32").orElseThrow();
        assertEquals(new MealPrices.Menu("물밀면", 6_000), store.menus().get(0));
        assertTrue(prices.find("다른가게", "부산 부산진구 새싹로8번길 32").isEmpty());
        assertTrue(prices.find("부잣집밀면", "서울 중구 새싹로8번길 32").isEmpty());
        assertTrue(prices.find("부잣집밀면", null).isEmpty());
    }

    @Test
    void readsQuotedCellsAndAverages() {
        assertEquals(List.of("a", "b,\"c\"", ""), MealPrices.cells("a,\"b,\"\"c\"\"\","));
        assertEquals(9_071, MealPrices.average("해물칼국수").orElseThrow());
        assertTrue(MealPrices.average("파스타").isEmpty());
    }
}
