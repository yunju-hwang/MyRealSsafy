package com.ssafy.myrealssafy.auth.dto;

public record LoginResponse(String accessToken, String tokenType, long expiresIn, Member member) {
    public record Member(long memberId, String nickname, String role) {}
}
