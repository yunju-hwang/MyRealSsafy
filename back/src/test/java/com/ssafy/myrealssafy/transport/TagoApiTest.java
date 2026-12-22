package com.ssafy.myrealssafy.transport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.transport.TagoApi.Service;
import java.util.Map;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class TagoApiTest {
    private final TagoApi tago = new TagoApi("", "", "", "", "", "", JsonMapper.builder().build());

    @Test
    void readsSingleItemAndEmptyItems() {
        String response = "{\"response\":{\"header\":{\"resultCode\":\"00\"},\"body\":{\"items\":%s,\"totalCount\":%d}}}";
        assertEquals(1, tago.parse(Service.CITY_BUS, response.formatted("{\"item\":{\"nodeid\":\"A\"}}", 1)).items().size());
        assertEquals(0, tago.parse(Service.CITY_BUS, response.formatted("\"\"", 0)).items().size());
    }

    @Test
    void distinguishesMissingKeyFromPendingApproval() {
        assertEquals("CITY_BUS_API_NOT_CONFIGURED", code(() -> tago.fetch(Service.CITY_BUS, "any", Map.of(), 1, 1)));
        assertEquals("CITY_BUS_API_NOT_APPROVED", code(() -> tago.parse(Service.CITY_BUS,
                "<OpenAPI_ServiceResponse><returnReasonCode>30</returnReasonCode></OpenAPI_ServiceResponse>")));
        assertEquals("train", TagoApi.keyOr(" ", "train"));
    }

    private static String code(org.junit.jupiter.api.function.Executable action) {
        return assertThrows(ApiException.class, action).code();
    }
}
