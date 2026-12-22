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

    /** 식비는 1인 하루, 객실은 2인 1실 1박 기준의 추정 금액이다. */
    enum Tier {
        LOW(15_000, 50_000), MID(30_000, 100_000), HIGH(50_000, 200_000);
        final long meals;
        final long room;

        Tier(long meals, long room) {
            this.meals = meals;
            this.room = room;
        }

        /** 전체 인원의 1박 요금. 2인 1실이 기본이고 한 명이 늘 때마다 절반을 더한다. */
        long room(int travelers) { return room * Math.max(2, travelers) / 2; }
    }

    /** 고정 비용이 예산의 70%를 넘지 않는 가장 높은 등급을 고르고, 취향으로 정한 상한은 넘지 않는다. */
    static Tier tier(int days, int travelers, String transport, BigDecimal budget, Tier maximum) {
        if (budget == null) return maximum;
        for (int index = maximum.ordinal(); index > 0; index--) {
            var tier = Tier.values()[index];
            var fixed = limit(days, travelers, transport, null, tier);
            long total = fixed.meals() + fixed.transport() + fixed.lodging();
            if (BigDecimal.valueOf(total).compareTo(budget.multiply(new BigDecimal("0.7"))) <= 0) return tier;
        }
        return Tier.LOW;
    }

    static Limit limit(int days, int travelers, String transport, BigDecimal budget) {
        return limit(days, travelers, transport, budget, Tier.LOW);
    }

    static Limit limit(int days, int travelers, String transport, BigDecimal budget, Tier tier) {
        long personDays = (long) days * travelers;
        long meals = tier.meals * personDays;
        long transit = switch (Objects.toString(transport, "").strip().toUpperCase(Locale.ROOT)) {
            case "도보", "자전거", "WALK", "WALKING", "BICYCLE", "BIKE" -> 0;
            case "렌터카", "RENTAL_CAR" -> 60_000L * days;
            case "자가용", "CAR" -> 15_000L * days;
            default -> 4_000L * personDays;
        };
        long lodging = tier.room(travelers) * (days - 1);
        long fixed = meals + transit + lodging;
        if (budget == null) return new Limit(meals, transit, lodging, null, tier);
        if (budget.compareTo(BigDecimal.valueOf(fixed)) < 0) throw insufficient(fixed);
        BigDecimal daily = budget.subtract(BigDecimal.valueOf(fixed)).divide(BigDecimal.valueOf(days), 0, RoundingMode.DOWN);
        return new Limit(meals, transit, lodging, daily.longValueExact(), tier);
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

    static ApiException insufficient(long needed) {
        // 만 원 단위로 올려 안내한다.
        return new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "AI_BUDGET_INSUFFICIENT",
                "이 조건으로는 최소 약 %,d원이 필요해요. 예산을 늘리거나 기간·인원·교통편을 조정해 주세요.".formatted((needed + 9_999) / 10_000 * 10_000));
    }

    record Limit(long meals, long transport, long lodging, Long dailyActivityLimit, Tier tier) {
        boolean permits(long cost) { return dailyActivityLimit == null || cost <= dailyActivityLimit; }
    }

    /** 항목별 예산과 같은 금액으로 요약한다. transport는 현지 교통비, intercityFare는 지역 간 요금이다. */
    static Estimate summarize(PlannerBudget.Detail detail, Limit limit, Long intercityFare, boolean roundTrip) {
        long fare = intercityFare == null ? 0 : intercityFare;
        return new Estimate("KRW", detail.sum("식비"), detail.sum("교통") - fare, detail.sum("숙박"), detail.sum("관광"), detail.total(), intercityFare,
                List.of("일정에 넣은 식당·카페·숙소·관광지 금액을 합산", "식당을 정하지 않은 끼니는 간편식으로 계산",
                        "가격이 확인되지 않은 곳은 전국 평균이나 유형별 추정치 사용",
                        intercityFare == null ? "출발지 왕복 교통비와 쇼핑·개인 지출 제외"
                                : "%s 열차·버스·항공 성인 운임 포함, 쇼핑·개인 지출 제외".formatted(roundTrip ? "왕복" : "편도")));
    }

    public record Estimate(String currency, long meals, long transport, long lodging, long activities,
                           long total, Long intercityFare, List<String> assumptions) {}
}
