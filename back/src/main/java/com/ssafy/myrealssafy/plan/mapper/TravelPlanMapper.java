package com.ssafy.myrealssafy.plan.mapper;

import com.ssafy.myrealssafy.plan.dto.PlanCreateRequest;
import com.ssafy.myrealssafy.plan.dto.PlanCreatedResponse.TravelDay;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface TravelPlanMapper {
    boolean regionExists(long regionId);

    void insertPlan(PlanInsert plan);

    int insertDays(@Param("planId") long planId, @Param("days") List<TravelDay> days);

    final class PlanInsert {
        private final long memberId;
        private final PlanCreateRequest request;
        private Long planId;

        public PlanInsert(long memberId, PlanCreateRequest request) {
            this.memberId = memberId;
            this.request = request;
        }

        public long getMemberId() { return memberId; }
        public PlanCreateRequest getRequest() { return request; }
        public Long getPlanId() { return planId; }
        public void setPlanId(Long planId) { this.planId = planId; }
    }
}
