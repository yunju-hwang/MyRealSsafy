package com.ssafy.myrealssafy.plan.mapper;

import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;

@Mapper
public interface PlanShareMapper {
    @Insert("""
            INSERT INTO plan_share_links (plan_id, token_hash, access_role, expires_at)
            VALUES (#{planId}, #{hash}, #{role}, CURRENT_TIMESTAMP + INTERVAL 7 DAY)
            """)
    void create(@Param("planId") long planId, @Param("hash") String hash, @Param("role") String role);

    @Select("SELECT share_id, plan_id, access_role FROM plan_share_links WHERE token_hash = #{hash} AND expires_at > CURRENT_TIMESTAMP")
    Link findActive(String hash);

    @Select("SELECT share_id, plan_id, access_role FROM plan_share_links WHERE token_hash = #{hash} AND expires_at > CURRENT_TIMESTAMP FOR UPDATE")
    Link lockActive(String hash);

    @Insert("INSERT INTO plan_share_members (share_id, member_id) VALUES (#{shareId}, #{memberId}) ON DUPLICATE KEY UPDATE member_id = #{memberId}")
    void addMember(@Param("shareId") long shareId, @Param("memberId") long memberId);

    @Delete("DELETE FROM plan_share_links WHERE plan_id = #{planId} AND share_id = #{shareId}")
    int delete(@Param("planId") long planId, @Param("shareId") long shareId);

    record Link(long shareId, long planId, String accessRole) {}
}
