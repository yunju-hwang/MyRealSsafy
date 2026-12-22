package com.ssafy.myrealssafy.transport;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.global.geo.GeoDistance;
import com.ssafy.myrealssafy.member.service.MemberPreferenceService;
import com.ssafy.myrealssafy.transport.KtxTimetable.TimeMode;
import jakarta.validation.Valid;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

/** 출발지와 여행지 좌표로 열차·고속버스·시외버스·시내버스를 비교해 취향에 맞는 순서로 추천한다. */
@Service
public class TransportRecommender {
    private static final ZoneId KOREA = ZoneId.of("Asia/Seoul");
    private static final int WALK_LIMIT = 1_500;
    private static final int CITY_BUS_LIMIT = 40_000;
    private static final int INTERCITY_MINIMUM = 25_000;
    private static final int HUB_LIMIT = 45_000;
    private static final int BOARDING_MINUTES = 10;
    private static final int AIRPORT_LIMIT = 90_000;
    private static final int FLIGHT_MINIMUM = 200_000;
    private static final int TRANSIT_FARE = 1_600;
    private static final int PAIRS_WITH_SERVICE = 2;
    private static final int MAX_OPTIONS = 8;
    private static final int MAX_PER_MODE = 3;
    private final KtxTimetable trains;
    private final BusTimetable buses;
    private final CityBusRoutes cityBuses;
    private final FlightTimetable flights;
    private final MemberPreferenceService preferences;

    TransportRecommender(KtxTimetable trains, BusTimetable buses, CityBusRoutes cityBuses, FlightTimetable flights,
                         MemberPreferenceService preferences) {
        this.trains = trains;
        this.buses = buses;
        this.cityBuses = cityBuses;
        this.flights = flights;
        this.preferences = preferences;
    }

    Result recommend(long memberId, Request request) {
        var now = LocalDateTime.now(KOREA);
        var target = request.date().atTime(request.time());
        if (target.isBefore(now.minusMinutes(5)) || request.date().isAfter(now.toLocalDate().plusYears(1))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_TRANSPORT_QUERY", "현재 이후의 이동 날짜와 시각을 선택해 주세요.");
        }
        var style = resolveStyle(memberId, request);
        double distance = meters(request.origin(), request.destination());
        var candidates = new ArrayList<Option>();
        var sources = new ArrayList<Source>();
        if (distance <= WALK_LIMIT) candidates.add(local(Mode.WALK, request, "도보", walkMinutes(distance * 1.3), 0, null));
        if (distance <= CITY_BUS_LIMIT) sources.add(addCityBus(request, candidates));
        if (distance >= INTERCITY_MINIMUM) {
            for (Mode mode : List.of(Mode.TRAIN, Mode.EXPRESS_BUS, Mode.INTERCITY_BUS, Mode.FLIGHT)) {
                sources.add(addTimetable(mode, request, now, candidates));
            }
        }
        var options = withCityBusTransfers(rank(candidates, style.style(), request), request, sources);
        return new Result(style.style(), style.style().label, style.source(), Math.round(distance), travelers(request),
                summary(options, style.style(), sources), options, List.copyOf(sources), NOTICES);
    }

    /** 출발지에서 여행지까지 취향과 요금 상한에 맞는 KTX 한 편을 고른다. 여행 시작일에 도착하는 편만 사용한다. */
    public java.util.Optional<KtxPick> pickKtx(long memberId, double fromLatitude, double fromLongitude, double toLatitude,
            double toLongitude, LocalDate date, LocalTime time, List<String> themes, Long maxFare) {
        return pickTrain(memberId, fromLatitude, fromLongitude, toLatitude, toLongitude, date, time, themes, maxFare, true);
    }

