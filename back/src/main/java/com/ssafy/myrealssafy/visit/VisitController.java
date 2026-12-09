package com.ssafy.myrealssafy.visit;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/visits")
class VisitController {
    private final VisitService visits;

    VisitController(VisitService visits) {
        this.visits = visits;
    }

    @PostMapping
    ResponseEntity<ApiResponse<VisitService.Result>> verify(@AuthenticationPrincipal AccessSession session,
            @Valid @RequestBody VisitRequest request) {
        var outcome = visits.verify(session.memberId(), request);
        String message = outcome.result().rewardGranted() ? "방문 인증 및 보상 지급이 완료되었습니다." : "방문 인증이 완료되었습니다.";
        return ResponseEntity.status(outcome.replayed() ? HttpStatus.OK : HttpStatus.CREATED)
                .body(ApiResponse.success(message, outcome.result()));
    }
}
