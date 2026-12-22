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
    private static final long RIDE_FARE = 1_600;
    private static final long SIMPLE_MEAL = 6_000;

    private PlannerBudget() {}

    /** 하루 두 끼(점심·저녁) 가운데 식당이 정해지지 않은 끼니 수. 일정이 없는 날과 일찍 끝나는 마지막 날의 저녁은 세지 않는다. */
    private static long simpleMeals(List<Day> days) {
        long count = 0;
        for (var day : days) {
            if (day.items().isEmpty()) continue;
            var ends = day.items().stream().map(AiPlanSuggestionService.Item::endTime).filter(java.util.Objects::nonNull).max(Comparator.naturalOrder());
            var starts = day.items().stream().map(AiPlanSuggestionService.Item::startTime).filter(java.util.Objects::nonNull).min(Comparator.naturalOrder());
            int expected = (starts.isEmpty() || starts.get().isBefore(java.time.LocalTime.of(14, 0)) ? 1 : 0)
                    + (day.returnTravel() == null || ends.isEmpty() || ends.get().isAfter(java.time.LocalTime.of(18, 0)) ? 1 : 0);
            count += Math.max(0, expected - day.items().stream().filter(item -> "MEAL".equals(item.kind())).count());
        }
        return count;
    }

    /**
     * 총액이 예산을 넘지 않을 때까지 저렴한 숙소, 저렴한 식당, 카페, 유료 관광지, 저녁 식당, 점심 식당 순으로 줄인다.
     * price는 바뀐 일정의 이동과 총액을 다시 계산한다. 끝까지 줄여도 넘으면 그때까지 줄인 일정을 그대로 돌려주고 shortage로 알린다.
     */
    static Plan fit(List<Day> days, List<Lodging> lodgings, BigDecimal budget, java.util.Set<Long> protectedIds, java.util.function.BiFunction<List<Day>, List<Lodging>, Plan> price) {
        var plan = price.apply(days, lodgings);
        if (budget == null || plan.fits()) return plan;
        plan = price.apply(plan.days(), cheapestFirst(plan.lodgings()));
        for (var step : List.<java.util.function.Function<Plan, List<Day>>>of(PlannerBudget::cheaperMeal, current -> withoutLast(current, "CAFE", protectedIds),
                current -> withoutPaidStop(current, protectedIds), current -> withoutMeal(current, protectedIds, true),
                current -> withoutMeal(current, protectedIds, false))) {
            while (!plan.fits()) {
                var reduced = step.apply(plan);
                if (reduced == null) break;
                plan = price.apply(reduced, plan.lodgings());
            }
        }
        return plan;
    }

    /** 가장 많이 아낄 수 있는 식사 하나를 같은 자리에서 추천한 더 저렴한 식당으로 바꾼다. */
    private static List<Day> cheaperMeal(Plan plan) {
        var used = new java.util.HashSet<Long>();
        plan.days().forEach(day -> day.items().forEach(item -> used.add(item.attractionId())));
        int bestDay = -1, bestSlot = -1;
        PlannerFood.Ranked best = null;
        long saving = 0;
        for (int index = 0; index < plan.days().size(); index++) {
            var day = plan.days().get(index);
            var slots = day.foodRecommendations() == null ? List.<PlannerPlaces.FoodSlot>of() : day.foodRecommendations();
            for (int slot = 0; slot < slots.size(); slot++) {
                long selected = slots.get(slot).selectedAttractionId() == null ? -1 : slots.get(slot).selectedAttractionId();
                var item = day.items().stream().filter(row -> row.attractionId() == selected && row.price() != null).findFirst();
                if (item.isEmpty()) continue;
                for (var place : slots.get(slot).places()) {
                    if (place.attractionId() == null || used.contains(place.attractionId())) continue;
                    long difference = item.get().price().perPerson() - place.price().perPerson();
                    if (difference > saving) {
                        saving = difference;
                        best = place;
                        bestDay = index;
                        bestSlot = slot;
                    }
                }
            }
        }
        if (best == null) return null;
        var result = new ArrayList<>(plan.days());
        result.set(bestDay, PlannerPlaces.replaceMeal(result.get(bestDay), bestSlot, best, plan.travelers()));
        return result;
    }

    private static List<Day> withoutLast(Plan plan, String kind, java.util.Set<Long> protectedIds) {
        for (int index = plan.days().size() - 1; index >= 0; index--) {
            var target = plan.days().get(index).items().stream().filter(item -> kind.equals(item.kind()) && !protectedIds.contains(item.attractionId())).findFirst();
            if (target.isPresent()) return remove(plan.days(), index, target.get());
        }
        return null;
    }

    /** 하루에 관광지가 하나는 남도록 비싼 곳부터 뺀다. 찜하거나 직접 요청한 곳은 유지한다. */
    private static List<Day> withoutPaidStop(Plan plan, java.util.Set<Long> protectedIds) {
        AiPlanSuggestionService.Item target = null;
        int day = -1;
        for (int index = 0; index < plan.days().size(); index++) {
            var stops = plan.days().get(index).items().stream().filter(item -> "ATTRACTION".equals(item.kind()) || "EVENT".equals(item.kind())).toList();
            if (stops.size() < 2) continue;
            for (var stop : stops) {
                if (protectedIds.contains(stop.attractionId()) || stop.estimatedCost() == null || stop.estimatedCost() <= 0) continue;
                if (target == null || stop.estimatedCost() > target.estimatedCost()) {
                    target = stop;
                    day = index;
                }
            }
        }
        return target == null ? null : remove(plan.days(), day, target);
    }

    /** 간편식보다 비싼 식당을 비싼 곳부터 뺀다. 찜하거나 직접 요청한 곳은 유지한다. */
    private static List<Day> withoutMeal(Plan plan, java.util.Set<Long> protectedIds, boolean dinner) {
        AiPlanSuggestionService.Item target = null;
        int day = -1;
        for (int index = 0; index < plan.days().size(); index++) {
            for (var item : plan.days().get(index).items()) {
                if (!"MEAL".equals(item.kind()) || protectedIds.contains(item.attractionId()) || item.price() == null
                        || item.price().perPerson() <= SIMPLE_MEAL || item.startTime() == null
                        || item.startTime().isBefore(java.time.LocalTime.of(17, 0)) == dinner) continue;
                if (target == null || item.price().perPerson() > target.price().perPerson()) {
                    target = item;
                    day = index;
                }
            }
        }
        return target == null ? null : remove(plan.days(), day, target);
    }

    private static List<Day> remove(List<Day> days, int index, AiPlanSuggestionService.Item target) {
        var result = new ArrayList<>(days);
        var day = days.get(index);
        var items = PlannerPlaces.numbered(day.items().stream().filter(item -> item != target).toList());
        // 식당 순위는 직접 고를 수 있도록 남기고, 일정에 들어갔다는 표시만 지운다.
        var slots = day.foodRecommendations() == null ? null : day.foodRecommendations().stream()
                .map(slot -> java.util.Objects.equals(slot.selectedAttractionId(), target.attractionId()) ? slot.unselected() : slot).toList();
        result.set(index, new Day(day.travelDate(), items, day.weather(), slots));
        return result;
    }

    record Plan(List<Day> days, List<Lodging> lodgings, Detail detail, int travelers) {
        /** 최대한 줄여도 예산을 넘었을 때의 안내. 예산 안이면 null이다. */
        String shortage() {
            if (fits()) return null;
            long needed = (detail.total() + 9_999) / 10_000 * 10_000;
            return "예산 %,d원에 최대한 맞췄지만 %,d원이 부족해요. 이 일정에는 약 %,d원이 필요해요.".formatted(
                    detail.budget().longValue(), detail.remaining().negate().longValue(), needed);
        }

        boolean fits() { return detail.remaining() == null || detail.remaining().signum() >= 0; }
    }

    static Detail build(List<Day> days, List<Lodging> lodgings, List<Line> fares, PlannerCost.Limit limit, int travelers, BigDecimal budget,
                        PlannerRoute.Mode mode) {
        var lines = new ArrayList<>(fares);
        if (mode == PlannerRoute.Mode.TRANSIT) {
            // 걸어가는 구간은 빼고, 실제로 타는 횟수만큼 요금을 계산한다.
            for (var day : days) {
                long rides = java.util.stream.Stream.concat(day.items().stream().map(AiPlanSuggestionService.Item::travel), java.util.stream.Stream.of(
                        java.util.Optional.ofNullable(day.returnTravel())).flatMap(java.util.Optional::stream))
                        .filter(travel -> travel != null && travel.method() == PlannerRoute.Mode.TRANSIT).count();
                if (rides > 0) lines.add(new Line("교통", "시내버스·지하철 %d회 (1인 1회 %,d원)".formatted(rides, RIDE_FARE), day.travelDate(),
                        rides * RIDE_FARE * travelers, "ESTIMATED", null));
            }
        } else if (limit.transport() > 0) {
            lines.add(new Line("교통", "차량 이동비 (주유·주차·렌트)", null, limit.transport(), "ESTIMATED", null));
        }
        var stays = firstOfEachStay(lodgings);
        stays.forEach(item -> lines.add(new Line("숙박", "%s (%d박)".formatted(item.name(), item.nights()), item.checkIn(), item.totalPrice(),
                item.priceSource(), item.attractionId())));
        if (stays.isEmpty() && limit.lodging() > 0) lines.add(new Line("숙박", "숙박비", null, limit.lodging(), "ESTIMATED", null));
        for (var day : days) {
            for (var item : day.items()) {
                long cost = item.estimatedCost() == null ? 0 : item.estimatedCost();
                boolean meal = "MEAL".equals(item.kind()) || "CAFE".equals(item.kind());
                if (cost > 0) lines.add(new Line(meal ? "식비" : "관광", item.name(), day.travelDate(), cost,
                        item.price() == null ? "ESTIMATED" : item.price().source(), item.attractionId()));
            }
        }
        long simple = simpleMeals(days) * SIMPLE_MEAL * travelers;
        // 일정에 식당이 없는 끼니는 간편식으로 계산한다.
        if (simple > 0) lines.add(new Line("식비", "식당을 정하지 않은 식사 (간편식 1인 %,d원)".formatted(SIMPLE_MEAL), null, simple, "ESTIMATED", null));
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
