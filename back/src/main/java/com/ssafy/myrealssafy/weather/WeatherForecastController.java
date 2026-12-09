package com.ssafy.myrealssafy.weather;

import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import java.math.BigDecimal;
import java.time.LocalDate;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class WeatherForecastController {
    private final WeatherForecastService forecasts;

    WeatherForecastController(WeatherForecastService forecasts) {
        this.forecasts = forecasts;
    }

    @GetMapping("/api/v1/external/weather")
    ApiResponse<WeatherForecastService.DayForecast> forecast(
            @RequestParam("latitude") @DecimalMin("-90") @DecimalMax("90") BigDecimal latitude,
            @RequestParam("longitude") @DecimalMin("-180") @DecimalMax("180") BigDecimal longitude,
            @RequestParam(name = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return ApiResponse.success("날씨 예보 조회 완료", forecasts.dailyForecast(latitude, longitude, date));
    }
}