    /** ktxOnly가 false면 예산이 부족할 때 고를 수 있는 ITX와 무궁화호까지 비교한다. */
    public java.util.Optional<KtxPick> pickTrain(long memberId, double fromLatitude, double fromLongitude, double toLatitude,
            double toLongitude, LocalDate date, LocalTime time, List<String> themes, Long maxFare, boolean ktxOnly) {
        var now = LocalDateTime.now(KOREA);
        // 당일 여행이면 지금부터 준비할 시간을 남긴다.
        var earliest = now.plusMinutes(30).truncatedTo(ChronoUnit.MINUTES);
        var start = date.atTime(time).isBefore(earliest) ? earliest : date.atTime(time);
        if (!start.toLocalDate().equals(date)) return java.util.Optional.empty();
        var request = new Request(new Place(fromLatitude, fromLongitude), new Place(toLatitude, toLongitude), date,
                start.toLocalTime(), TimeMode.DEPART_AFTER, 1, null, themes);
        if (meters(request.origin(), request.destination()) < INTERCITY_MINIMUM) return java.util.Optional.empty();
        var found = new ArrayList<Departure>();
        int served = 0;
        for (var pair : pairs(hubs(Mode.TRAIN), request.origin(), request.destination())) {
            var rows = departures(Mode.TRAIN, pair, date).stream()
                    .filter(row -> !ktxOnly || row.grade().toUpperCase(java.util.Locale.ROOT).startsWith("KTX")).toList();
            found.addAll(rows);
            if (!rows.isEmpty() && ++served == PAIRS_WITH_SERVICE) break;
        }
        var options = found.stream().filter(row -> row.arrivalAt().toLocalDate().equals(date))
                .filter(row -> row.fare() != null && (maxFare == null || row.fare() <= maxFare))
                .map(row -> option(row, request, now)).filter(Objects::nonNull).toList();
        var ranked = rank(options, resolveStyle(memberId, request).style(), request);
        if (ranked.isEmpty()) return java.util.Optional.empty();
        var best = ranked.get(0);
        var selection = best.planSelection().ktx();
        return trains.trains(KtxTimetable.Station.valueOf((String) selection.get("origin")),
                        KtxTimetable.Station.valueOf((String) selection.get("destination")), date).stream()
                .filter(train -> train.trainNumber().equals(best.number()) && train.departureAt().equals(best.departureAt())).findFirst()
                .map(train -> new KtxPick(train, best.leaveAt(), best.reachAt(), best.totalMinutes()));
    }

    /** 취향과 요금 상한에 맞는 고속·시외버스 한 편을 고른다. 첫날 관광할 수 있도록 오후 4시 전에 도착하는 편만 쓴다. */
    public java.util.Optional<BusPick> pickBus(long memberId, double fromLatitude, double fromLongitude, double toLatitude, double toLongitude,
                                               LocalDate date, LocalTime time, List<String> themes, Long maxFare) {
        var request = oneWay(fromLatitude, fromLongitude, toLatitude, toLongitude, date, time, themes);
        if (request == null) return java.util.Optional.empty();
        var options = timetable(request, List.of(Mode.EXPRESS_BUS, Mode.INTERCITY_BUS)).stream()
                .filter(item -> item.ticketFare() != null && (maxFare == null || item.ticketFare() <= maxFare))
                .filter(item -> item.arrivalAt().isBefore(date.atTime(16, 0))).toList();
        var ranked = rank(options, resolveStyle(memberId, request).style(), request);
        if (ranked.isEmpty()) return java.util.Optional.empty();
        var best = ranked.get(0);
        var type = best.mode() == Mode.EXPRESS_BUS ? BusTimetable.Type.EXPRESS : BusTimetable.Type.INTERCITY;
        var hubs = hubs(best.mode());
        String origin = hubs.stream().filter(hub -> hub.name().equals(best.originName())).findFirst().orElseThrow().code();
        String destination = hubs.stream().filter(hub -> hub.name().equals(best.destinationName())).findFirst().orElseThrow().code();
        return java.util.Optional.of(new BusPick(BusTimetable.expected(type, origin, destination, best.grade(), best.departureAt(), best.arrivalAt(),
                best.ticketFare(), best.reference()), best.leaveAt(), best.reachAt(), best.totalMinutes()));
    }

    /** 화면에서 비교할 수 있도록 열차와 버스를 취향 순으로 최대 6편 돌려준다. */
    public List<Alternative> alternatives(long memberId, double fromLatitude, double fromLongitude, double toLatitude, double toLongitude,
                                          LocalDate date, LocalTime time, List<String> themes) {
        var request = oneWay(fromLatitude, fromLongitude, toLatitude, toLongitude, date, time, themes);
        if (request == null) return List.of();
        return rank(timetable(request, List.of(Mode.TRAIN, Mode.EXPRESS_BUS, Mode.INTERCITY_BUS, Mode.FLIGHT)), resolveStyle(memberId, request).style(), request).stream()
                .limit(6).map(item -> new Alternative(item.mode().name(), item.title(), item.originName(), item.destinationName(), item.departureAt(),
                        item.arrivalAt(), item.leaveAt(), item.reachAt(), item.totalMinutes(), item.ticketFare(), item.reference(),
                        item.tags().stream().map(Enum::name).toList(), item.planSelection() == null ? null : item.planSelection().ktx(),
                        item.planSelection() == null ? null : item.planSelection().bus(),
                        item.planSelection() == null ? null : item.planSelection().flight())).toList();
    }

