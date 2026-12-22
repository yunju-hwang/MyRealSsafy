package com.ssafy.myrealssafy.ai.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.transport.KtxTimetable.Station;
import com.ssafy.myrealssafy.transport.KtxTimetable.TimeMode;
import com.ssafy.myrealssafy.transport.KtxTimetable.Train;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import org.junit.jupiter.api.Test;

class KtxSelectionTest {
    @Test
    void selectsSecondTrainWithItsOwnArrivalAndFareAndNeverSilentlySubstitutes() {
        var day = LocalDate.of(2030, 1, 12);
        var first = new Train("0011", "KTX", Station.SEOUL, Station.BUSAN, day.atTime(8, 0), day.atTime(10, 30), 59800L, "TAGO");
        var chosen = new Train("0015", "KTX", Station.SEOUL, Station.BUSAN, day.atTime(9, 30), day.atTime(12, 15), 54400L, "TAGO");
        var selection = new AiPlanSuggestionService.KtxSelection(Station.SEOUL, Station.BUSAN, day, LocalTime.of(8, 0),
                TimeMode.DEPART_AFTER, "0015", chosen.departureAt());
        assertEquals(chosen, AiPlanSuggestionService.matchTrain(List.of(first, chosen), selection, day));
        assertEquals("KTX_SELECTION_UNAVAILABLE", assertThrows(ApiException.class,
                () -> AiPlanSuggestionService.matchTrain(List.of(first), selection, day)).code());
    }
}
