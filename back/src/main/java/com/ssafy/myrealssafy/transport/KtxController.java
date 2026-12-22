package com.ssafy.myrealssafy.transport;

import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RestController;

@RestController
class KtxController {
    private final KtxTimetable timetable;

    KtxController(KtxTimetable timetable) { this.timetable = timetable; }

    @GetMapping("/api/v1/transport/ktx")
    ApiResponse<List<KtxTimetable.Train>> list(@Valid @ModelAttribute KtxTimetable.Query query) {
        return ApiResponse.success("KTX 시간표 조회 완료", timetable.recommend(query));
    }
}
