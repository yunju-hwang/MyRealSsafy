package com.ssafy.myrealssafy.admin;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
interface AdminModerationMapper {
    String MEMBERS = "SELECT member_id, nickname, role, status, created_at, updated_at FROM members";

    @Select("<script>SELECT COUNT(*) FROM members <if test='status != null'>WHERE status = #{status}</if></script>")
    long countMembers(@Param("status") MemberStatus status);

    @Select("<script>" + MEMBERS + """
            <if test="status != null">WHERE status = #{status}</if>
            ORDER BY <choose>
                <when test="descending">created_at DESC, member_id DESC</when>
                <otherwise>created_at ASC, member_id ASC</otherwise>
            </choose>
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<Member> members(@Param("status") MemberStatus status, @Param("descending") boolean descending,
                         @Param("size") int size, @Param("offset") long offset);

    @Select(MEMBERS + " WHERE member_id = #{id}")
    Member member(long id);

    @Select(MEMBERS + " WHERE member_id = #{id} FOR UPDATE")
    Member lockMember(long id);

    @Update("UPDATE members SET status = #{status} WHERE member_id = #{id}")
    int updateMemberStatus(@Param("id") long id, @Param("status") MemberStatus status);

    @Select("SELECT COUNT(*) FROM posts WHERE deleted_at IS NULL")
    long countPosts();

    @Select("""
            SELECT post_id, member_id, board_type, title, content, status, created_at
            FROM posts WHERE deleted_at IS NULL ORDER BY created_at DESC, post_id DESC LIMIT #{size} OFFSET #{offset}
            """)
    List<Post> posts(@Param("size") int size, @Param("offset") long offset);

    @Select("SELECT status FROM posts WHERE post_id = #{id} AND deleted_at IS NULL FOR UPDATE")
    String lockPost(long id);

    @Update("UPDATE posts SET status = #{status} WHERE post_id = #{id} AND deleted_at IS NULL")
    int setPostStatus(@Param("id") long id, @Param("status") PostStatus status);

    @Select("<script>SELECT COUNT(*) FROM comments WHERE deleted_at IS NULL"
            + "<if test='postId != null'> AND post_id = #{postId}</if></script>")
    long countComments(@Param("postId") Long postId);

    @Select("""
            <script>
            SELECT comment_id, post_id, member_id, content, is_accepted AS accepted, created_at
            FROM comments WHERE deleted_at IS NULL
            <if test="postId != null">AND post_id = #{postId}</if>
            ORDER BY created_at DESC, comment_id DESC LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<Comment> comments(@Param("postId") Long postId, @Param("size") int size, @Param("offset") long offset);

    @Select("SELECT post_id FROM posts WHERE post_id = (SELECT post_id FROM comments WHERE comment_id = #{id}) FOR UPDATE")
    Long lockCommentPost(long id);

    @Update("""
            UPDATE comments SET deleted_at = CURRENT_TIMESTAMP, is_accepted = FALSE
            WHERE comment_id = #{id} AND deleted_at IS NULL
            """)
    int deleteComment(long id);

    @Select("SELECT COUNT(*) FROM hot_places")
    long countHotPlaces();

    @Select("""
            SELECT hot_place_id, member_id, title, description, is_public, is_hidden, created_at
            FROM hot_places ORDER BY created_at DESC, hot_place_id DESC LIMIT #{size} OFFSET #{offset}
            """)
    List<HotPlace> hotPlaces(@Param("size") int size, @Param("offset") long offset);

    @Select("SELECT is_hidden FROM hot_places WHERE hot_place_id = #{id} FOR UPDATE")
    Boolean lockHotPlace(long id);

    @Update("UPDATE hot_places SET is_hidden = #{hidden} WHERE hot_place_id = #{id}")
    int setHotPlaceHidden(@Param("id") long id, @Param("hidden") boolean hidden);

    enum MemberStatus { ACTIVE, SUSPENDED, WITHDRAWN }
    enum PostStatus { ACTIVE, HIDDEN }
    record Member(long memberId, String nickname, String role, MemberStatus status, Instant createdAt, Instant updatedAt) {}
    record Post(long postId, long memberId, String boardType, String title, String content, String status, Instant createdAt) {}
    record Comment(long commentId, long postId, long memberId, String content, boolean accepted, Instant createdAt) {}
    record HotPlace(long hotPlaceId, long memberId, String title, String description, boolean isPublic, boolean isHidden, Instant createdAt) {}
}
