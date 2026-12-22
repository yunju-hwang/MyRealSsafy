package com.ssafy.myrealssafy.transport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.ssafy.myrealssafy.transport.FlightTimetable.Airport;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class FlightTimetableTest {
    private final JsonMapper json = JsonMapper.builder().build();
    private final String row = """
            {"airlineNm":"에어 부산","arrPlandTime":202612260755,"depPlandTime":202612260650,"economyCharge":50700,"prestigeCharge":0,"vihicleId":"BX8651"}
            """;

    @Test
    void parsesFlightAndTreatsZeroFareAsUnknown() {
        var flight = FlightTimetable.parse(json.readTree(row), Airport.GIMHAE, Airport.JEJU);
        assertEquals("에어부산", flight.airline());
        assertEquals(LocalDateTime.of(2026, 12, 26, 7, 55), flight.arrivalAt());
        assertEquals(50_700L, flight.adultFare());
        assertNull(FlightTimetable.parse(json.readTree(row.replace("50700", "0")), Airport.GIMHAE, Airport.JEJU).adultFare());
        assertNull(FlightTimetable.parse(json.readTree(row.replace("202612260755", "0")), Airport.GIMHAE, Airport.JEJU));
    }
}
