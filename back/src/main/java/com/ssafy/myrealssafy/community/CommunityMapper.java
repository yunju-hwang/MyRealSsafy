package com.ssafy.myrealssafy.community;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Delete;
import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;
import org.apache.ibatis.annotations.Param;
import org.apache.ibatis.annotations.Select;
import org.apache.ibatis.annotations.Update;

@Mapper
interface CommunityMapper {
    String ACTIVE = "p.status = 'ACTIVE' AND p.deleted_at IS NULL";
    String COLUMNS = """
            SELECT p.post_id, p.member_id, CASE WHEN m.status = 'WITHDRAWN' THEN '탈퇴한 회원' ELSE m.nickname END AS nickname,
                   p.board_type, p.title, p.content, p.view_count,
                   CASE WHEN t.is_public AND t.deleted_at IS NULL AND m.status = 'ACTIVE' THEN p.plan_id END AS plan_id,
                   CASE WHEN i.is_public AND m.status = 'ACTIVE' THEN p.island_id END AS island_id,
                   p.created_at, p.updated_at
            FROM posts p JOIN members m ON p.member_id = m.member_id
            LEFT JOIN travel_plans t ON t.plan_id = p.plan_id
            LEFT JOIN islands i ON i.island_id = p.island_id
            WHERE
            """;
    String FILTER = """
             <if test="board != null">AND p.board_type = #{board}</if>
             <if test="term != null">
             AND (p.title LIKE CONCAT('%', #{term}, '%') OR p.content LIKE CONCAT('%', #{term}, '%'))
             </if>
            """;

    @Select("<script>SELECT COUNT(*) FROM posts p WHERE " + ACTIVE + FILTER + "</script>")
    long count(@Param("board") CommunityService.Board board, @Param("term") String term);

    @Select("<script>" + COLUMNS + ACTIVE + FILTER + """
            ORDER BY <choose>
              <when test="descending">p.created_at DESC, p.post_id DESC</when>
              <otherwise>p.created_at ASC, p.post_id ASC</otherwise>
            </choose>
            LIMIT #{size} OFFSET #{offset}
            </script>
            """)
    List<Post> list(@Param("board") CommunityService.Board board, @Param("term") String term,
                    @Param("descending") boolean descending, @Param("size") int size, @Param("offset") long offset);

    @Select(COLUMNS + ACTIVE + " AND p.post_id = #{id}")
    Post findPost(long id);

    @Select("SELECT p.post_id, p.member_id, p.board_type FROM posts p WHERE " + ACTIVE + " AND p.post_id = #{id} FOR UPDATE")
    PostState lockPost(long id);

    @Select("""
            SELECT p.post_id, p.member_id, p.board_type FROM posts p
            WHERE p.status = 'ACTIVE' AND p.deleted_at IS NULL
              AND p.post_id = (SELECT c.post_id FROM comments c WHERE c.comment_id = #{id})
            FOR UPDATE
            """)
    PostState lockPostForComment(long id);

    @Select("SELECT EXISTS(SELECT 1 FROM travel_plans WHERE plan_id = #{id} AND member_id = #{memberId} AND is_public = TRUE AND deleted_at IS NULL)")
    boolean canSharePlan(@Param("id") long id, @Param("memberId") long memberId);

    @Select("SELECT EXISTS(SELECT 1 FROM islands WHERE island_id = #{id} AND member_id = #{memberId} AND is_public = TRUE)")
    boolean canShareIsland(@Param("id") long id, @Param("memberId") long memberId);

