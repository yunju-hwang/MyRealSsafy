package com.ssafy.myrealssafy.auth.dto;

public record SignupResponse(long memberId, String loginId, String nickname, Island island) {
    public record Island(long islandId, String name, int width, int height, String visibility, int version) {}
}