    /** 절약 취향이면 요금이 싼 버스가 열차보다 앞설 수 있다. */
    public boolean frugal(long memberId, List<String> themes) {
        var style = TransportStyle.fromThemes(themes);
        return (style != null ? style : TransportStyle.fromSaved(preferences.get(memberId))) == TransportStyle.CHEAPEST;
    }

    private Request oneWay(double fromLatitude, double fromLongitude, double toLatitude, double toLongitude, LocalDate date, LocalTime time,
                           List<String> themes) {
        var earliest = LocalDateTime.now(KOREA).plusMinutes(30).truncatedTo(ChronoUnit.MINUTES);
        var start = date.atTime(time).isBefore(earliest) ? earliest : date.atTime(time);
        if (!start.toLocalDate().equals(date)) return null;
        var request = new Request(new Place(fromLatitude, fromLongitude), new Place(toLatitude, toLongitude), date, start.toLocalTime(),
                TimeMode.DEPART_AFTER, 1, null, themes);
        return meters(request.origin(), request.destination()) < INTERCITY_MINIMUM ? null : request;
    }

    /** 한 교통수단의 조회가 실패해도 나머지 결과를 돌려준다. */
    private List<Option> timetable(Request request, List<Mode> modes) {
        var options = new ArrayList<Option>();
        modes.forEach(mode -> addTimetable(mode, request, LocalDateTime.now(KOREA), options));
        return options.stream().filter(item -> item.arrivalAt().toLocalDate().equals(request.date())).toList();
    }

    public record BusPick(BusTimetable.Ride ride, LocalDateTime leaveAt, LocalDateTime reachAt, int totalMinutes) {}

    /** ktx, bus, flight는 이 편으로 일정을 다시 만들 때 요청에 넣는 값이다. reference가 true면 예상 배차라 모두 null이다. */
    public record Alternative(String mode, String title, String originName, String destinationName, LocalDateTime departureAt, LocalDateTime arrivalAt,
                              LocalDateTime leaveAt, LocalDateTime reachAt, int totalMinutes, Long adultFare, boolean reference, List<String> tags,
                              Map<String, Object> ktx, Map<String, Object> bus, Map<String, Object> flight) {}

    /** 취향과 요금 상한에 맞는 항공편 한 편을 고른다. 공항에는 출발 1시간 30분 전에 도착하는 것으로 계산한다. */
    public java.util.Optional<FlightPick> pickFlight(long memberId, double fromLatitude, double fromLongitude, double toLatitude, double toLongitude,
                                                     LocalDate date, LocalTime time, List<String> themes, Long maxFare) {
        var request = oneWay(fromLatitude, fromLongitude, toLatitude, toLongitude, date, time, themes);
        if (request == null) return java.util.Optional.empty();
        var found = new ArrayList<Departure>();
        // 여러 공항 조합을 비교하되 호출 수를 줄이려고 운항하는 조합 두 개까지만 조회한다.
        found.addAll(load(Mode.FLIGHT, pairs(Mode.FLIGHT, request), date));
        var options = found.stream().filter(row -> row.fare() != null && (maxFare == null || row.fare() <= maxFare))
                .map(row -> option(row, request, LocalDateTime.now(KOREA))).filter(Objects::nonNull).toList();
        var ranked = rank(options, resolveStyle(memberId, request).style(), request);
        if (ranked.isEmpty()) return java.util.Optional.empty();
        var best = ranked.get(0);
        var selection = best.planSelection().flight();
        return flights.flights(FlightTimetable.Airport.valueOf((String) selection.get("origin")),
                        FlightTimetable.Airport.valueOf((String) selection.get("destination")), date).stream()
                .filter(row -> row.flightNumber().equals(best.number()) && row.departureAt().equals(best.departureAt())).findFirst()
                .map(row -> new FlightPick(row, best.leaveAt(), best.reachAt(), best.totalMinutes()));
    }

    public record FlightPick(FlightTimetable.Flight flight, LocalDateTime leaveAt, LocalDateTime reachAt, int totalMinutes) {}

    /** leaveAt과 reachAt은 역까지의 추정 이동 시간을 포함한다. */
    public record KtxPick(KtxTimetable.Train train, LocalDateTime leaveAt, LocalDateTime reachAt, int totalMinutes) {}

