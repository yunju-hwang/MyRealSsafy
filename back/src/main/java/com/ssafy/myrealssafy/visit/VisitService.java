package com.ssafy.myrealssafy.visit;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.global.geo.GeoDistance;
import com.ssafy.myrealssafy.plan.dto.TravelPlanView.Progress;
import com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper;
import com.ssafy.myrealssafy.notification.NotificationMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.Comparator;
import java.util.HexFormat;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
public class VisitService {
    private final VisitMapper mapper;
    private final TravelPlanMapper plans;
    private final JsonMapper json;
    private final NotificationMapper notifications;

    VisitService(VisitMapper mapper, TravelPlanMapper plans, JsonMapper json, NotificationMapper notifications) {
        this.mapper = mapper;
        this.plans = plans;
        this.json = json;
        this.notifications = notifications;
    }

    @Transactional(readOnly = true)
    public RewardPreview rewardPreview(long memberId, long attractionId) {
        var attraction = mapper.findAttraction(attractionId);
        if (attraction == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "관광지를 찾을 수 없습니다.");
        }
        boolean firstVisit = !mapper.hasVisit(memberId, attractionId);
        // 지급에 쓰는 규칙과 조회 조건을 공유하고, 방문 인증 시점에 지급 가능 여부를 다시 판단한다.
        var rule = mapper.previewReward(attractionId, attraction.typeId());
        var reward = rule == null ? null : new PreviewObject(rule.objectId(), rule.name(), rule.imageUrl());
        return new RewardPreview(attractionId, firstVisit, firstVisit && reward != null, reward);
    }

    public record RewardPreview(long attractionId, boolean firstVisit, boolean rewardAvailable, PreviewObject reward) {}

    public record PreviewObject(long objectId, String name, String imageUrl) {}

    @Transactional(readOnly = true)
    public Statistics statistics(long memberId) {
        // Mapper에서 재방문을 관광지 한 행으로 묶고, 그 횟수를 합산해 전체 방문 수를 구한다.
        var markers = mapper.findMapMarkers(memberId);
        var regionCounts = markers.stream().collect(Collectors.groupingBy(
                marker -> new Region(marker.regionId(), marker.regionName()), Collectors.counting()));
        var regions = regionCounts.entrySet().stream()
                .map(entry -> new RegionStatistics(entry.getKey().id(), entry.getKey().name(), entry.getValue()))
                .sorted(Comparator.comparingLong(RegionStatistics::regionId))
                .toList();
        long totalVisitCount = markers.stream().mapToLong(MapMarker::visitCount).sum();
        return new Statistics(totalVisitCount, markers.size(), regions.size(), mapper.countOwnedObjects(memberId),
                regions, markers);
    }

    public record Statistics(long totalVisitCount, long visitedAttractionCount, long visitedRegionCount,
                             long acquiredObjectCount, List<RegionStatistics> regions, List<MapMarker> markers) {}

    public record RegionStatistics(long regionId, String regionName, long visitedAttractionCount) {}

    public record MapMarker(long attractionId, String attractionName, long regionId, String regionName,
                            BigDecimal latitude, BigDecimal longitude, long visitCount, Instant lastVisitedAt) {}

    private record Region(long id, String name) {}

    @Transactional
    public Outcome verify(long memberId, VisitRequest request) {
        // 같은 회원의 요청을 직렬화해 최초 방문과 재시도 여부를 저장 직전에 판단한다.
        if (mapper.lockActiveMember(memberId) == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "방문 인증을 이용할 수 없는 회원입니다.");
        }
        String hash = fingerprint(request);
        var previous = mapper.findRequest(memberId, request.requestKey());
        if (previous != null) {
            if (!hash.equals(previous.requestHash()) || previous.responseJson() == null) {
                throw new ApiException(HttpStatus.CONFLICT, "IDEMPOTENCY_KEY_CONFLICT", "이미 사용한 요청 키입니다.");
            }
            return new Outcome(json.readValue(previous.responseJson(), Result.class), true);
        }

        var now = Instant.now();
        validatePosition(request, now);
        var attraction = mapper.findAttraction(request.attractionId());
        if (attraction == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "관광지를 찾을 수 없습니다.");
        }
        double meters = GeoDistance.meters(request.latitude().doubleValue(), request.longitude().doubleValue(),
                attraction.latitude().doubleValue(), attraction.longitude().doubleValue());
        if (meters > 200) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "VISIT_OUT_OF_RANGE", "관광지 200m 안에서 인증해 주세요.");
        }
        var item = request.planItemId() == null ? null : requirePlanItem(memberId, request);
        boolean first = !mapper.hasVisit(memberId, request.attractionId());
        var row = new VisitMapper.VisitInsert(memberId, request.attractionId(), request.planItemId(),
                rounded(BigDecimal.valueOf(meters)), rounded(request.accuracy()), request.requestKey(), hash,
                now.truncatedTo(ChronoUnit.SECONDS));
        if (mapper.insertVisit(row) != 1 || row.id == null) throw writeFailure();

        var reward = first ? grantReward(row, attraction.typeId()) : null;
        Integer planVersion = null;
        if (item != null) {
            planVersion = item.version();
            if ("PLANNED".equals(item.status())) {
                if (mapper.markVisited(request.planItemId()) != 1 || plans.advanceVersion(item.planId(), item.version()) != 1) {
                    throw writeFailure();
                }
                planVersion++;
            }
        }
        var result = new Result(row.id, row.attractionId, row.itemId, row.distance, row.accuracy, row.visitedAt,
                first, reward != null, reward, planVersion, true,
                item == null ? null : Progress.from(plans.findItems(item.planId())));
        if (mapper.saveSnapshot(row.id, json.writeValueAsString(result)) != 1) throw writeFailure();
        return new Outcome(result, false);
    }

    @Transactional(readOnly = true)
    public HistoryPage history(long memberId, Long regionId, Long attractionId, LocalDate startDate,
            LocalDate endDate, int page, int size, String sort) {
        boolean descending = switch (sort) {
            case "visitedAt,desc" -> true;
            case "visitedAt,asc" -> false;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "지원하지 않는 방문 기록 정렬 방식입니다.");
        };
        if ((startDate != null && (startDate.getYear() < 1000 || startDate.getYear() > 9999))
                || (endDate != null && (endDate.getYear() < 1000 || endDate.getYear() > 9999))
                || (startDate != null && endDate != null && startDate.isAfter(endDate))) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "방문 기록 조회 날짜를 확인해 주세요.");
        }
        var zone = ZoneId.of("Asia/Seoul");
        // 종료일 다음 날 0시를 제외 경계로 잡아 종료일의 방문 기록을 모두 포함한다.
        var filter = new VisitMapper.HistoryFilter(regionId, attractionId,
                startDate == null ? null : startDate.atStartOfDay(zone).toInstant(),
                endDate == null || endDate.equals(LocalDate.of(9999, 12, 31))
                        ? null : endDate.plusDays(1).atStartOfDay(zone).toInstant());
        long total = mapper.countHistory(memberId, filter);
        long offset = (long) page * size;
        List<History> content = offset < total
                ? mapper.listHistory(memberId, filter, descending, size, offset).stream().map(VisitService::toHistory).toList()
                : List.of();
        long totalPages = total / size + (total % size == 0 ? 0 : 1);
        return new HistoryPage(content, page, size, total, totalPages, (long) page + 1 < totalPages);
    }

    @Transactional(readOnly = true)
    public History detail(long memberId, long visitId) {
        var row = mapper.findOwnedHistory(memberId, visitId);
        if (row == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "방문 기록을 찾을 수 없습니다.");
        }
        return toHistory(row);
    }

    private static History toHistory(VisitMapper.HistoryRow row) {
        var reward = row.rewardHistoryId() == null ? null : new Reward(row.rewardHistoryId(), row.memberObjectId(),
                row.objectId(), row.objectName(), row.imageUrl(), row.width(), row.height());
        return new History(row.visitId(), row.attractionId(), row.attractionName(), row.regionId(), row.regionName(),
                row.planItemId(), row.distanceMeters(), row.accuracy(), row.visitedAt(), row.firstVisit(), reward != null, reward);
    }

    private VisitMapper.PlanItem requirePlanItem(long memberId, VisitRequest request) {
        var item = mapper.lockPlanItem(request.planItemId());
        if (item == null) throw new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "여행 일정을 찾을 수 없습니다.");
        if (item.memberId() != memberId) throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "본인 일정만 연결할 수 있습니다.");
        if (item.attractionId() != request.attractionId() || "SKIPPED".equals(item.status())) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "PLAN_ITEM_MISMATCH", "방문 관광지와 연결 가능한 일정을 확인해 주세요.");
        }
        return item;
    }

    private Reward grantReward(VisitMapper.VisitInsert visit, int typeId) {
        var rule = mapper.findReward(visit.attractionId, typeId);
        if (rule == null) return null;
        if (!rule.active()) throw writeFailure();
        var row = new VisitMapper.RewardInsert(visit.memberId, visit.attractionId, rule.rewardId(), visit.id, rule.objectId());
        if (mapper.insertObject(row) != 1 || row.memberObjectId == null
                || mapper.insertReward(row) != 1 || row.rewardHistoryId == null) throw writeFailure();
        notifications.rewardGranted(visit.memberId, row.rewardHistoryId);
        return new Reward(row.rewardHistoryId, row.memberObjectId, row.objectId, rule.name(), rule.imageUrl(), rule.width(), rule.height());
    }

    static void validatePosition(VisitRequest request, Instant now) {
        validatePosition(request.latitude(), request.longitude(), request.accuracy(), request.measuredAt(), now);
    }

    static void validatePosition(BigDecimal latitude, BigDecimal longitude, BigDecimal accuracy,
                                 Instant measuredAt, Instant now) {
        validatePosition(latitude, longitude, accuracy, measuredAt, now, BigDecimal.valueOf(100));
    }

    static void validatePosition(BigDecimal latitude, BigDecimal longitude, BigDecimal accuracy,
                                 Instant measuredAt, Instant now, BigDecimal maxAccuracy) {
        if (latitude.abs().compareTo(BigDecimal.valueOf(90)) > 0
                || longitude.abs().compareTo(BigDecimal.valueOf(180)) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_COORDINATE", "위도와 경도를 확인해 주세요.");
        }
        if (accuracy.signum() <= 0 || (maxAccuracy != null && accuracy.compareTo(maxAccuracy) > 0)) {
            if (maxAccuracy == null) {
                throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_GPS_ACCURACY", "GPS 정확도 값이 올바르지 않습니다.");
            }
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "GPS_ACCURACY_LOW", "GPS 정확도 100m 이하가 필요합니다.");
        }
        if (measuredAt.isAfter(now) || measuredAt.isBefore(now.minusSeconds(60))) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "INVALID_VISIT_TIME", "위치를 다시 측정해 주세요.");
        }
    }

    private static BigDecimal rounded(BigDecimal value) {
        return value.setScale(2, RoundingMode.HALF_UP);
    }

    private static String fingerprint(VisitRequest request) {
        String input = request.attractionId() + "|" + request.planItemId() + "|" + request.latitude().stripTrailingZeros()
                + "|" + request.longitude().stripTrailingZeros() + "|" + request.accuracy().stripTrailingZeros()
                + "|" + request.measuredAt();
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(input.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException ex) {
            throw new IllegalStateException(ex);
        }
    }

    private static IllegalStateException writeFailure() {
        return new IllegalStateException("방문 또는 보상 정보를 저장하지 못했습니다.");
    }

    public record HistoryPage(List<History> content, int page, int size, long totalElements, long totalPages, boolean hasNext) {}

    public record History(long visitId, long attractionId, String attractionName, long regionId, String regionName,
                          Long planItemId, BigDecimal distanceMeters, BigDecimal accuracy, Instant visitedAt,
                          boolean firstVisit, boolean rewardGranted, Reward reward) {}

    public record Outcome(Result result, boolean replayed) {}
    public record Result(long visitId, long attractionId, Long planItemId, BigDecimal distanceMeters, BigDecimal accuracy,
                         Instant visitedAt, boolean firstVisit, boolean rewardGranted, Reward reward,
                         Integer planVersion, boolean recordWritable, Progress progress) {}
    public record Reward(long rewardHistoryId, long memberObjectId, long objectId, String name, String imageUrl,
                         int width, int height) {}
}
