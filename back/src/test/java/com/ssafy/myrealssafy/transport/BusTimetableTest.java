package com.ssafy.myrealssafy.transport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class BusTimetableTest {
    private final JsonMapper json = JsonMapper.builder().build();

    @Test
    void parsesExpressBusTerminalAndMinutePrecisionSchedule() {
        var terminal = BusTimetable.terminal(json.readTree("""
                {"terminalId":"NAEK010","terminalNm":"서울경부"}
                """));
        var trip = BusTimetable.trip(BusTimetable.Type.EXPRESS, json.readTree("""
                {"depPlaceNm":"서울경부","arrPlaceNm":"부산","depPlandTime":203001120930,
                 "arrPlandTime":"203001121335","gradeNm":"우등","charge":"39700"}
                """));
        assertEquals("NAEK010", terminal.terminalId());
        assertEquals(LocalTime.of(9, 30), trip.departureAt().toLocalTime());
        assertEquals(LocalTime.of(13, 35), trip.arrivalAt().toLocalTime());
        assertEquals(39700L, trip.adultFare());
    }

    @Test
    void unknownArrivalDoesNotMeetArrivalDeadline() {
        var trip = BusTimetable.trip(BusTimetable.Type.INTERCITY, json.readTree("""
                {"depplacenm":"서울남부","arrplacenm":"부산서부","depplandtime":"203001121030", "arrplandtime":0}
                """));
        var date = LocalDate.of(2030, 1, 12);
        var query = new BusTimetable.Query("NAI0671801", "NAI3214401", date, LocalTime.NOON, KtxTimetable.TimeMode.ARRIVE_BY);
        assertNull(trip.arrivalAt());
        assertEquals(List.of(), BusTimetable.select(query, List.of(trip), date.atStartOfDay()));
    }
}
