package com.ssafy.myrealssafy.transport;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.CacheControl;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class TransportRecommendationController {
    private final TransportRecommender recommender;

    TransportRecommendationController(TransportRecommender recommender) { this.recommender = recommender; }

    // 사용자 위치가 URL과 접근 로그에 남지 않도록 본문으로 받는다.
    @PostMapping("/api/v1/transport/recommendations")
    ResponseEntity<ApiResponse<TransportRecommender.Result>> recommend(@AuthenticationPrincipal AccessSession session,
            @Valid @RequestBody TransportRecommender.Request request) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("교통편 추천 완료", recommender.recommend(session.memberId(), request)));
    }
}
