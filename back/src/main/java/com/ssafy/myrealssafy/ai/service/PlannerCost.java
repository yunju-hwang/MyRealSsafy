package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.List;
import java.util.Locale;
import java.util.Objects;
import java.util.regex.Pattern;
import org.springframework.http.HttpStatus;

final class PlannerCost {
    private static final Pattern FREE_OUTDOOR = Pattern.compile("해수욕장|해변|산책로|산책길|문화마을|광장|둘레길|수변공원|시민공원|근린공원|이바구길|테마거리");

    private PlannerCost() {}

    static Limit limit(int days, int travelers, String transport, BigDecimal budget) {
        long personDays = (long) days * travelers;
        long meals = 15_000L * personDays;
        long transit = switch (Objects.toString(transport, "").strip().toUpperCase(Locale.ROOT)) {
            case "도보", "자전거", "WALK", "WALKING", "BICYCLE", "BIKE" -> 0;
            case "렌터카", "RENTAL_CAR" -> 60_000L * days;
            case "자가용", "CAR" -> 15_000L * days;
            default -> 4_000L * personDays;
        };
        long lodging = 50_000L * (days - 1) * ((travelers + 1L) / 2);
        long fixed = meals + transit + lodging;
        if (budget == null) return new Limit(meals, transit, lodging, null);
        if (budget.compareTo(BigDecimal.valueOf(fixed)) < 0) throw insufficient();
        BigDecimal daily = budget.subtract(BigDecimal.valueOf(fixed)).divide(BigDecimal.valueOf(days), 0, RoundingMode.DOWN);
        return new Limit(meals, transit, lodging, daily.longValueExact());
    }

    static long stop(String name, int type, int travelers) {
        long perPerson = switch (type) {
            case 12 -> FREE_OUTDOOR.matcher(name).find() ? 0 : 3_000;
            case 14, 15 -> 6_000;
            case 28 -> 20_000;
            case 32 -> 50_000;
            case 39 -> 7_000;
            case 38 -> 0;
            default -> 3_000;
        };
        return perPerson * travelers;
    }

    static ApiException insufficient() {
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "AI_BUDGET_INSUFFICIENT",
                "현재 추정 비용으로는 인원·기간에 맞는 일정을 배정하기 어려워요. 예산이나 여행 조건을 조정해 주세요.");
    }

    record Limit(long meals, long transport, long lodging, Long dailyActivityLimit) {
        boolean permits(long cost) { return dailyActivityLimit == null || cost <= dailyActivityLimit; }

        Estimate estimate(long activities) {
            return new Estimate("KRW", meals, transport, lodging, activities, meals + transport + lodging + activities, null,
                    List.of("식비는 1인 하루 15,000원 기준", "숙박은 2인 1실, 1박 50,000원 기준",
                            "음식점 방문 활동비는 추가 간식·식음료 기준", "시설별 실시간 요금 대신 유형별 추정치 사용",
                            "출발지 왕복 교통비와 쇼핑·개인 지출 제외"));
        }
    }

    public record Estimate(String currency, long meals, long transport, long lodging, long activities,
                           long total, Long intercityFare, List<String> assumptions) {
        Estimate withIntercityFare(Long fare) {
            if (fare == null) return this;
            var notes = new java.util.ArrayList<>(assumptions);
            notes.removeIf(note -> note.startsWith("출발지 왕복"));
            notes.add("조회한 편도 열차·버스 성인 운임 포함, 귀가 교통비와 개인 지출 제외");
            return new Estimate(currency, meals, transport, lodging, activities, total + fare, fare, List.copyOf(notes));
        }
    }
}
