package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.global.geo.GeoDistance;
import com.ssafy.myrealssafy.transport.KtxTimetable;
import com.ssafy.myrealssafy.transport.TransportRecommender;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Objects;
import java.util.regex.Pattern;
import org.springframework.stereotype.Component;

/** 대중교통 여행에서 사용자가 열차를 고르지 않았을 때 KTX를 자동으로 고른다. 실패해도 일정은 만들어진다. */
@Component
public class PlannerTransport {
    private static final Pattern TRANSIT = Pattern.compile("대중교통|기차|열차|KTX|TRAIN|PUBLIC_TRANS|비행기|항공|FLIGHT", Pattern.CASE_INSENSITIVE);
    private static final double JEJU_LATITUDE = 33.7;
    private static final double NEARBY_METERS = 25_000;
    private final TransportRecommender recommender;

    PlannerTransport(TransportRecommender recommender) { this.recommender = recommender; }

    static boolean transit(String transportType) { return TRANSIT.matcher(Objects.toString(transportType, "")).find(); }

    Choice choose(long memberId, PlannerWeather.Point origin, List<PlannerWeather.Point> destinations, LocalDate date, LocalTime time,
                  List<String> themes, int travelers, BigDecimal budget, long minimumLocalCost) {
        return choose(memberId, origin, destinations, date, time, themes, travelers, budget, minimumLocalCost, false);
    }

