package com.ssafy.myrealssafy.auth.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface LoginMapper {

    LoginMember findByLoginId(@Param("loginId") String loginId);

    record LoginMember(long memberId, String nickname, String role, String status, String passwordHash) {}
}
