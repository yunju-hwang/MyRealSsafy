package com.ssafy.myrealssafy.auth.service;

import com.ssafy.myrealssafy.auth.dto.SignupRequest;
import com.ssafy.myrealssafy.auth.dto.SignupResponse;
import com.ssafy.myrealssafy.auth.mapper.SignupMapper;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.nio.charset.StandardCharsets;
import java.util.HashMap;
import java.util.Map;
import java.util.regex.Pattern;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SignupService {

    private static final String ISLAND_NAME = "나의 여행섬";
    private static final int ISLAND_SIZE = 10;
    private static final int INITIAL_VERSION = 0;
    private static final Pattern DUPLICATE_FIELD = Pattern.compile(
            "for key '(?:[^']*\\.)?(login_id|email|nickname)'$");

    private final SignupMapper mapper;
    private final PasswordEncoder passwordEncoder;
    private final SignupEmailVerificationService verification;

    public SignupService(SignupMapper mapper, PasswordEncoder passwordEncoder, SignupEmailVerificationService verification) {
        this.mapper = mapper;
        this.passwordEncoder = passwordEncoder;
        this.verification = verification;
    }

    // 섬 저장에 실패하면 먼저 저장한 회원도 같은 트랜잭션에서 롤백된다.
    @Transactional
    public SignupResponse signup(SignupRequest request) {
        if (request.emailVerificationCode() == null) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "EMAIL_VERIFICATION_REQUIRED", "이메일을 인증해 주세요.");
        }
        if (!request.password().equals(request.passwordConfirm())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_MISMATCH", "비밀번호 확인이 일치하지 않습니다.");
        }
        if (!Boolean.TRUE.equals(request.termsAgreed())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "TERMS_NOT_AGREED", "필수 약관에 동의해 주세요.");
        }
        if (request.password().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED",
                    "비밀번호는 UTF-8 기준 72바이트 이하여야 합니다.");
        }

        Map<String, Object> member = new HashMap<>(Map.of(
                "loginId", request.loginId(), "passwordHash", passwordEncoder.encode(request.password()),
                "email", request.email(), "nickname", request.nickname()));

        // 동시 가입 요청도 DB의 UNIQUE 제약으로 최종 판단한다.
        long memberId;
        try {
            mapper.insertMember(member);
            memberId = ((Number) member.get("memberId")).longValue();
        } catch (DuplicateKeyException exception) {
            throw duplicateMember(exception);
        }

        verification.verify(request.email(), request.emailVerificationCode());
        if (mapper.markEmailVerified(memberId) != 1) {
            throw new IllegalStateException("이메일 인증 상태를 저장하지 못했습니다.");
        }

        Map<String, Object> island = new HashMap<>(Map.of(
                "memberId", memberId, "name", ISLAND_NAME, "width", ISLAND_SIZE, "height", ISLAND_SIZE,
                "version", INITIAL_VERSION));
        mapper.insertDefaultIsland(island);
        long islandId = ((Number) island.get("islandId")).longValue();
        return new SignupResponse(memberId, request.loginId(), request.nickname(),
                new SignupResponse.Island(islandId, ISLAND_NAME, ISLAND_SIZE, ISLAND_SIZE, "PRIVATE", INITIAL_VERSION));
    }

    private ApiException duplicateMember(DuplicateKeyException exception) {
        var match = DUPLICATE_FIELD.matcher(String.valueOf(exception.getMostSpecificCause().getMessage()));
        if (!match.find()) {
            return new ApiException(HttpStatus.CONFLICT, "CONFLICT", "이미 등록된 회원 정보가 있습니다.");
        }
        return switch (match.group(1)) {
            case "login_id" -> new ApiException(HttpStatus.CONFLICT, "DUPLICATE_LOGIN_ID", "이미 사용 중인 아이디입니다.");
            case "email" -> new ApiException(HttpStatus.CONFLICT, "DUPLICATE_EMAIL", "이미 등록된 이메일입니다.");
            default -> new ApiException(HttpStatus.CONFLICT, "DUPLICATE_NICKNAME", "이미 사용 중인 닉네임입니다.");
        };
    }
}
