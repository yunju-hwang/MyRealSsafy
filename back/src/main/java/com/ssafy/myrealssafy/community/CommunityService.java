package com.ssafy.myrealssafy.community;

import com.ssafy.myrealssafy.global.api.ApiException;
import com.ssafy.myrealssafy.notification.NotificationMapper;
import java.net.URI;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class CommunityService {
    private final CommunityMapper mapper;

    private final NotificationMapper notifications;

    CommunityService(CommunityMapper mapper, NotificationMapper notifications) {
        this.mapper = mapper;
        this.notifications = notifications;
    }

    @Transactional
    public Detail create(long memberId, CommunityController.PostRequest request) {
        if (request.boardType() == null || request.title() == null || request.content() == null) {
            throw invalid("게시판 유형, 제목과 내용을 입력해 주세요.");
        }
        validate(memberId, request);
        var row = new CommunityMapper.NewPost(memberId, request);
        if (mapper.insertPost(row) != 1 || row.id == null) throw new IllegalStateException("게시글을 저장하지 못했습니다.");
        storeImages(row.id, request.imageUrls());
        return detail(row.id, memberId);
    }

    @Transactional(readOnly = true)
    public Page<CommunityMapper.Post> list(Board board, String keyword, int page, int size, String sort) {
        boolean descending = switch (sort) {
            case "createdAt,desc" -> true;
            case "createdAt,asc" -> false;
            default -> throw invalid("지원하지 않는 게시글 정렬 방식입니다.");
        };
        String term = keyword == null || keyword.isBlank() ? null : keyword.strip();
        long count = mapper.count(board, term);
        long offset = (long) page * size;
        var content = offset < count ? mapper.list(board, term, descending, size, offset) : List.<CommunityMapper.Post>of();
        return page(content, page, size, count);
    }

    @Transactional
    public Detail read(long postId, Long viewerId) {
        if (mapper.incrementViews(postId) != 1) throw missingPost();
        return detail(postId, viewerId);
    }

    @Transactional
    public Detail update(long memberId, long postId, CommunityController.PostRequest request) {
        var post = lockPost(postId);
        requireOwner(post.memberId(), memberId);
        if (request.empty()) throw invalid("수정할 게시글 내용을 입력해 주세요.");
        validate(memberId, request);
        if (post.boardType() == Board.QNA && request.boardType() != null && request.boardType() != Board.QNA) {
            mapper.clearAccepted(postId);
        }
        mapper.updatePost(postId, request);
        if (request.imageUrls() != null) {
            mapper.deleteImages(postId);
            storeImages(postId, request.imageUrls());
        }
        return detail(postId, memberId);
    }

    @Transactional
    public void delete(long memberId, long postId) {
        requireOwner(lockPost(postId).memberId(), memberId);
        mapper.deletePost(postId);
    }

    @Transactional(readOnly = true)
    public Page<CommunityMapper.Comment> comments(long postId, int page, int size) {
        requirePost(postId);
        long count = mapper.countComments(postId);
        long offset = (long) page * size;
        var content = offset < count ? mapper.comments(postId, size, offset) : List.<CommunityMapper.Comment>of();
        return page(content, page, size, count);
    }

    @Transactional
    public CommunityMapper.Comment addComment(long memberId, long postId, Long parentId, String content) {
        var post = lockPost(postId);
        if (parentId != null && requireComment(parentId).postId() != postId) {
            throw invalid("같은 게시글의 댓글에만 답글을 달 수 있습니다.");
        }
        var row = new CommunityMapper.NewComment(postId, memberId, parentId, content);
        if (mapper.insertComment(row) != 1 || row.id == null) throw new IllegalStateException("댓글을 저장하지 못했습니다.");
        if (post.memberId() != memberId) {
            boolean answer = post.boardType() == Board.QNA && parentId == null;
            notifications.communityReply(post.memberId(), postId, answer ? "COMMUNITY_ANSWER" : "COMMUNITY_COMMENT",
                    answer ? "여행 질문에 답변이 달렸습니다." : "게시글에 댓글이 달렸습니다.");
        }
        return requireComment(row.id);
    }

    @Transactional
    public CommunityMapper.Comment editComment(long memberId, long id, String content) {
        lockCommentPost(id);
        requireOwner(requireComment(id).memberId(), memberId);
        mapper.updateComment(id, content);
        return requireComment(id);
    }

    @Transactional
    public void removeComment(long memberId, boolean admin, long id) {
        lockCommentPost(id);
        var comment = requireComment(id);
        if (!admin) requireOwner(comment.memberId(), memberId);
        mapper.deleteComment(id);
    }

    @Transactional
    public CommunityMapper.Likes setLike(long memberId, long id, boolean liked) {
        lockPost(id);
        if (liked) mapper.addLike(id, memberId);
        else mapper.removeLike(id, memberId);
        return mapper.likes(id, memberId);
    }

    @Transactional
    public CommunityMapper.Comment acceptAnswer(long memberId, long postId, long commentId) {
        var post = lockPost(postId);
        requireOwner(post.memberId(), memberId);
        if (post.boardType() != Board.QNA) throw invalid("여행 Q&A에서만 답변을 채택할 수 있습니다.");
        var answer = requireComment(commentId);
        if (answer.postId() != postId || answer.parentCommentId() != null) {
            throw invalid("해당 질문의 답변만 채택할 수 있습니다.");
        }
        // 질문 행의 잠금으로 동시에 여러 답변이 채택되는 것을 방지한다.
        if (!answer.accepted()) {
            mapper.clearAccepted(postId);
            mapper.accept(postId, commentId);
        }
        return requireComment(commentId);
    }

    private Detail detail(long id, Long viewerId) {
        return new Detail(requirePost(id), mapper.images(id), mapper.likes(id, viewerId));
    }

    private CommunityMapper.Post requirePost(long id) {
        var row = mapper.findPost(id);
        if (row == null) throw missingPost();
        return row;
    }

    private CommunityMapper.PostState lockPost(long id) {
        var row = mapper.lockPost(id);
        if (row == null) throw missingPost();
        return row;
    }

    private void lockCommentPost(long id) {
        if (mapper.lockPostForComment(id) == null) throw missingComment();
    }

    private CommunityMapper.Comment requireComment(long id) {
        var row = mapper.findComment(id);
        if (row == null) throw missingComment();
        return row;
    }

    private void validate(long memberId, CommunityController.PostRequest request) {
        if ((request.title() != null && request.title().isBlank()) || (request.content() != null && request.content().isBlank())) {
            throw invalid("제목과 내용을 확인해 주세요.");
        }
        if (request.imageUrls() != null && request.imageUrls().stream().anyMatch(url -> !validImageUrl(url))) {
            throw invalid("첨부 이미지 URL을 확인해 주세요.");
        }
        // 비공개 이미지는 작성자만 볼 수 있어 게시글에서는 깨져 보인다.
        if ((request.imageUrls() != null && request.imageUrls().stream().anyMatch(url -> url.contains(PRIVATE_MEDIA)))
                || (request.content() != null && request.content().contains(PRIVATE_MEDIA))) {
            throw invalid("커뮤니티에는 PUBLIC으로 업로드한 이미지를 사용해 주세요.");
        }
        if ((request.planId() != null && !mapper.canSharePlan(request.planId(), memberId))
                || (request.islandId() != null && !mapper.canShareIsland(request.islandId(), memberId))) {
            throw forbidden("본인의 공개 여행 계획과 여행섬만 공유할 수 있습니다.");
        }
    }

    private static final String PRIVATE_MEDIA = "/api/v1/media/private/";

    private static boolean validImageUrl(String value) {
        try {
            var uri = URI.create(value);
            return (value.startsWith("/") && !value.startsWith("//") && uri.getRawAuthority() == null)
                    || (uri.getHost() != null && uri.getUserInfo() == null
                        && ("https".equalsIgnoreCase(uri.getScheme()) || "http".equalsIgnoreCase(uri.getScheme())));
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    private void storeImages(long id, List<String> images) {
        if (images != null && !images.isEmpty()) mapper.insertImages(id, images);
    }

    private static void requireOwner(long owner, long memberId) {
        if (owner != memberId) throw forbidden("작성자만 변경할 수 있습니다.");
    }

    private static <T> Page<T> page(List<T> content, int page, int size, long count) {
        long pages = count / size + (count % size == 0 ? 0 : 1);
        return new Page<>(content, page, size, count, pages, (long) page + 1 < pages);
    }

    private static ApiException missingPost() { return new ApiException(HttpStatus.NOT_FOUND, "POST_NOT_FOUND", "게시글을 찾을 수 없습니다."); }
    private static ApiException missingComment() { return new ApiException(HttpStatus.NOT_FOUND, "COMMENT_NOT_FOUND", "댓글을 찾을 수 없습니다."); }
    private static ApiException forbidden(String message) { return new ApiException(HttpStatus.FORBIDDEN, "ACCESS_DENIED", message); }
    private static ApiException invalid(String message) { return new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", message); }

    enum Board { FREE, REVIEW, COURSE, ISLAND, QNA }
    record Detail(CommunityMapper.Post post, List<String> imageUrls, CommunityMapper.Likes likes) {}
    record Page<T>(List<T> content, int page, int size, long totalElements, long totalPages, boolean hasNext) {}
}