    private StyleChoice resolveStyle(long memberId, Request request) {
        if (request.style() != null) return new StyleChoice(request.style(), "REQUEST");
        var fromThemes = TransportStyle.fromThemes(request.preferences());
        if (fromThemes != null) return new StyleChoice(fromThemes, "REQUEST_PREFERENCES");
        var fromSaved = TransportStyle.fromSaved(preferences.get(memberId));
        return fromSaved != null ? new StyleChoice(fromSaved, "SAVED_PREFERENCES") : new StyleChoice(TransportStyle.BALANCED, "DEFAULT");
    }

    private Source addCityBus(Request request, List<Option> candidates) {
        var from = request.origin();
        var to = request.destination();
        try {
            var direct = cityBuses.findDirect(from.latitude(), from.longitude(), to.latitude(), to.longitude());
            if (direct.isEmpty()) return new Source(Mode.CITY_BUS, Status.NO_SERVICE, "가까운 정류소를 잇는 직통 시내버스가 없거나 TAGO 미제공 지역입니다.");
            var bus = direct.get();
            candidates.add(local(Mode.CITY_BUS, request, bus.routeNumber() + "번 시내버스", bus.totalMinutes(), TRANSIT_FARE, bus));
            return new Source(Mode.CITY_BUS, Status.AVAILABLE, null);
        } catch (ApiException ex) {
            return failed(Mode.CITY_BUS, ex);
        }
    }

    private Source addTimetable(Mode mode, Request request, LocalDateTime now, List<Option> candidates) {
        var pairs = pairs(mode, request);
        if (pairs.isEmpty()) return new Source(mode, Status.OUT_OF_RANGE, "출발지나 여행지 근처에 지원하는 역·터미널이 없습니다.");
        var departures = new ArrayList<Departure>();
        ApiException failure = null;
        boolean reference = false;
        try {
            departures.addAll(load(mode, pairs, request.date()));
            var published = now.toLocalDate().plusDays(1);
            if (departures.isEmpty() && (mode == Mode.EXPRESS_BUS || mode == Mode.INTERCITY_BUS) && request.date().isAfter(published)) {
                // 버스는 며칠 뒤 배차까지만 공개되므로 먼 날짜는 내일 배차를 참고용으로 보여준다.
                long shift = ChronoUnit.DAYS.between(published, request.date());
                load(mode, pairs, published).forEach(row -> departures.add(row.asReference(shift)));
                reference = !departures.isEmpty();
            }
        } catch (ApiException ex) {
            failure = ex;
        }
        if (departures.isEmpty()) {
            return failure != null ? failed(mode, failure) : new Source(mode, Status.NO_SERVICE, "조회한 날짜에 운행 정보가 없습니다.");
        }
        var matched = departures.stream().map(row -> option(row, request, now)).filter(Objects::nonNull).toList();
        candidates.addAll(matched);
        if (matched.isEmpty()) return new Source(mode, Status.NO_SERVICE, "요청한 시각에 맞는 운행편이 없습니다.");
        return reference ? new Source(mode, Status.REFERENCE, "아직 공개되지 않은 날짜라 내일 배차를 참고용으로 보여줍니다.")
                : new Source(mode, Status.AVAILABLE, null);
    }

    private List<Departure> load(Mode mode, List<Pair> pairs, LocalDate date) {
        var found = new ArrayList<Departure>();
        int served = 0;
        for (var pair : pairs) {
            List<Departure> rows;
            try {
                rows = departures(mode, pair, date);
            } catch (ApiException ex) {
                if (found.isEmpty()) throw ex;
                break;
            }
            found.addAll(rows);
            if (!rows.isEmpty() && ++served == PAIRS_WITH_SERVICE) break;
        }
        return found;
    }

    private List<Departure> departures(Mode mode, Pair pair, LocalDate date) {
        if (mode == Mode.TRAIN) {
            var origin = KtxTimetable.Station.valueOf(pair.from().code());
            var destination = KtxTimetable.Station.valueOf(pair.to().code());
            return trains.trains(origin, destination, date).stream().map(train -> new Departure(mode, pair, train.grade(),
                    train.trainNumber(), train.departureAt(), train.arrivalAt(), train.adultFare(), false)).toList();
        }
        if (mode == Mode.FLIGHT) {
            return flights.flights(FlightTimetable.Airport.valueOf(pair.from().code()), FlightTimetable.Airport.valueOf(pair.to().code()), date).stream()
                    .map(row -> new Departure(mode, pair, row.airline(), row.flightNumber(), row.departureAt(), row.arrivalAt(), row.adultFare(), false)).toList();
        }
        var type = mode == Mode.EXPRESS_BUS ? BusTimetable.Type.EXPRESS : BusTimetable.Type.INTERCITY;
        return buses.schedule(type, pair.from().code(), pair.to().code(), date).stream().filter(trip -> trip.arrivalAt() != null)
                .map(trip -> new Departure(mode, pair, trip.grade(), null, trip.departureAt(), trip.arrivalAt(), trip.adultFare(), false))
                .toList();
    }

