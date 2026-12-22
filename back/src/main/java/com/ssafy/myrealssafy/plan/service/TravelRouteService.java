package com.ssafy.myrealssafy.plan.service;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.global.geo.GeoDistance;
import com.ssafy.myrealssafy.plan.dto.RouteOptimizationRequest;
import com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper;
import com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper.RouteStop;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class TravelRouteService {
    private static final String DISTANCE_TYPE = "STRAIGHT_LINE";
    private final TravelPlanMapper mapper;

    public TravelRouteService(TravelPlanMapper mapper) {
        this.mapper = mapper;
    }

    @Transactional(readOnly = true)
    public Route route(long memberId, long planId, long dayId) {
        var plan = findPlan(planId);
        if (!plan.isPublic() && !mapper.isOwner(planId, memberId) && mapper.findSharedRole(planId, memberId) == null) {
            throw forbidden();
        }
        var stops = findStops(planId, dayId);
        return new Route(planId, dayId, plan.version(), DISTANCE_TYPE, stops, Math.round(totalDistance(stops)));
    }

    @Transactional(readOnly = true)
    public Optimization optimize(long memberId, long planId, RouteOptimizationRequest request) {
        var plan = findPlan(planId);
        if (!mapper.isOwner(planId, memberId) && !"EDITOR".equals(mapper.findSharedRole(planId, memberId))) {
            throw forbidden();
        }
        if (plan.version() != request.expectedVersion()) {
            throw new ApiException(HttpStatus.CONFLICT, "PLAN_VERSION_CONFLICT", "계획이 변경됐습니다. 다시 조회해 주세요.");
        }

        var original = findStops(planId, request.dayId());
        if (original.size() < 2) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "ROUTE_TOO_FEW_STOPS", "관광지가 두 곳 이상 있어야 동선을 비교할 수 있습니다.");
        }
        var candidate = nearestNeighbor(original);
        improveOnce(candidate);
        double before = totalDistance(original);
        double after = totalDistance(candidate);
        double bestDistance = Math.min(before, after);
        var best = after < before ? candidate : original;
        long originalMeters = Math.round(before);
        long optimizedMeters = Math.round(bestDistance);
        return new Optimization(planId, request.dayId(), plan.version(), DISTANCE_TYPE,
                original.stream().map(RouteStop::itemId).toList(), best.stream().map(RouteStop::itemId).toList(),
                originalMeters, optimizedMeters, originalMeters - optimizedMeters);
    }

    private com.ssafy.myrealssafy.plan.dto.TravelPlanView.Summary findPlan(long planId) {
        var plan = mapper.findPlan(planId);
        if (plan == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "PLAN_NOT_FOUND", "여행 계획을 찾을 수 없습니다.");
        }
        return plan;
    }

    private List<RouteStop> findStops(long planId, long dayId) {
        if (!mapper.containsDay(planId, dayId)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "PLAN_DAY_NOT_FOUND", "여행 계획의 해당 일차를 찾을 수 없습니다.");
        }
        var stops = mapper.findRouteStops(dayId);
        if (stops.stream().anyMatch(stop -> stop.latitude() == null || stop.longitude() == null
                || stop.latitude().signum() == 0 && stop.longitude().signum() == 0)) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "ROUTE_COORDINATES_MISSING", "좌표가 없는 관광지가 있습니다.");
        }
        return stops;
    }

    private static List<RouteStop> nearestNeighbor(List<RouteStop> original) {
        var route = new ArrayList<>(original);
        int start = 1;
        // 출발점과 방문 완료 일정의 위치를 고정하고 그 사이 구간에서만 가까운 관광지를 고른다.
        while (start < route.size()) {
            if (route.get(start).visited()) {
                start++;
                continue;
            }
            int end = start + 1;
            while (end < route.size() && !route.get(end).visited()) {
                end++;
            }
            for (int index = start; index < end; index++) {
                int closest = index;
                RouteStop previous = route.get(index - 1);
                double best = distance(previous, route.get(index));
                for (int candidate = index + 1; candidate < end; candidate++) {
                    double cost = distance(previous, route.get(candidate));
                    if (cost < best) {
                        closest = candidate;
                        best = cost;
                    }
                }
                Collections.swap(route, index, closest);
            }
            start = end;
        }
        return route;
    }

    private static void improveOnce(List<RouteStop> route) {
        int bestStart = -1;
        int bestEnd = -1;
        double bestGain = 0;
        for (int start = 1; start < route.size(); start++) {
            if (route.get(start).visited()) {
                continue;
            }
            RouteStop previous = route.get(start - 1);
            RouteStop first = route.get(start);
            for (int end = start + 1; end < route.size() && !route.get(end).visited(); end++) {
                RouteStop last = route.get(end);
                double gain = distance(previous, first) - distance(previous, last);
                if (end + 1 < route.size()) {
                    RouteStop next = route.get(end + 1);
                    gain += distance(last, next) - distance(first, next);
                }
                if (gain > bestGain) {
                    bestGain = gain;
                    bestStart = start;
                    bestEnd = end;
                }
            }
        }
        if (bestStart >= 0) {
            Collections.reverse(route.subList(bestStart, bestEnd + 1));
        }
    }

    private static double totalDistance(List<RouteStop> stops) {
        double sum = 0;
        for (int i = 1; i < stops.size(); i++) {
            sum += distance(stops.get(i - 1), stops.get(i));
        }
        return sum;
    }

    private static double distance(RouteStop from, RouteStop to) {
        return GeoDistance.meters(from.latitude().doubleValue(), from.longitude().doubleValue(),
                to.latitude().doubleValue(), to.longitude().doubleValue());
    }

    private static ApiException forbidden() {
        return new ApiException(HttpStatus.FORBIDDEN, "PLAN_FORBIDDEN", "여행 계획을 조회하거나 변경할 권한이 없습니다.");
    }

    public record Route(long planId, long dayId, int version, String distanceType, List<RouteStop> stops,
                        long totalDistanceMeters) {}

    public record Optimization(long planId, long dayId, int baseVersion, String distanceType,
                               List<Long> originalOrder, List<Long> optimizedOrder, long originalDistanceMeters,
                               long optimizedDistanceMeters, long savedDistanceMeters) {}
}