    /** 왕복이면 돌아오는 요금도 같은 금액으로 보고 예산을 나눈다. */
    Choice choose(long memberId, PlannerWeather.Point origin, List<PlannerWeather.Point> destinations, LocalDate date, LocalTime time,
                  List<String> themes, int travelers, BigDecimal budget, long minimumLocalCost, boolean roundTrip) {
        if (origin == null) return none(Status.ORIGIN_REQUIRED, "출발지를 알려주시면 조건에 맞는 열차나 버스를 자동으로 추천해 드려요.");
        if (destinations.isEmpty()) return none(Status.NO_MATCH, "여행지 근처의 역을 찾지 못했어요.");
        double fromLatitude = origin.latitude().doubleValue(), fromLongitude = origin.longitude().doubleValue();
        if (GeoDistance.meters(fromLatitude, fromLongitude, destinations.get(0).latitude().doubleValue(),
                destinations.get(0).longitude().doubleValue()) < NEARBY_METERS) {
            return none(Status.NOT_NEEDED, "여행지가 가까워 열차나 시외버스가 필요하지 않아요.");
        }
        // 바다를 건너야 하면 항공편만 찾는다.
        boolean overSea = destinations.get(0).latitude().doubleValue() < JEJU_LATITUDE != fromLatitude < JEJU_LATITUDE;
        Long maxFare = null;
        if (budget != null) {
            // 현지에서 꼭 필요한 비용을 남기고 교통비가 예산의 절반(왕복은 70%)을 넘지 않게 한다.
            var room = budget.subtract(BigDecimal.valueOf(minimumLocalCost));
            // 항공편은 다른 방법이 없으므로 비중을 제한하지 않는다.
            if (!overSea) room = room.min(budget.multiply(new BigDecimal(roundTrip ? "0.7" : "0.5")));
            maxFare = room.divide(BigDecimal.valueOf((long) travelers * (roundTrip ? 2 : 1)), 0, RoundingMode.DOWN).longValue();
        }
        try {
            var time0 = time == null ? LocalTime.of(8, 0) : time;
            if (overSea) {
                return chooseFlight(memberId, origin, destinations.get(0), date, time0, themes, maxFare);
            }
            boolean overBudget = false, frugal = recommender.frugal(memberId, themes);
            for (var destination : destinations) {
                double toLatitude = destination.latitude().doubleValue(), toLongitude = destination.longitude().doubleValue();
                var pick = recommender.pickKtx(memberId, fromLatitude, fromLongitude, toLatitude, toLongitude, date, time0, themes, maxFare);
                if (pick.isEmpty()) {
                    overBudget |= maxFare != null && recommender.pickKtx(memberId, fromLatitude, fromLongitude, toLatitude, toLongitude,
                            date, time0, themes, null).isPresent();
                    continue;
                }
                // 절약 취향이면 같은 곳으로 가는 버스가 더 이득인지 비교한다. 1분을 50원으로 보고, 첫날을 날리지 않게 14시 전에 도착해야 한다.
                var bus = frugal ? recommender.pickBus(memberId, fromLatitude, fromLongitude, toLatitude, toLongitude, date, time0, themes, maxFare)
                        : java.util.Optional.<TransportRecommender.BusPick>empty();
                if (bus.isPresent() && bus.get().ride().arrivalAt().toLocalTime().isBefore(LocalTime.of(14, 0)) && bus.get().ride().adultFare() + 50L * bus.get().totalMinutes()
                        < pick.get().train().adultFare() + 50L * pick.get().totalMinutes()) {
                    return applied(bus.get(), "열차보다 1인 %,d원 저렴해서 ".formatted(pick.get().train().adultFare() - bus.get().ride().adultFare()));
                }
                return applied(pick.get(), "%s역 %s 출발 %s 열차를 자동으로 추천했어요. 좌석은 예매 전에 확인해 주세요.");
            }
            // 열차가 없거나 예산을 넘으면 고속버스와 시외버스를 찾는다.
            for (var destination : destinations) {
                var bus = recommender.pickBus(memberId, fromLatitude, fromLongitude, destination.latitude().doubleValue(),
                        destination.longitude().doubleValue(), date, time == null ? LocalTime.of(6, 0) : time, themes, maxFare);
                if (bus.isPresent()) return applied(bus.get(), overBudget ? "예산에 맞춰 KTX 대신 " : "");
            }
            // 버스도 없으면 ITX와 무궁화호를 찾는다. 첫날 관광할 수 있도록 일찍 출발해 오후 4시 전에 도착하는 편만 쓴다.
            for (var destination : destinations) {
                var early = time == null ? LocalTime.of(6, 0) : time;
                var pick = recommender.pickTrain(memberId, fromLatitude, fromLongitude, destination.latitude().doubleValue(),
                        destination.longitude().doubleValue(), date, early, themes, maxFare, false)
                        .filter(found -> found.train().arrivalAt().toLocalTime().isBefore(LocalTime.of(16, 0)));
                if (pick.isPresent()) return applied(pick.get(), (overBudget ? "예산에 맞춰 KTX 대신 " : "") + "%s역 %s 출발 %s 열차를 추천했어요. 좌석은 예매 전에 확인해 주세요.");
            }
            for (var destination : destinations) {
                var flight = recommender.pickFlight(memberId, fromLatitude, fromLongitude, destination.latitude().doubleValue(),
                        destination.longitude().doubleValue(), date, time0, themes, maxFare);
                if (flight.isPresent()) return applied(flight.get(), "%s %s 출발 %s 항공편을 추천했어요. 요금은 예매할 때 달라질 수 있어요.");
            }
            // 예산에 맞는 편이 없으면 교통비를 빼놓지 않고 가장 저렴한 편을 넣는다. 부족한 금액은 전체 예산에서 알려준다.
            if (maxFare != null) {
                var cheapest = cheapest(memberId, origin, destinations, date, time == null ? LocalTime.of(6, 0) : time);
                if (cheapest != null) return cheapest;
            }
            return none(Status.NO_MATCH, "출발일에 맞는 열차나 버스를 찾지 못했어요. 다른 교통편을 확인해 주세요.");
        } catch (ApiException ex) {
            return none(Status.UNAVAILABLE, "교통편 시간표를 조회하지 못해 일정만 만들었어요.");
        }
    }