    @Insert("""
            INSERT INTO posts (member_id, board_type, title, content, plan_id, island_id)
            VALUES (#{memberId}, #{request.boardType}, TRIM(#{request.title}), #{request.content},
                    #{request.planId}, #{request.islandId})
            """)
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "post_id")
    int insertPost(NewPost post);

    @Update("""
            <script>
            UPDATE posts
            <set>
                <if test="request.boardType != null">board_type = #{request.boardType},</if>
                <if test="request.title != null">title = TRIM(#{request.title}),</if>
                <if test="request.content != null">content = #{request.content},</if>
                <if test="request.planId != null">plan_id = #{request.planId},</if>
                <if test="request.islandId != null">island_id = #{request.islandId},</if>
                updated_at = CURRENT_TIMESTAMP
            </set>
            WHERE post_id = #{id}
            </script>
            """)
    void updatePost(@Param("id") long id, @Param("request") CommunityController.PostRequest request);

    @Update("UPDATE posts SET status = 'DELETED', deleted_at = CURRENT_TIMESTAMP WHERE post_id = #{id}")
    void deletePost(long id);

    @Update("UPDATE posts p SET view_count = view_count + 1 WHERE p.post_id = #{id} AND " + ACTIVE)
    int incrementViews(long id);

    @Select("SELECT file_url FROM post_attachments WHERE post_id = #{id} ORDER BY attachment_id")
    List<String> images(long id);

    @Insert("""
            <script>
            INSERT INTO post_attachments (post_id, file_name, file_url) VALUES
            <foreach collection="urls" item="url" separator=",">(#{id}, 'image', #{url})</foreach>
            </script>
            """)
    void insertImages(@Param("id") long id, @Param("urls") List<String> urls);

    @Delete("DELETE FROM post_attachments WHERE post_id = #{id}")
    void deleteImages(long id);

    @Select("""
            SELECT COUNT(*) AS like_count, COALESCE(MAX(member_id = #{viewerId,jdbcType=BIGINT}), 0) AS liked
            FROM post_likes WHERE post_id = #{id}
            """)
    Likes likes(@Param("id") long id, @Param("viewerId") Long viewerId);

    @Insert("INSERT INTO post_likes (post_id, member_id) VALUES (#{id}, #{memberId}) ON DUPLICATE KEY UPDATE post_like_id = post_like_id")
    void addLike(@Param("id") long id, @Param("memberId") long memberId);

    @Delete("DELETE FROM post_likes WHERE post_id = #{id} AND member_id = #{memberId}")
    void removeLike(@Param("id") long id, @Param("memberId") long memberId);

    String COMMENT_COLUMNS = """
            SELECT c.comment_id, c.post_id, c.member_id,
                   CASE WHEN m.status = 'WITHDRAWN' THEN '탈퇴한 회원' ELSE m.nickname END AS nickname,
                   c.parent_comment_id, c.content, c.is_accepted AS accepted, c.created_at, c.updated_at
            FROM comments c JOIN members m ON m.member_id = c.member_id WHERE c.deleted_at IS NULL
            """;

    @Select(COMMENT_COLUMNS + " AND c.comment_id = #{id}")
    Comment findComment(long id);

    @Select("SELECT COUNT(*) FROM comments WHERE post_id = #{id} AND deleted_at IS NULL")
    long countComments(long id);

    @Select(COMMENT_COLUMNS + " AND c.post_id = #{id} ORDER BY c.created_at, c.comment_id LIMIT #{size} OFFSET #{offset}")
    List<Comment> comments(@Param("id") long id, @Param("size") int size, @Param("offset") long offset);

    @Insert("INSERT INTO comments (post_id, member_id, parent_comment_id, content) VALUES (#{postId}, #{memberId}, #{parentId}, #{content})")
    @Options(useGeneratedKeys = true, keyProperty = "id", keyColumn = "comment_id")
    int insertComment(NewComment row);

    @Update("UPDATE comments SET content = #{content} WHERE comment_id = #{id} AND deleted_at IS NULL")
    void updateComment(@Param("id") long id, @Param("content") String content);

    @Update("UPDATE comments SET deleted_at = CURRENT_TIMESTAMP, is_accepted = FALSE WHERE comment_id = #{id}")
    void deleteComment(long id);

    @Update("UPDATE comments SET is_accepted = FALSE WHERE post_id = #{id} AND is_accepted = TRUE")
    void clearAccepted(long id);

    @Update("UPDATE comments SET is_accepted = TRUE WHERE post_id = #{postId} AND comment_id = #{id}")
    void accept(@Param("postId") long postId, @Param("id") long id);

    record Post(long postId, long memberId, String nickname, CommunityService.Board boardType, String title, String content,
                long viewCount, Long planId, Long islandId, Instant createdAt, Instant updatedAt) {}
    record PostState(long postId, long memberId, CommunityService.Board boardType) {}
    record Likes(long likeCount, boolean liked) {}
    record Comment(long commentId, long postId, long memberId, String nickname, Long parentCommentId,
                   String content, boolean accepted, Instant createdAt, Instant updatedAt) {}

    class NewPost {
        public final long memberId;
        public final CommunityController.PostRequest request;
        public Long id;
        NewPost(long memberId, CommunityController.PostRequest request) {
            this.memberId = memberId;
            this.request = request;
        }
    }
    class NewComment {
        public final long postId;
        public final long memberId;
        public final Long parentId;
        public final String content;
        public Long id;
        NewComment(long postId, long memberId, Long parentId, String content) {
            this.postId = postId;
            this.memberId = memberId;
            this.parentId = parentId;
            this.content = content;
        }
    }
}
