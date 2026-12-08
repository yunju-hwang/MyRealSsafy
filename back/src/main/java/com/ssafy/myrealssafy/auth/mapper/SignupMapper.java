package com.ssafy.myrealssafy.auth.mapper;

import java.util.Map;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface SignupMapper {

    boolean existsByLoginId(@Param("loginId") String loginId);

    boolean existsByEmail(@Param("email") String email);

    int insertMember(Map<String, Object> member);

    int insertDefaultIsland(Map<String, Object> island);
}
