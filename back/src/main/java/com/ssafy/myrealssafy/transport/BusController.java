package com.ssafy.myrealssafy.transport;

import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/transport/buses")
class BusController {
    private final BusTimetable buses;

    BusController(BusTimetable buses) { this.buses = buses; }

    @GetMapping("/terminals")
    ApiResponse<BusTimetable.TerminalPage> terminals(@RequestParam("type") BusTimetable.Type type,
            @RequestParam(name = "keyword", required = false) @Size(max = 50) String keyword,
            @RequestParam(name = "cityCode", required = false) @Pattern(regexp = "[0-9]{1,3}") String cityCode,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) @Max(999) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.success("버스 터미널 조회 완료", buses.terminals(type, keyword, cityCode, page, size));
    }

    @GetMapping
    ApiResponse<List<BusTimetable.Trip>> list(@RequestParam("type") BusTimetable.Type type,
            @Valid @ModelAttribute BusTimetable.Query query) {
        return ApiResponse.success("버스 시간표 조회 완료", buses.trips(type, query));
    }
}