    private static List<Hub> hubs(Mode mode) {
        if (mode == Mode.TRAIN) {
            return Arrays.stream(KtxTimetable.Station.values()).map(station -> new Hub(station.name(), station.label + "역",
                    station.regionCode, station.latitude, station.longitude)).toList();
        }
        if (mode == Mode.FLIGHT) {
            return Arrays.stream(FlightTimetable.Airport.values()).map(airport -> new Hub(airport.name(), airport.label, airport.regionCode,
                    airport.latitude, airport.longitude)).toList();
        }
        var type = mode == Mode.EXPRESS_BUS ? BusTimetable.Type.EXPRESS : BusTimetable.Type.INTERCITY;
        return Arrays.stream(BusTerminal.values()).filter(terminal -> terminal.type == type).map(terminal ->
                new Hub(terminal.id, terminal.label + " 터미널", terminal.regionCode, terminal.latitude, terminal.longitude)).toList();
    }

    /** 접근 거리가 짧은 조합부터 조회한다. 본 이동보다 접근 거리가 긴 조합은 제외한다. */
    static List<Pair> pairs(List<Hub> hubs, Place origin, Place destination) { return pairs(hubs, origin, destination, HUB_LIMIT); }

    /** 공항은 역이나 터미널보다 드물어 더 멀리서도 이용하고, 가까운 거리에는 항공편을 권하지 않는다. */
    private static List<Pair> pairs(Mode mode, Request request) {
        if (mode != Mode.FLIGHT) return pairs(hubs(mode), request.origin(), request.destination());
        return meters(request.origin(), request.destination()) < FLIGHT_MINIMUM ? List.of()
                : pairs(hubs(mode), request.origin(), request.destination(), AIRPORT_LIMIT);
    }

    private static List<Pair> pairs(List<Hub> hubs, Place origin, Place destination, double limit) {
        var starts = nearest(hubs, origin, 3, limit);
        var ends = nearest(hubs, destination, 2, limit);
        return starts.stream().flatMap(from -> ends.stream().map(to -> new Pair(from, to, distance(origin, from), distance(destination, to))))
                .filter(pair -> pair.accessMeters() + pair.egressMeters() < GeoDistance.meters(pair.from().latitude(),
                        pair.from().longitude(), pair.to().latitude(), pair.to().longitude()))
                .sorted(Comparator.comparingDouble(pair -> pair.accessMeters() + pair.egressMeters())).toList();
    }

    private static List<Hub> nearest(List<Hub> hubs, Place place, int limit, double maxDistance) {
        return hubs.stream().filter(hub -> distance(place, hub) <= maxDistance)
                .sorted(Comparator.comparingDouble(hub -> distance(place, hub))).limit(limit).toList();
    }

    static Option option(Departure row, Request request, LocalDateTime now) {
        var access = transfer(row.pair().accessMeters());
        var egress = transfer(row.pair().egressMeters());
        var leaveAt = row.departureAt().minusMinutes(access.minutes() + (row.mode() == Mode.FLIGHT ? 90 : BOARDING_MINUTES));
        // 비행기는 내려서 짐을 찾는 시간을 더한다.
        var reachAt = row.arrivalAt().plusMinutes(egress.minutes() + (row.mode() == Mode.FLIGHT ? 20 : 0));
        var target = request.date().atTime(request.time());
        if (leaveAt.isBefore(now.truncatedTo(ChronoUnit.MINUTES))) return null;
        if (request.mode() == TimeMode.ARRIVE_BY ? reachAt.isAfter(target) : leaveAt.isBefore(target)) return null;
        var from = row.pair().from();
        var to = row.pair().to();
        Long total = row.fare() == null ? null : row.fare() + access.fare() + egress.fare();
        String title = (row.mode() == Mode.TRAIN || row.mode() == Mode.FLIGHT ? row.grade() + " " + row.number() : row.mode().label + " " + row.grade()).strip();
        return new Option(row.mode(), title, row.grade(), row.number(), from.name(), to.name(), row.departureAt(), row.arrivalAt(),
                leaveAt, reachAt, minutes(leaveAt, reachAt), row.fare(), access.fare() + egress.fare(), total,
                total == null ? null : total * travelers(request), row.reference(), List.of(), access, egress, null,
                row.reference() ? null : selection(row));
    }