    private Choice cheapest(long memberId, PlannerWeather.Point origin, List<PlannerWeather.Point> destinations, LocalDate date, LocalTime time) {
        var frugal = List.of("짠돌이");
        double fromLatitude = origin.latitude().doubleValue(), fromLongitude = origin.longitude().doubleValue();
        for (var destination : destinations) {
            double toLatitude = destination.latitude().doubleValue(), toLongitude = destination.longitude().doubleValue();
            var bus = recommender.pickBus(memberId, fromLatitude, fromLongitude, toLatitude, toLongitude, date, time, frugal, null);
            var train = recommender.pickTrain(memberId, fromLatitude, fromLongitude, toLatitude, toLongitude, date, time, frugal, null, false)
                    .filter(found -> found.train().arrivalAt().toLocalTime().isBefore(LocalTime.of(16, 0)));
            if (bus.isPresent() && (train.isEmpty() || bus.get().ride().adultFare() <= train.get().train().adultFare())) {
                return applied(bus.get(), "예산이 빠듯해 가장 저렴한 편으로 ");
            }
            if (train.isPresent()) return applied(train.get(), "예산이 빠듯해 가장 저렴한 편으로 %s역 %s 출발 %s 열차를 추천했어요. 좌석은 예매 전에 확인해 주세요.");
        }
        return null;
    }

    /** 항공료를 빼고 일정을 만들면 실제로 갈 수 없는 예산이 되므로, 예산을 넘더라도 저렴한 편을 넣는다. */
    private Choice chooseFlight(long memberId, PlannerWeather.Point origin, PlannerWeather.Point destination, LocalDate date, LocalTime time,
                                List<String> themes, Long maxFare) {
        double fromLatitude = origin.latitude().doubleValue(), fromLongitude = origin.longitude().doubleValue();
        double toLatitude = destination.latitude().doubleValue(), toLongitude = destination.longitude().doubleValue();
        var pick = recommender.pickFlight(memberId, fromLatitude, fromLongitude, toLatitude, toLongitude, date, time, themes, maxFare);
        if (pick.isPresent()) return applied(pick.get(), "%s %s 출발 %s 항공편을 추천했어요. 요금은 예매할 때 달라질 수 있어요.");
        // 절약 취향으로 찾으면 가장 저렴한 편에 가까운 요금을 알 수 있다.
        var cheapest = maxFare == null ? pick : recommender.pickFlight(memberId, fromLatitude, fromLongitude, toLatitude, toLongitude, date, time,
                List.of("짠돌이"), null);
        if (cheapest.isEmpty()) return none(Status.NO_MATCH, "출발일에 맞는 항공편을 찾지 못했어요. 항공료는 예산에 포함되지 않았어요.");
        return applied(cheapest.get(), "예산이 빠듯해 저렴한 편으로 %s %s 출발 %s 항공편을 추천했어요. 요금은 예매할 때 달라질 수 있어요.");
    }

    /** 돌아오는 항공편. time은 관광을 마치고 공항으로 떠날 수 있는 시각이다. */
    Choice returnFlight(long memberId, PlannerWeather.Point from, PlannerWeather.Point home, LocalDate date, LocalTime time, List<String> themes, Long maxFare) {
        try {
            return recommender.pickFlight(memberId, from.latitude().doubleValue(), from.longitude().doubleValue(), home.latitude().doubleValue(),
                    home.longitude().doubleValue(), date, time, themes, maxFare)
                    .map(found -> applied(found, "%s %s 출발 %s 항공편으로 돌아오도록 일정을 맞췄어요."))
                    .orElseGet(() -> none(Status.NO_MATCH, "시간과 예산에 맞는 돌아오는 항공편을 찾지 못해 가는 편과 같은 요금으로 계산했어요."));
        } catch (ApiException ex) {
            return none(Status.UNAVAILABLE, "돌아오는 항공편을 조회하지 못해 가는 편과 같은 요금으로 계산했어요.");
        }
    }

    private static Choice applied(TransportRecommender.FlightPick found, String message) {
        var flight = found.flight();
        return new Choice(null, null, flight, new Info(Status.APPLIED, message.formatted(flight.origin().label, flight.departureAt().toLocalTime(),
                flight.airline() + " " + flight.flightNumber()), found.leaveAt(), found.reachAt(), found.totalMinutes()));
    }

