package com.ssafy.myrealssafy.member.mapper;

import com.ssafy.myrealssafy.member.dto.MemberProfileResponse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MemberProfileMapper {

    MemberProfileResponse findActiveProfile(@Param("memberId") long memberId);
}
