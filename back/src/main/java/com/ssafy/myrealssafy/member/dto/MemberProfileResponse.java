package com.ssafy.myrealssafy.member.dto;

public record MemberProfileResponse(long memberId, String loginId, String email, String nickname,
                                    String profileImageUrl, String role, boolean emailVerified, String socialProvider) {
    public MemberProfileResponse(long memberId, String loginId, String email, String nickname,
                                 String profileImageUrl, String role, boolean emailVerified) {
        this(memberId, loginId, email, nickname, profileImageUrl, role, emailVerified, null);
    }
}