    /** 마지막 날 돌아가는 열차. time은 관광을 마치고 역으로 떠날 수 있는 시각이다. */
    Choice chooseReturn(long memberId, PlannerWeather.Point from, PlannerWeather.Point home, LocalDate date, LocalTime time,
                        List<String> themes, Long maxFare) {
        double fromLatitude = from.latitude().doubleValue(), fromLongitude = from.longitude().doubleValue();
        double toLatitude = home.latitude().doubleValue(), toLongitude = home.longitude().doubleValue();
        try {
            var pick = recommender.pickKtx(memberId, fromLatitude, fromLongitude, toLatitude, toLongitude, date, time, themes, maxFare);
            if (pick.isEmpty()) {
                pick = recommender.pickTrain(memberId, fromLatitude, fromLongitude, toLatitude, toLongitude, date, time, themes, maxFare, false);
            }
            if (pick.isEmpty()) return none(Status.NO_MATCH, "시간과 예산에 맞는 돌아오는 열차를 찾지 못해 가는 편과 같은 요금으로 계산했어요.");
            return applied(pick.get(), "%s역 %s 출발 %s 열차로 돌아오도록 일정을 맞췄어요.");
        } catch (ApiException ex) {
            return none(Status.UNAVAILABLE, "돌아오는 열차 시간표를 조회하지 못해 가는 편과 같은 요금으로 계산했어요.");
        }
    }

    private static Choice applied(TransportRecommender.KtxPick found, String message) {
        var train = found.train();
        return new Choice(train, null, null, new Info(Status.APPLIED, message.formatted(train.origin().label, train.departureAt().toLocalTime(), train.grade()),
                found.leaveAt(), found.reachAt(), found.totalMinutes()));
    }

    private static Choice applied(TransportRecommender.BusPick found, String prefix) {
        var ride = found.ride();
        String kind = ride.type() == com.ssafy.myrealssafy.transport.BusTimetable.Type.EXPRESS ? "고속버스" : "시외버스";
        return new Choice(null, ride, null, new Info(Status.APPLIED, "%s%s %s 출발 %s를 추천했어요. %s".formatted(prefix, ride.originName(),
                ride.departureAt().toLocalTime(), kind, Boolean.TRUE.equals(ride.reference())
                        ? "아직 배차가 나오지 않아 최근 시간표로 예상한 편이니 출발 전에 다시 확인해 주세요." : "좌석은 예매 전에 확인해 주세요."),
                found.leaveAt(), found.reachAt(), found.totalMinutes()));
    }

    /** 고른 편과 비교할 다른 교통편. 조회하지 못하면 비어 있다. */
    List<TransportRecommender.Alternative> alternatives(long memberId, PlannerWeather.Point origin, List<PlannerWeather.Point> destinations,
                                                        LocalDate date, LocalTime time, List<String> themes) {
        if (origin == null) return List.of();
        for (var destination : destinations.stream().limit(3).toList()) {
            try {
                var found = recommender.alternatives(memberId, origin.latitude().doubleValue(), origin.longitude().doubleValue(),
                        destination.latitude().doubleValue(), destination.longitude().doubleValue(), date, time == null ? LocalTime.of(8, 0) : time, themes);
                if (found != null && !found.isEmpty()) return found;
            } catch (ApiException ex) {
                return List.of();
            }
        }
        return List.of();
    }

    static Choice none(Status status, String message) { return new Choice(null, null, null, new Info(status, message, null, null, null)); }

    record Choice(KtxTimetable.Train train, com.ssafy.myrealssafy.transport.BusTimetable.Ride bus,
                  com.ssafy.myrealssafy.transport.FlightTimetable.Flight flight, Info info) {}

    public enum Status { APPLIED, ORIGIN_REQUIRED, NOT_NEEDED, NO_MATCH, OVER_BUDGET, UNAVAILABLE }

    public record Info(Status status, String message, LocalDateTime leaveAt, LocalDateTime reachAt, Integer totalMinutes) {}
}
