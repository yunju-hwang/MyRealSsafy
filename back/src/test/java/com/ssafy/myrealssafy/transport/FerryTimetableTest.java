package com.ssafy.myrealssafy.transport;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

import com.ssafy.myrealssafy.transport.FerryTimetable.Port;
import java.time.LocalDateTime;
import org.junit.jupiter.api.Test;
import tools.jackson.databind.json.JsonMapper;

class FerryTimetableTest {
    @Test
    void keepsOnlyFerriesToJejuIsland() {
        var json = JsonMapper.builder().build();
        String row = """
                {"arrPlaceNm":"제주도","depPlandTime":202612260800,"arrPlandTime":202612260806,"charge":77400,"vihicleNm":"산타모니카"}
                """;
        assertEquals(new FerryTimetable.Ferry("진도항", "산타모니카", LocalDateTime.of(2026, 12, 26, 8, 0), 90),
                FerryTimetable.parse(json.readTree(row), Port.JINDO, 90));
        assertNull(FerryTimetable.parse(json.readTree(row.replace("제주도", "하추자도_신양")), Port.JINDO, 90));
    }
}
