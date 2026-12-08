package com.ssafy.myrealssafy.member.mapper;

import com.ssafy.myrealssafy.member.dto.TravelPreference;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MemberPreferenceMapper {

    List<TravelPreference> findAll(@Param("memberId") long memberId);

    Long lockActiveMember(@Param("memberId") long memberId);

    void deleteAll(@Param("memberId") long memberId);

    void insertAll(@Param("memberId") long memberId, @Param("preferences") List<TravelPreference> preferences);
}
