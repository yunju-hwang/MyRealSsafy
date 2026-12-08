package com.ssafy.myrealssafy.member.dto;

public record MemberProfileResponse(long memberId, String loginId, String email, String nickname,
                                    String profileImageUrl, String role, boolean emailVerified) {}