    private static Selection selection(Departure row) {
        var from = row.pair().from();
        var to = row.pair().to();
        if (row.mode() == Mode.TRAIN) {
            return new Selection(to.regionCode(), row.arrivalAt().toLocalDate(), Map.of("origin", from.code(), "destination", to.code(),
                    "date", row.departureAt().toLocalDate(), "time", row.departureAt().toLocalTime(), "mode", TimeMode.DEPART_AFTER,
                    "trainNumber", row.number(), "departureAt", row.departureAt()), null, null);
        }
        if (row.mode() == Mode.FLIGHT) {
            return new Selection(to.regionCode(), row.arrivalAt().toLocalDate(), null, null, Map.of("origin", from.code(), "destination", to.code(),
                    "flightNumber", row.number(), "departureAt", row.departureAt()));
        }
        var type = row.mode() == Mode.EXPRESS_BUS ? BusTimetable.Type.EXPRESS : BusTimetable.Type.INTERCITY;
        return new Selection(to.regionCode(), row.arrivalAt().toLocalDate(), null,
                Map.of("type", type, "originId", from.code(), "destinationId", to.code(), "departureAt", row.departureAt()), null);
    }

    private static Option local(Mode mode, Request request, String title, int minutes, long fare, CityBusRoutes.Direct bus) {
        var target = request.date().atTime(request.time());
        var leaveAt = request.mode() == TimeMode.ARRIVE_BY ? target.minusMinutes(minutes) : target;
        return new Option(mode, title, null, bus == null ? null : bus.routeNumber(), bus == null ? null : bus.boardingStop(),
                bus == null ? null : bus.alightingStop(), null, null, leaveAt, leaveAt.plusMinutes(minutes), minutes, fare, 0,
                fare, fare * travelers(request), false, List.of(), null, null, bus, null);
    }

    /** 요금 + 이동 시간의 비용이 낮은 순서로 고르되, 최저가와 최단 시간 편은 항상 비교할 수 있게 남긴다. */
    static List<Option> rank(List<Option> candidates, TransportStyle style, Request request) {
        if (candidates.isEmpty()) return List.of();
        // 요금을 모르는 편이 저렴한 편으로 오인되지 않게 가장 비싼 요금으로 계산한다.
        long unknownFare = candidates.stream().map(Option::farePerPerson).filter(Objects::nonNull).mapToLong(Long::longValue).max().orElse(0);
        var target = request.date().atTime(request.time());
        Comparator<Option> order = Comparator.<Option>comparingDouble(option -> {
            long idle = request.mode() == TimeMode.ARRIVE_BY ? minutes(option.reachAt(), target) : minutes(target, option.leaveAt());
            long fare = option.farePerPerson() == null ? unknownFare : option.farePerPerson();
            return fare + style.wonPerMinute * (option.totalMinutes() + 0.3 * Math.max(0, idle));
        }).thenComparing(Option::leaveAt);
        var sorted = candidates.stream().sorted(order).toList();
        var cheapest = sorted.stream().filter(option -> option.farePerPerson() != null)
                .min(Comparator.comparingLong(Option::farePerPerson)).orElse(null);
        var fastest = sorted.stream().min(Comparator.comparingInt(Option::totalMinutes)).orElseThrow();
        Set<Option> chosen = new LinkedHashSet<>();
        chosen.add(sorted.get(0));
        if (cheapest != null) chosen.add(cheapest);
        chosen.add(fastest);
        var perMode = new EnumMap<Mode, Integer>(Mode.class);
        chosen.forEach(option -> perMode.merge(option.mode(), 1, Integer::sum));
        for (var option : sorted) {
            if (chosen.size() >= MAX_OPTIONS) break;
            if (!chosen.contains(option) && perMode.getOrDefault(option.mode(), 0) < MAX_PER_MODE) {
                chosen.add(option);
                perMode.merge(option.mode(), 1, Integer::sum);
            }
        }
        return chosen.stream().sorted(order).map(option -> {
            var tags = new ArrayList<Tag>();
            if (option == sorted.get(0)) tags.add(Tag.RECOMMENDED);
            if (option == cheapest) tags.add(Tag.CHEAPEST);
            if (option == fastest) tags.add(Tag.FASTEST);
            return option.withTags(tags);
        }).toList();
    }

