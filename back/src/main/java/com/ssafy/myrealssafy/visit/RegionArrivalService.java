package com.ssafy.myrealssafy.visit;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.math.BigDecimal;
import java.time.Instant;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class RegionArrivalService {
    private final RegionArrivalBoundaries boundaries;
    private final VisitMapper visits;
    private final RegionArrivalMapper arrivals;

    RegionArrivalService(RegionArrivalBoundaries boundaries, VisitMapper visits, RegionArrivalMapper arrivals) {
        this.boundaries = boundaries;
        this.visits = visits;
        this.arrivals = arrivals;
    }

    @Transactional
    public Result verify(long memberId, BigDecimal latitude, BigDecimal longitude, BigDecimal accuracy, Instant measuredAt) {
        VisitService.validatePosition(latitude, longitude, accuracy, measuredAt, Instant.now());
        String regionCode = boundaries.regionAt(latitude.doubleValue(), longitude.doubleValue(), accuracy.doubleValue());
        if (regionCode == null) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "REGION_ARRIVAL_UNVERIFIED",
                    "서울 또는 부산 안에서 위치를 다시 측정해 주세요.");
        }
        if (visits.lockActiveMember(memberId) == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "방문 인증을 이용할 수 없는 회원입니다.");
        }
        var previous = arrivals.findClaim(memberId, regionCode);
        if (previous != null) return new Result(false, previous);

        Long objectId = arrivals.findRewardObject(regionCode);
        if (objectId == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "REGION_REWARD_UNAVAILABLE",
                    "이 지역의 랜드마크 보상을 지급할 수 없습니다.");
        }
        var object = new RegionArrivalMapper.InventoryInsert(memberId, objectId);
        if (arrivals.insertObject(object) != 1 || object.id == null
                || arrivals.insertClaim(memberId, regionCode, object.id) != 1) {
            throw new IllegalStateException("Failed to save region arrival reward");
        }
        var claim = arrivals.findClaim(memberId, regionCode);
        if (claim == null) throw new IllegalStateException("Region arrival claim was not saved");
        return new Result(true, claim);
    }

    record Result(boolean rewardGranted, RegionArrivalMapper.Claim reward) {}
}
