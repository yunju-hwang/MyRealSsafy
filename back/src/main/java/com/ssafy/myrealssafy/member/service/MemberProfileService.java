package com.ssafy.myrealssafy.member.service;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.member.dto.MemberProfileResponse;
import com.ssafy.myrealssafy.member.mapper.MemberProfileMapper;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;

@Service
public class MemberProfileService {

    private final MemberProfileMapper mapper;

    public MemberProfileService(MemberProfileMapper mapper) {
        this.mapper = mapper;
    }

    public MemberProfileResponse getProfile(long memberId) {
        var profile = mapper.findActiveProfile(memberId);
        if (profile == null) {
            throw new ApiException(HttpStatus.NOT_FOUND, "MEMBER_NOT_FOUND", "회원 정보를 찾을 수 없습니다.");
        }
        return profile;
    }
}
