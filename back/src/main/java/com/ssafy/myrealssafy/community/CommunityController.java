package com.ssafy.myrealssafy.community;

import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import jakarta.validation.constraints.Size;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1")
class CommunityController {
    private final CommunityService community;

    CommunityController(CommunityService community) { this.community = community; }

    @PostMapping("/posts")
    @ResponseStatus(HttpStatus.CREATED)
    ApiResponse<CommunityService.Detail> create(@AuthenticationPrincipal AccessSession session, @Valid @RequestBody PostRequest request) {
        return ApiResponse.success("게시글 작성 완료", community.create(session.memberId(), request));
    }

    @GetMapping("/posts")
    ApiResponse<CommunityService.Page<CommunityMapper.Post>> list(
            @RequestParam(name = "boardType", required = false) CommunityService.Board board,
            @RequestParam(name = "keyword", required = false) @Size(max = 100) String keyword,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "sort", defaultValue = "createdAt,desc") String sort) {
        return ApiResponse.success("게시글 목록 조회 완료", community.list(board, keyword, page, size, sort));
    }

    @GetMapping("/posts/{postId}")
    ApiResponse<CommunityService.Detail> detail(@AuthenticationPrincipal AccessSession session, @PathVariable("postId") @Positive long id) {
        return ApiResponse.success("게시글 조회 완료", community.read(id, session == null ? null : session.memberId()));
    }

    @PatchMapping("/posts/{postId}")
    ApiResponse<CommunityService.Detail> update(@AuthenticationPrincipal AccessSession session,
            @PathVariable("postId") @Positive long id, @Valid @RequestBody PostRequest request) {
        return ApiResponse.success("게시글 수정 완료", community.update(session.memberId(), id, request));
    }

    @DeleteMapping("/posts/{postId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal AccessSession session, @PathVariable("postId") @Positive long id) {
        community.delete(session.memberId(), id);
    }

    @GetMapping("/posts/{postId}/comments")
    ApiResponse<CommunityService.Page<CommunityMapper.Comment>> comments(@PathVariable("postId") @Positive long id,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.success("댓글 목록 조회 완료", community.comments(id, page, size));
    }

    @PostMapping("/posts/{postId}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    ApiResponse<CommunityMapper.Comment> addComment(@AuthenticationPrincipal AccessSession session,
            @PathVariable("postId") @Positive long id, @Valid @RequestBody CommentRequest request) {
        return ApiResponse.success("댓글 작성 완료", community.addComment(session.memberId(), id, request.parentCommentId(), request.content()));
    }

    @PatchMapping("/comments/{commentId}")
    ApiResponse<CommunityMapper.Comment> editComment(@AuthenticationPrincipal AccessSession session,
            @PathVariable("commentId") @Positive long id, @Valid @RequestBody CommentPatch request) {
        return ApiResponse.success("댓글 수정 완료", community.editComment(session.memberId(), id, request.content()));
    }

    @DeleteMapping("/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteComment(@AuthenticationPrincipal AccessSession session, @PathVariable("commentId") @Positive long id) {
        community.removeComment(session.memberId(), "ADMIN".equals(session.role()), id);
    }

    @PutMapping("/posts/{postId}/likes/me")
    ApiResponse<CommunityMapper.Likes> addLike(@AuthenticationPrincipal AccessSession session, @PathVariable("postId") @Positive long id) {
        return ApiResponse.success("좋아요 등록 완료", community.setLike(session.memberId(), id, true));
    }

    @DeleteMapping("/posts/{postId}/likes/me")
    ApiResponse<CommunityMapper.Likes> removeLike(@AuthenticationPrincipal AccessSession session, @PathVariable("postId") @Positive long id) {
        return ApiResponse.success("좋아요 취소 완료", community.setLike(session.memberId(), id, false));
    }

    @PatchMapping("/posts/{postId}/accepted-answer")
    ApiResponse<CommunityMapper.Comment> accept(@AuthenticationPrincipal AccessSession session,
            @PathVariable("postId") @Positive long id, @Valid @RequestBody AnswerRequest request) {
        return ApiResponse.success("답변 채택 완료", community.acceptAnswer(session.memberId(), id, request.commentId()));
    }

    record PostRequest(CommunityService.Board boardType, @Size(max = 200) String title, @Size(max = 10000) String content,
                       @Positive Long planId, @Positive Long islandId,
                       @Size(max = 10) List<@NotBlank @Size(max = 500) String> imageUrls) {
        boolean empty() {
            return boardType == null && title == null && content == null && planId == null && islandId == null && imageUrls == null;
        }
    }
    record CommentRequest(@Positive Long parentCommentId, @NotBlank @Size(max = 2000) String content) {}
    record CommentPatch(@NotBlank @Size(max = 2000) String content) {}
    record AnswerRequest(@NotNull @Positive Long commentId) {}
}
