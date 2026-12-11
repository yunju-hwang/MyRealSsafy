package com.ssafy.myrealssafy.member.service;

import com.ssafy.myrealssafy.auth.mapper.LoginMapper;
import com.ssafy.myrealssafy.auth.service.LoginTokenService;
import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.member.mapper.MemberWithdrawalMapper;
import java.nio.charset.StandardCharsets;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class MemberWithdrawalService {

    private final LoginMapper loginMapper;
    private final MemberWithdrawalMapper withdrawalMapper;
    private final PasswordEncoder passwords;
    private final LoginTokenService tokens;

    public MemberWithdrawalService(LoginMapper loginMapper, MemberWithdrawalMapper withdrawalMapper,
                                   PasswordEncoder passwords, LoginTokenService tokens) {
        this.loginMapper = loginMapper;
        this.withdrawalMapper = withdrawalMapper;
        this.passwords = passwords;
        this.tokens = tokens;
    }

    @Transactional
    public void withdraw(long memberId, String currentPassword) {
        String hash = loginMapper.findActivePasswordHash(memberId);
        if (hash == null || currentPassword.getBytes(StandardCharsets.UTF_8).length > 72
                || !passwords.matches(currentPassword, hash)) {
            throw new ApiException(HttpStatus.BAD_REQUEST, "INVALID_CURRENT_PASSWORD", "현재 비밀번호를 확인해 주세요.");
        }

        String anonymized = UUID.randomUUID().toString().replace("-", "");
        if (withdrawalMapper.withdraw(memberId, hash, anonymized + "@withdrawn.invalid",
                "withdrawn-" + anonymized.substring(0, 20)) != 1) {
            throw new ApiException(HttpStatus.CONFLICT, "WITHDRAWAL_CONFLICT", "회원 정보가 변경되었습니다. 다시 시도해 주세요.");
        }
        finishWithdrawal(memberId);
    }

    @Transactional
    public void withdrawSocial(long memberId, String provider, String subject) {
        String anonymized = UUID.randomUUID().toString().replace("-", "");
        if (withdrawalMapper.withdrawSocial(memberId, provider, subject, anonymized + "@withdrawn.invalid",
                "withdrawn-" + anonymized.substring(0, 20)) != 1) {
            throw new ApiException(HttpStatus.CONFLICT, "WITHDRAWAL_CONFLICT", "회원 정보가 변경되었습니다. 다시 시도해 주세요.");
        }
        finishWithdrawal(memberId);
    }

    private void finishWithdrawal(long memberId) {
        // 회원 ID는 외래 키 유지를 위해 보존하고 공개 콘텐츠와 인증 세션을 정리한다.
        withdrawalMapper.removeSocialAccounts(memberId);
        withdrawalMapper.hidePlans(memberId);
        withdrawalMapper.hideIsland(memberId);
        withdrawalMapper.hideRecords(memberId);
        withdrawalMapper.hideHotPlaces(memberId);
        // 세션 폐기 중 오류가 발생하면 DB의 탈퇴 처리도 롤백한다.
        tokens.revokeAll(memberId);
    }
}
