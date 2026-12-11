package com.ssafy.myrealssafy.member.mapper;

import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface MemberWithdrawalMapper {

    int withdraw(@Param("memberId") long memberId, @Param("passwordHash") String passwordHash,
                 @Param("replacementEmail") String replacementEmail, @Param("replacementNickname") String replacementNickname);

    int withdrawSocial(@Param("memberId") long memberId, @Param("provider") String provider,
                       @Param("subject") String subject, @Param("replacementEmail") String replacementEmail,
                       @Param("replacementNickname") String replacementNickname);

    void removeSocialAccounts(@Param("memberId") long memberId);

    void hidePlans(@Param("memberId") long memberId);

    void hideIsland(@Param("memberId") long memberId);

    void hideRecords(@Param("memberId") long memberId);

    void hideHotPlaces(@Param("memberId") long memberId);
}
