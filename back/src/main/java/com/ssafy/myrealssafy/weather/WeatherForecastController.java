package com.ssafy.myrealssafy.weather;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class WeatherForecastController {
    private static final int GUEST_LIMIT = 30;
    private static final RedisScript<Long> COUNT = RedisScript.of("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then redis.call('EXPIRE', KEYS[1], 60) end
            return count
            """, Long.class);
    private final WeatherForecastService forecasts;
    private final StringRedisTemplate redis;
    private final String prefix;

    WeatherForecastController(WeatherForecastService forecasts, StringRedisTemplate redis,
                              @Value("${app.weather.redis-key-prefix}") String prefix) {
        this.forecasts = forecasts;
        this.redis = redis;
        this.prefix = prefix;
    }

    /** 로그인 없이 좌표를 바꿔 가며 호출해 예보 API의 하루 한도를 소진하지 못하게 한다. */
    private void limitGuest(String address) {
        Long count;
        try {
            count = redis.execute(COUNT, List.of(prefix + ":weather:guest-rate:" + address));
        } catch (DataAccessException ex) {
            return;
        }
        if (count != null && count > GUEST_LIMIT) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED", "날씨 조회가 많습니다. 잠시 후 다시 시도해 주세요.");
        }
    }

    @GetMapping("/api/v1/external/weather")
    ApiResponse<WeatherForecastService.DayForecast> forecast(
            @RequestParam("latitude") @DecimalMin("33") @DecimalMax("39") BigDecimal latitude,
            @RequestParam("longitude") @DecimalMin("124") @DecimalMax("132") BigDecimal longitude,
            @RequestParam(name = "date", required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
            @AuthenticationPrincipal AccessSession session, HttpServletRequest request) {
        if (session == null) limitGuest(request.getRemoteAddr());
        return ApiResponse.success("날씨 예보 조회 완료", forecasts.dailyForecast(latitude, longitude, date));
    }
}
