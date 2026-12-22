package com.ssafy.myrealssafy.auth.mapper;

import java.util.Map;
import java.util.List;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface SocialLoginMapper {
    @Select("SELECT member_id FROM social_accounts WHERE provider = #{provider} AND provider_user_id = #{subject}")
    Long findMemberId(@Param("provider") String provider, @Param("subject") String subject);

    @Select("SELECT provider_user_id FROM social_accounts WHERE member_id = #{memberId} AND provider = #{provider}")
    String findSubject(@Param("memberId") long memberId, @Param("provider") String provider);

    @Select("SELECT provider FROM social_accounts WHERE member_id = #{memberId} ORDER BY provider")
    List<String> findProviders(long memberId);

    @Select("SELECT member_id FROM members WHERE member_id = #{memberId} AND status = 'ACTIVE' AND deleted_at IS NULL FOR UPDATE")
    Long lockActiveMemberForLink(long memberId);

    @Select("""
            SELECT EXISTS (
                SELECT 1 FROM social_accounts s JOIN members m ON m.member_id = s.member_id
                WHERE s.member_id = #{memberId} AND s.provider = #{provider}
                  AND m.status = 'ACTIVE' AND m.deleted_at IS NULL AND m.password_hash IS NULL
            )
            """)
    boolean canWithdraw(@Param("memberId") long memberId, @Param("provider") String provider);

    @Select("SELECT member_id, nickname, role, status FROM members WHERE member_id = #{id} FOR SHARE")
    Member lockMember(@Param("id") long id);

    @Insert("INSERT INTO members (email, nickname, email_verified) VALUES (#{email}, #{nickname}, #{emailVerified})")
    @Options(useGeneratedKeys = true, keyProperty = "memberId", keyColumn = "member_id")
    int insertMember(Map<String, Object> member);

    @Insert("INSERT INTO social_accounts (member_id, provider, provider_user_id) VALUES (#{memberId}, #{provider}, #{subject})")
    int insertAccount(@Param("memberId") long memberId, @Param("provider") String provider, @Param("subject") String subject);

    record Member(long memberId, String nickname, String role, String status) {}
}
