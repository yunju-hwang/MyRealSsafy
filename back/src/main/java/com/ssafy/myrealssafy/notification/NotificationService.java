package com.ssafy.myrealssafy.notification;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.time.Instant;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
class NotificationService {
    private final NotificationMapper mapper;

    NotificationService(NotificationMapper mapper) { this.mapper = mapper; }

    @Transactional(readOnly = true)
    public Page list(long memberId, int page, int size, String sort) {
        boolean descending = switch (sort) {
            case "createdAt,desc" -> true;
            case "createdAt,asc" -> false;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "지원하지 않는 알림 정렬 방식입니다.");
        };
        long total = mapper.count(memberId);
        long offset = (long) page * size;
        var content = offset < total ? mapper.list(memberId, descending, size, offset).stream().map(NotificationService::item).toList()
                : List.<Item>of();
        long pages = total / size + (total % size == 0 ? 0 : 1);
        return new Page(content, page, size, total, pages, (long) page + 1 < pages, mapper.countUnread(memberId));
    }

    @Transactional
    public void markRead(long memberId, long id) {
        if (mapper.markRead(memberId, id) == 0 && !mapper.exists(memberId, id)) {
            throw new ApiException(HttpStatus.NOT_FOUND, "RESOURCE_NOT_FOUND", "알림을 찾을 수 없습니다.");
        }
    }

    public void markAllRead(long memberId) { mapper.markAllRead(memberId); }

    private static Item item(NotificationMapper.Row row) {
        String targetType = null;
        Long targetId = null;
        if (row.suggestionId() != null) {
            targetType = "AI_PLAN_SUGGESTION";
            targetId = row.suggestionId();
        } else if (row.rewardHistoryId() != null) {
            targetType = "REWARD_HISTORY";
            targetId = row.rewardHistoryId();
        } else if (row.targetUrl() != null && row.targetUrl().matches("/posts/[0-9]{1,18}")) {
            targetType = "POST";
            targetId = Long.valueOf(row.targetUrl().substring("/posts/".length()));
        }
        return new Item(row.notificationId(), row.type(), row.title(), row.content(), targetType, targetId,
                row.targetUrl(), row.readFlag(), row.readAt(), row.createdAt());
    }

    record Item(long notificationId, String type, String title, String content, String targetType, Long targetId,
                String targetUrl, boolean read, Instant readAt, Instant createdAt) {}
    record Page(List<Item> content, int page, int size, long totalElements, long totalPages,
                boolean hasNext, long unreadCount) {}
}
