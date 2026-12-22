package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService.Day;
import com.ssafy.myrealssafy.ai.service.PlannerPlaces.Lodging;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** 일정에 실제로 들어간 항목으로 예산을 계산한다. 총액은 항목 금액의 합과 항상 같다. */
final class PlannerBudget {
    private PlannerBudget() {}

    static Detail build(List<Day> days, List<Lodging> lodgings, List<Line> fares, PlannerCost.Limit limit, int travelers, BigDecimal budget) {
        var lines = new ArrayList<>(fares);
        if (limit.transport() > 0) lines.add(new Line("교통", "현지 교통비", null, limit.transport(), "ESTIMATED", null));
        var stays = firstOfEachStay(lodgings);
        stays.forEach(item -> lines.add(new Line("숙박", "%s (%d박)".formatted(item.name(), item.nights()), item.checkIn(), item.totalPrice(),
                item.priceSource(), item.attractionId())));
        if (stays.isEmpty() && limit.lodging() > 0) lines.add(new Line("숙박", "숙박비", null, limit.lodging(), "ESTIMATED", null));
        long food = 0;
        for (var day : days) {
            for (var item : day.items()) {
                long cost = item.estimatedCost() == null ? 0 : item.estimatedCost();
                boolean meal = "MEAL".equals(item.kind()) || "CAFE".equals(item.kind());
                if (meal) food += cost;
                if (cost > 0) lines.add(new Line(meal ? "식비" : "관광", item.name(), day.travelDate(), cost,
                        item.price() == null ? "ESTIMATED" : item.price().source(), item.attractionId()));
            }
        }
        if (limit.meals() > food) lines.add(new Line("식비", "그 밖의 식사·간식", null, limit.meals() - food, "ESTIMATED", null));
        var categories = new LinkedHashMap<String, Long>();
        for (String name : List.of("교통", "숙박", "식비", "관광")) categories.put(name, 0L);
        lines.forEach(line -> categories.merge(line.category(), line.amount(), Long::sum));
        long total = lines.stream().mapToLong(Line::amount).sum();
        return new Detail(total, (total + travelers - 1) / travelers, budget, budget == null ? null : budget.subtract(BigDecimal.valueOf(total)),
                categories, List.copyOf(lines));
    }

    static List<Lodging> firstOfEachStay(List<Lodging> lodgings) {
        var first = new LinkedHashMap<LocalDate, Lodging>();
        lodgings.forEach(item -> first.putIfAbsent(item.checkIn(), item));
        return List.copyOf(first.values());
    }

    /** 1순위 숙소로 예산을 넘으면 저렴한 숙소를 앞으로 보낸다. 찜한 숙소도 후보에는 그대로 남는다. */
    static List<Lodging> cheapestFirst(List<Lodging> lodgings) {
        return lodgings.stream().sorted(Comparator.comparing(Lodging::checkIn).thenComparingLong(Lodging::totalPrice)).toList();
    }

    /** source는 TAGO(시간표 요금), TOUR_API(객실 요금), GOOD_PRICE(등록 메뉴 가격), AVERAGE(전국 평균), ESTIMATED(추정)다. */
    public record Line(String category, String title, LocalDate date, long amount, String source, Long attractionId) {}

    /** remaining이 음수면 예산을 넘은 금액이다. */
    public record Detail(long total, long perPerson, BigDecimal budget, BigDecimal remaining, Map<String, Long> categories, List<Line> lines) {
        long sum(String category) { return categories.getOrDefault(category, 0L); }
    }
}