    /** 호출 한도를 아끼기 위해 1순위 추천편의 역·터미널 구간에만 실제 시내버스 노선을 붙인다. */
    private List<Option> withCityBusTransfers(List<Option> options, Request request, List<Source> sources) {
        if (options.isEmpty() || options.get(0).access() == null) return options;
        var best = options.get(0);
        var hubs = hubs(best.mode());
        var from = hubs.stream().filter(hub -> hub.name().equals(best.originName())).findFirst().orElseThrow();
        var to = hubs.stream().filter(hub -> hub.name().equals(best.destinationName())).findFirst().orElseThrow();
        var access = best.access();
        var egress = best.egress();
        try {
            access = cityBus(access, request.origin().latitude(), request.origin().longitude(), from.latitude(), from.longitude());
            egress = cityBus(egress, to.latitude(), to.longitude(), request.destination().latitude(), request.destination().longitude());
        } catch (ApiException ex) {
            if (sources.stream().noneMatch(source -> source.mode() == Mode.CITY_BUS)) sources.add(failed(Mode.CITY_BUS, ex));
        }
        var updated = new ArrayList<>(options);
        updated.set(0, best.withTransfers(access, egress));
        return List.copyOf(updated);
    }

    private Transfer cityBus(Transfer transfer, double fromLatitude, double fromLongitude, double toLatitude, double toLongitude) {
        if ("WALK".equals(transfer.method()) || transfer.distanceMeters() > 20_000) return transfer;
        return cityBuses.findDirect(fromLatitude, fromLongitude, toLatitude, toLongitude).map(transfer::withCityBus).orElse(transfer);
    }

    static Transfer transfer(double meters) {
        if (meters <= 1_000) return new Transfer("WALK", Math.round(meters), walkMinutes(meters * 1.3), 0, null);
        // 대기·환승 10분과 시내 대중교통 시속 약 20km를 가정한다.
        int minutes = 10 + (int) Math.ceil(meters * 1.3 / 333);
        long fare = TRANSIT_FARE + 100L * (long) Math.max(0, Math.ceil((meters * 1.3 - 10_000) / 5_000));
        return new Transfer("PUBLIC_TRANSIT", Math.round(meters), minutes, fare, null);
    }

    static int walkMinutes(double meters) { return (int) Math.ceil(meters / 67); }

    private static String summary(List<Option> options, TransportStyle style, List<Source> sources) {
        if (options.isEmpty() && sources.stream().anyMatch(source -> source.status() == Status.NOT_CONFIGURED
                || source.status() == Status.UNAVAILABLE)) return "일부 교통 정보를 조회할 수 없어 추천하지 못했어요. 잠시 후 다시 시도해 주세요.";
        if (options.isEmpty()) return "조건에 맞는 교통편을 찾지 못했어요. 날짜나 시각을 바꿔 다시 조회해 주세요.";
        var best = options.get(0);
        String fare = best.farePerPerson() == null ? "요금 미제공" : "1인 약 %,d원".formatted(best.farePerPerson());
        var text = new StringBuilder("%s 취향에는 %s 추천해요. 총 %d분, %s이에요.".formatted(style.label, best.title() + " 편을", best.totalMinutes(), fare));
        var fastest = options.stream().filter(option -> option.tags().contains(Tag.FASTEST)).findFirst().orElse(best);
        var cheapest = options.stream().filter(option -> option.tags().contains(Tag.CHEAPEST)).findFirst().orElse(best);
        if (best.farePerPerson() != null && fastest.farePerPerson() != null && fastest.farePerPerson() > best.farePerPerson()) {
            text.append(" 가장 빠른 편보다 %,d원 저렴하고 %d분 더 걸려요.".formatted(fastest.farePerPerson() - best.farePerPerson(),
                    best.totalMinutes() - fastest.totalMinutes()));
        } else if (best.farePerPerson() != null && cheapest.farePerPerson() != null && cheapest.totalMinutes() > best.totalMinutes()) {
            text.append(" 가장 저렴한 편보다 %d분 빠르고 %,d원 더 들어요.".formatted(cheapest.totalMinutes() - best.totalMinutes(),
                    best.farePerPerson() - cheapest.farePerPerson()));
        }
        return text.toString();
    }

    private static Source failed(Mode mode, ApiException ex) {
        var status = ex.code().endsWith("_NOT_CONFIGURED") || ex.code().endsWith("_NOT_APPROVED") ? Status.NOT_CONFIGURED : Status.UNAVAILABLE;
        return new Source(mode, status, ex.getMessage());
    }

