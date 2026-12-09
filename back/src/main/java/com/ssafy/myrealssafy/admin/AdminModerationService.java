package com.ssafy.myrealssafy.admin;

import com.ssafy.myrealssafy.admin.AdminModerationMapper.MemberStatus;
import com.ssafy.myrealssafy.admin.AdminModerationMapper.PostStatus;
import com.ssafy.myrealssafy.auth.service.LoginTokenService;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class AdminModerationService {
    private final AdminModerationMapper mapper;
    private final LoginTokenService tokens;

    AdminModerationService(AdminModerationMapper mapper, LoginTokenService tokens) {
        this.mapper = mapper;
        this.tokens = tokens;
    }

    @Transactional(readOnly = true)
    public Page<AdminModerationMapper.Member> members(MemberStatus status, int page, int size, String sort) {
        boolean descending = switch (sort) {
            case "createdAt,desc" -> true;
            case "createdAt,asc" -> false;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "지원하지 않는 회원 정렬 방식입니다.");
        };
        long total = mapper.countMembers(status);
        long offset = (long) page * size;
        return page(offset < total ? mapper.members(status, descending, size, offset) : List.of(), page, size, total);
    }

    public AdminModerationMapper.Member member(long id) {
        var member = mapper.member(id);
        if (member == null) throw missing("회원을 찾을 수 없습니다.");
        return member;
    }

    @Transactional
    public AdminModerationMapper.Member changeMemberStatus(long id, MemberStatus status) {
        var current = mapper.lockMember(id);
        if (current == null) throw missing("회원을 찾을 수 없습니다.");
        if (!"USER".equals(current.role()) || current.status() == MemberStatus.WITHDRAWN || status == MemberStatus.WITHDRAWN) {
            throw new ApiException(HttpStatus.CONFLICT, "MEMBER_STATUS_CONFLICT", "일반 회원의 정지 또는 정지 해제만 가능합니다.");
        }
        if (current.status() == status) return current;

        // 정지 해제 시에도 이전 세션을 폐기한 뒤 상태를 바꿔 재로그인을 요구한다.
        tokens.revokeAll(id);
        if (mapper.updateMemberStatus(id, status) != 1) throw writeFailure();
        return member(id);
    }

    @Transactional(readOnly = true)
    public Page<AdminModerationMapper.Post> posts(int page, int size) {
        long total = mapper.countPosts();
        long offset = (long) page * size;
        return page(offset < total ? mapper.posts(size, offset) : List.of(), page, size, total);
    }

    @Transactional
    public void changePostStatus(long id, PostStatus status) {
        var current = mapper.lockPost(id);
        if (current == null || "DELETED".equals(current)) throw missing("게시글을 찾을 수 없습니다.");
        if (!current.equals(status.name()) && mapper.setPostStatus(id, status) != 1) throw writeFailure();
    }

    @Transactional(readOnly = true)
    public Page<AdminModerationMapper.Comment> comments(Long postId, int page, int size) {
        long total = mapper.countComments(postId);
        long offset = (long) page * size;
        return page(offset < total ? mapper.comments(postId, size, offset) : List.of(), page, size, total);
    }

    @Transactional
    public void deleteComment(long id) {
        // 답변 채택·수정과 동일하게 게시글 행을 먼저 잠근다.
        if (mapper.lockCommentPost(id) == null || mapper.deleteComment(id) != 1) throw missing("댓글을 찾을 수 없습니다.");
    }

    @Transactional(readOnly = true)
    public Page<AdminModerationMapper.HotPlace> hotPlaces(int page, int size) {
        long total = mapper.countHotPlaces();
        long offset = (long) page * size;
        return page(offset < total ? mapper.hotPlaces(size, offset) : List.of(), page, size, total);
    }

    @Transactional
    public void setHotPlaceHidden(long id, boolean hidden) {
        var current = mapper.lockHotPlace(id);
        if (current == null) throw missing("핫플레이스를 찾을 수 없습니다.");
        if (current != hidden && mapper.setHotPlaceHidden(id, hidden) != 1) throw writeFailure();
    }

    private static <T> Page<T> page(List<T> content, int page, int size, long total) {
        long pages = total / size + (total % size == 0 ? 0 : 1);
        return new Page<>(content, page, size, total, pages, (long) page + 1 < pages);
    }

    private static IllegalStateException writeFailure() { return new IllegalStateException("관리 상태를 변경하지 못했습니다."); }
    private static ApiException missing(String message) { return new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", message); }

    record Page<T>(List<T> content, int page, int size, long totalElements, long totalPages, boolean hasNext) {}
}
