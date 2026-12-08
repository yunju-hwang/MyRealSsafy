package com.ssafy.myrealssafy.auth.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface LoginMapper {

    LoginMember findByLoginId(@Param("loginId") String loginId);

    String findActiveRole(@Param("memberId") long memberId);

    String findActivePasswordHash(@Param("memberId") long memberId);

    int updatePassword(@Param("memberId") long memberId, @Param("currentHash") String currentHash,
                       @Param("newHash") String newHash);

    ResetAccount findResetAccount(@Param("email") String email);

    record ResetAccount(long memberId, String email, String passwordHash) {}

    record LoginMember(long memberId, String nickname, String role, String status, String passwordHash) {}
}
