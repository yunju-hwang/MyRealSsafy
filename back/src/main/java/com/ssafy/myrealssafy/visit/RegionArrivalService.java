package com.ssafy.myrealssafy.visit;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.notification.NotificationMapper;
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
    private final NotificationMapper notifications;

    RegionArrivalService(RegionArrivalBoundaries boundaries, VisitMapper visits, RegionArrivalMapper arrivals,
                         NotificationMapper notifications) {
        this.boundaries = boundaries;
        this.visits = visits;
        this.arrivals = arrivals;
        this.notifications = notifications;
    }

    @Transactional
    public Result verify(long memberId, BigDecimal latitude, BigDecimal longitude, BigDecimal accuracy, Instant measuredAt) {
        String regionCode = locate(latitude, longitude, accuracy, measuredAt);
        if (regionCode == null) {
            throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "REGION_ARRIVAL_UNVERIFIED",
                    "지역을 확인할 수 없어요. 현재 위치를 다시 측정해 주세요.");
        }
        lockMember(memberId);
        var previous = arrivals.findClaim(memberId, regionCode);
        if (previous != null) return new Result(false, previous);

        var reward = arrivals.findReward(regionCode);
        if (reward == null) throw new ApiException(HttpStatus.UNPROCESSABLE_ENTITY, "REGION_REWARD_UNAVAILABLE",
                "이 지역은 아직 랜드마크 지급을 지원하지 않아요.");
        var object = new RegionArrivalMapper.InventoryInsert(memberId, reward.objectId());
        if (arrivals.insertObject(object) != 1 || object.id == null
                || arrivals.insertClaim(memberId, regionCode, object.id) != 1) {
            throw new IllegalStateException("Failed to save region arrival reward");
        }
        var claim = arrivals.findClaim(memberId, regionCode);
        if (claim == null) throw new IllegalStateException("Region arrival claim was not saved");
        return new Result(true, claim);
    }

    @Transactional
    public Availability check(long memberId, BigDecimal latitude, BigDecimal longitude, BigDecimal accuracy, Instant measuredAt) {
        String region = locate(latitude, longitude, accuracy, measuredAt);
        if (region == null) return new Availability(false, false, null);
        lockMember(memberId);
        var reward = arrivals.findReward(region);
        if (reward == null || arrivals.findClaim(memberId, region) != null) return new Availability(false, false, null);
        if (arrivals.hasAlert(memberId, region)) return new Availability(true, false, reward);
        arrivals.insertAlert(memberId, region);
        notifications.regionLandmarkAvailable(memberId, reward.regionName(), reward.name());
        return new Availability(true, true, reward);
    }

    private String locate(BigDecimal latitude, BigDecimal longitude, BigDecimal accuracy, Instant measuredAt) {
        VisitService.validatePosition(latitude, longitude, accuracy, measuredAt, Instant.now(), null);
        String code = boundaries.regionAt(latitude.doubleValue(), longitude.doubleValue());
        return "36".equals(code) ? "30" : code;
    }

    private void lockMember(long memberId) {
        if (visits.lockActiveMember(memberId) == null) {
            throw new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", "방문 인증을 이용할 수 없는 회원입니다.");
        }
    }

    record Result(boolean rewardGranted, RegionArrivalMapper.Claim reward) {}
    record Availability(boolean available, boolean notificationCreated, RegionArrivalMapper.AvailableReward reward) {}
}
