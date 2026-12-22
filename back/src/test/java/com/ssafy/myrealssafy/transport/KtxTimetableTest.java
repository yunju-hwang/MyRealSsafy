package com.ssafy.myrealssafy.transport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.ssafy.myrealssafy.transport.KtxTimetable.Query;
import com.ssafy.myrealssafy.transport.KtxTimetable.Station;
import com.ssafy.myrealssafy.transport.KtxTimetable.TimeMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class KtxTimetableTest {
    private final LocalDate day = LocalDate.of(2030, 1, 12);

    @Test
    void parsesKtxAndFiltersOutOtherTrains() {
        var json = JsonMapper.builder().build();
        String payload = """
                {"traingradename":"KTX-산천","trainno":121,"depplandtime":20300112083000,
                 "arrplandtime":20300112105000,"adultcharge":59800}
                """;
        var train = KtxTimetable.parse(json.readTree(payload), Station.SEOUL, Station.BUSAN);
        assertEquals("121", train.trainNumber());
        assertEquals(day.atTime(10, 50), train.arrivalAt());
        assertEquals(59800L, train.adultFare());
        assertNull(KtxTimetable.parse(json.readTree(payload.replace("KTX-산천", "무궁화호")), Station.SEOUL, Station.BUSAN));
    }

    @Test
    void recommendsClosestEligibleServiceWithEitherTimeConstraint() {
        var now = day.atTime(7, 30);
        var past = train("1", 7, 9);
        var morning = train("2", 8, 10);
        var later = train("3", 9, 11);
        var late = train("4", 10, 12);
        var trains = List.of(late, later, past, morning);
        assertEquals(List.of(later, morning), KtxTimetable.select(query(11, TimeMode.ARRIVE_BY), trains, now));
        assertEquals(List.of(later, late), KtxTimetable.select(query(9, TimeMode.DEPART_AFTER), trains, now));
    }

    private Query query(int hour, TimeMode mode) {
        return new Query(Station.SEOUL, Station.BUSAN, day, LocalTime.of(hour, 0), mode);
    }

    private KtxTimetable.Train train(String number, int depHour, int arrHour) {
        LocalDateTime departure = day.atTime(depHour, 0);
        return new KtxTimetable.Train(number, "KTX", Station.SEOUL, Station.BUSAN, departure,
                day.atTime(arrHour, 0), 59800L, "TAGO");
    }
}
