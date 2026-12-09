package com.ssafy.myrealssafy.admin;

import com.ssafy.myrealssafy.admin.AdminModerationMapper.Comment;
import com.ssafy.myrealssafy.admin.AdminModerationMapper.HotPlace;
import com.ssafy.myrealssafy.admin.AdminModerationMapper.Member;
import com.ssafy.myrealssafy.admin.AdminModerationMapper.MemberStatus;
import com.ssafy.myrealssafy.admin.AdminModerationMapper.Post;
import com.ssafy.myrealssafy.admin.AdminModerationMapper.PostStatus;
import com.ssafy.myrealssafy.admin.AdminModerationService.Page;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Positive;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/admin")
class AdminModerationController {
    private final AdminModerationService service;

    AdminModerationController(AdminModerationService service) {
        this.service = service;
    }

    @GetMapping("/members")
    ApiResponse<Page<Member>> members(@RequestParam(name = "status", required = false) MemberStatus status,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "sort", defaultValue = "createdAt,desc") String sort) {
        return ApiResponse.success("관리자 회원 목록 조회 완료", service.members(status, page, size, sort));
    }

    @GetMapping("/members/{memberId}")
    ApiResponse<Member> member(@PathVariable("memberId") @Positive long id) {
        return ApiResponse.success("관리자 회원 조회 완료", service.member(id));
    }

    @PatchMapping("/members/{memberId}/status")
    ApiResponse<Member> changeMemberStatus(@PathVariable("memberId") @Positive long id,
            @RequestBody @Valid MemberStatusRequest request) {
        return ApiResponse.success("회원 상태 변경 완료", service.changeMemberStatus(id, request.status()));
    }

    @GetMapping("/posts")
    ApiResponse<Page<Post>> posts(@RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.success("관리자 게시글 목록 조회 완료", service.posts(page, size));
    }

    @PatchMapping("/posts/{postId}/status")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void changePostStatus(@PathVariable("postId") @Positive long id, @RequestBody @Valid PostStatusRequest request) {
        service.changePostStatus(id, request.status());
    }

    @GetMapping("/comments")
    ApiResponse<Page<Comment>> comments(@RequestParam(name = "postId", required = false) @Positive Long postId,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.success("관리자 댓글 목록 조회 완료", service.comments(postId, page, size));
    }

    @DeleteMapping("/comments/{commentId}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void deleteComment(@PathVariable("commentId") @Positive long id) {
        service.deleteComment(id);
    }

    @GetMapping("/hot-places")
    ApiResponse<Page<HotPlace>> hotPlaces(@RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size) {
        return ApiResponse.success("관리자 핫플레이스 목록 조회 완료", service.hotPlaces(page, size));
    }

    @PatchMapping("/hot-places/{hotPlaceId}/hidden")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void setHotPlaceHidden(@PathVariable("hotPlaceId") @Positive long id, @RequestBody @Valid HiddenRequest request) {
        service.setHotPlaceHidden(id, request.hidden());
    }

    record MemberStatusRequest(@NotNull MemberStatus status) {}
    record PostStatusRequest(@NotNull PostStatus status) {}
    record HiddenRequest(@NotNull Boolean hidden) {}
}