    private static int travelers(Request request) { return request.travelerCount() == null ? 1 : request.travelerCount(); }

    private static int minutes(LocalDateTime from, LocalDateTime to) { return (int) Duration.between(from, to).toMinutes(); }

    private static double meters(Place from, Place to) {
        return GeoDistance.meters(from.latitude(), from.longitude(), to.latitude(), to.longitude());
    }

    private static double distance(Place place, Hub hub) {
        return GeoDistance.meters(place.latitude(), place.longitude(), hub.latitude(), hub.longitude());
    }

    private static final List<String> NOTICES = List.of("열차·고속버스·시외버스 시각과 요금은 TAGO 시간표 기준이며 잔여 좌석은 확인하지 않습니다.",
            "역·터미널까지의 이동과 시내버스 소요 시간·요금은 거리 기반 추정치입니다.");

    enum Mode {
        TRAIN("열차"), EXPRESS_BUS("고속버스"), INTERCITY_BUS("시외버스"), FLIGHT("항공"), CITY_BUS("시내버스"), WALK("도보");
        final String label;
        Mode(String label) { this.label = label; }
    }

    enum Tag { RECOMMENDED, CHEAPEST, FASTEST }

    enum Status { AVAILABLE, REFERENCE, NO_SERVICE, OUT_OF_RANGE, NOT_CONFIGURED, UNAVAILABLE }

    record Request(@NotNull @Valid Place origin, @NotNull @Valid Place destination, @NotNull LocalDate date, @NotNull LocalTime time,
                   @NotNull TimeMode mode, @Min(1) @Max(100) Integer travelerCount, TransportStyle style,
                   @Size(max = 20) List<@NotBlank @Size(max = 100) String> preferences) {}

    record Place(@NotNull @DecimalMin("33.0") @DecimalMax("39.0") Double latitude,
                 @NotNull @DecimalMin("124.0") @DecimalMax("132.0") Double longitude) {}

    record Hub(String code, String name, String regionCode, double latitude, double longitude) {}
    record Pair(Hub from, Hub to, double accessMeters, double egressMeters) {}

    record Departure(Mode mode, Pair pair, String grade, String number, LocalDateTime departureAt, LocalDateTime arrivalAt,
                     Long fare, boolean reference) {
        Departure asReference(long days) {
            return new Departure(mode, pair, grade, number, departureAt.plusDays(days), arrivalAt.plusDays(days), fare, true);
        }
    }

    /** 집에서 역·터미널, 역·터미널에서 여행지까지의 추정 이동. */
    record Transfer(String method, long distanceMeters, int minutes, long fare, CityBusRoutes.Direct cityBus) {
        Transfer withCityBus(CityBusRoutes.Direct bus) { return new Transfer(method, distanceMeters, minutes, fare, bus); }
    }

    /** AI 일정 제안 요청에 그대로 넣는 값. 열차는 ktx, 버스는 bus에 담긴다. */
    record Selection(String regionCode, LocalDate startDate, Map<String, Object> ktx, Map<String, Object> bus,
                     Map<String, Object> flight) {}

    record Option(Mode mode, String title, String grade, String number, String originName, String destinationName,
                  LocalDateTime departureAt, LocalDateTime arrivalAt, LocalDateTime leaveAt, LocalDateTime reachAt, int totalMinutes,
                  Long ticketFare, long transferFare, Long farePerPerson, Long groupFare, boolean reference, List<Tag> tags,
                  Transfer access, Transfer egress, CityBusRoutes.Direct cityBus, Selection planSelection) {
        Option withTags(List<Tag> values) {
            return new Option(mode, title, grade, number, originName, destinationName, departureAt, arrivalAt, leaveAt, reachAt, totalMinutes,
                    ticketFare, transferFare, farePerPerson, groupFare, reference, List.copyOf(values), access, egress, cityBus, planSelection);
        }

        Option withTransfers(Transfer first, Transfer last) {
            return new Option(mode, title, grade, number, originName, destinationName, departureAt, arrivalAt, leaveAt, reachAt, totalMinutes,
                    ticketFare, transferFare, farePerPerson, groupFare, reference, tags, first, last, cityBus, planSelection);
        }
    }

    record Source(Mode mode, Status status, String message) {}
    private record StyleChoice(TransportStyle style, String source) {}

    record Result(TransportStyle style, String styleLabel, String styleSource, long distanceMeters, int travelerCount, String summary,
                  List<Option> options, List<Source> sources, List<String> notices) {}
}
