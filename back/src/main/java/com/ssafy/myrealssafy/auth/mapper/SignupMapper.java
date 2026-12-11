package com.ssafy.myrealssafy.auth.mapper;

import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Update;

@Mapper
public interface SignupMapper {

    boolean existsByLoginId(@Param("loginId") String loginId);

    boolean existsByEmail(@Param("email") String email);

    int insertMember(Map<String, Object> member);

    @Update("UPDATE members SET email_verified = TRUE WHERE member_id = #{memberId}")
    int markEmailVerified(@Param("memberId") long memberId);

    int insertDefaultIsland(Map<String, Object> island);
}
