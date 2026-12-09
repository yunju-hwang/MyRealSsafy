package com.ssafy.myrealssafy.visit;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.global.geo.GeoDistance;
import com.ssafy.myrealssafy.plan.mapper.TravelPlanMapper;
import java.math.BigDecimal;
import java.math.RoundingMode;
import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HexFormat;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

@Service
public class VisitService {
    private final VisitMapper mapper;
    private final TravelPlanMapper plans;
    private final JsonMapper json;

    VisitService(VisitMapper mapper, TravelPlanMapper plans, JsonMapper json) {
        this.mapper = mapper;
        this.plans = plans;
        this.json = json;
    }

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
                first, reward != null, reward, planVersion, true);
        if (mapper.saveSnapshot(row.id, json.writeValueAsString(result)) != 1) throw writeFailure();
        return new Outcome(result, false);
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
        return new Reward(row.rewardHistoryId, row.memberObjectId, row.objectId, rule.name(), rule.imageUrl(), rule.width(), rule.height());
    }

    static void validatePosition(VisitRequest request, Instant now) {
        if (request.latitude().abs().compareTo(BigDecimal.valueOf(90)) > 0
                || request.longitude().abs().compareTo(BigDecimal.valueOf(180)) > 0) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_COORDINATE", "위도와 경도를 확인해 주세요.");
        }
        if (request.accuracy().signum() <= 0 || request.accuracy().compareTo(BigDecimal.valueOf(100)) > 0) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "GPS_ACCURACY_LOW", "GPS 정확도 100m 이하가 필요합니다.");
        }
        if (request.measuredAt().isAfter(now) || request.measuredAt().isBefore(now.minusSeconds(60))) {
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

    public record Outcome(Result result, boolean replayed) {}
    public record Result(long visitId, long attractionId, Long planItemId, BigDecimal distanceMeters, BigDecimal accuracy,
                         Instant visitedAt, boolean firstVisit, boolean rewardGranted, Reward reward,
                         Integer planVersion, boolean recordWritable) {}
    public record Reward(long rewardHistoryId, long memberObjectId, long objectId, String name, String imageUrl,
                         int width, int height) {}
}
