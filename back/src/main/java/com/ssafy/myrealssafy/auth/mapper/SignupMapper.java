package com.ssafy.myrealssafy.auth.mapper;

import java.util.Map;
import org.apache.ibatis.annotations.Mapper;

@Mapper
public interface SignupMapper {

    int insertMember(Map<String, Object> member);

    int insertDefaultIsland(Map<String, Object> island);
}
