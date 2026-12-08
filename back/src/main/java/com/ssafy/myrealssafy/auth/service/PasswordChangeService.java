package com.ssafy.myrealssafy.auth.service;

import com.ssafy.myrealssafy.auth.dto.ChangePasswordRequest;
import com.ssafy.myrealssafy.auth.mapper.LoginMapper;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.nio.charset.StandardCharsets;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class PasswordChangeService {

    private final LoginMapper mapper;
    private final PasswordEncoder encoder;
    private final LoginTokenService tokens;

    public PasswordChangeService(LoginMapper mapper, PasswordEncoder encoder, LoginTokenService tokens) {
        this.mapper = mapper;
        this.encoder = encoder;
        this.tokens = tokens;
    }

    @Transactional
    public void change(long memberId, ChangePasswordRequest request) {
        if (!request.newPassword().equals(request.passwordConfirm())) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "PASSWORD_MISMATCH", "새 비밀번호 확인이 일치하지 않습니다.");
        }
        if (request.newPassword().getBytes(StandardCharsets.UTF_8).length > 72
                || request.currentPassword().getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED",
                    "비밀번호는 UTF-8 기준 72바이트 이하여야 합니다.");
        }

        String currentHash = mapper.findActivePasswordHash(memberId);
        if (currentHash == null || !encoder.matches(request.currentPassword(), currentHash)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CURRENT_PASSWORD", "현재 비밀번호를 확인해 주세요.");
        }

        // 동시에 다른 변경이 성공했다면 이미 바뀐 해시를 덮어쓰지 않는다.
        if (mapper.updatePassword(memberId, currentHash, encoder.encode(request.newPassword())) != 1) {
            throw new ApiException(HttpStatus.CONFLICT, "PASSWORD_CHANGE_CONFLICT", "비밀번호 변경을 다시 시도해 주세요.");
        }
        // Redis 세션 폐기에 실패하면 예외를 던져 DB 비밀번호 변경도 롤백한다.
        tokens.revokeAll(memberId);
    }
}
