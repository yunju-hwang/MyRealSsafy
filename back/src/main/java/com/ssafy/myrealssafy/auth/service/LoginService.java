package com.ssafy.myrealssafy.auth.service;

import com.ssafy.myrealssafy.auth.dto.LoginRequest;
import com.ssafy.myrealssafy.auth.dto.LoginResponse;
import com.ssafy.myrealssafy.auth.mapper.LoginMapper;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class LoginService {

    private final LoginMapper mapper;
    private final PasswordEncoder passwordEncoder;
    private final LoginTokenService tokens;
    private final String dummyHash;

    public LoginService(LoginMapper mapper, PasswordEncoder passwordEncoder, LoginTokenService tokens) {
        this.mapper = mapper;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.dummyHash = passwordEncoder.encode(UUID.randomUUID().toString());
    }

    // 회원 행의 공유 잠금을 세션 발급까지 유지해 비밀번호 변경과 순서를 맞춘다.
    @Transactional
    public Result login(LoginRequest request) {
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw invalidCredentials();
        }
        var member = mapper.findByLoginId(request.loginId());

        // 미등록 아이디도 BCrypt 검증을 거쳐 동일한 인증 오류로 응답한다.
        boolean matches = passwordEncoder.matches(request.password(), member == null ? dummyHash : member.passwordHash());
        if (member == null || !matches) {
            throw invalidCredentials();
        }
        if ("SUSPENDED".equals(member.status())) {
            throw new ApiException(HttpStatus.FORBIDDEN, "MEMBER_SUSPENDED", "이용이 정지된 계정입니다.");
        }
        if (!"ACTIVE".equals(member.status())) {
            throw invalidCredentials();
        }

        var issued = tokens.issue(member.memberId(), member.role());
        var response = new LoginResponse(issued.accessToken(), "Bearer", LoginTokenService.ACCESS_TTL.toSeconds(),
                new LoginResponse.Member(member.memberId(), member.nickname(), member.role()));
        return new Result(response, issued.refreshToken());
    }

    private static ApiException invalidCredentials() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "INVALID_CREDENTIALS", "아이디 또는 비밀번호를 확인해 주세요.");
    }

    public record Result(LoginResponse response, String refreshToken) {}
}
