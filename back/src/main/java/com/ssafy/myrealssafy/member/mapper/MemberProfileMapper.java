package com.ssafy.myrealssafy.member.mapper;

import com.ssafy.myrealssafy.member.dto.MemberProfileResponse;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MemberProfileMapper {

    MemberProfileResponse findActiveProfile(@Param("memberId") long memberId);

    int updateProfile(@Param("memberId") long memberId, @Param("nickname") String nickname,
                      @Param("updateImage") boolean updateImage, @Param("profileImageUrl") String profileImageUrl);
}
