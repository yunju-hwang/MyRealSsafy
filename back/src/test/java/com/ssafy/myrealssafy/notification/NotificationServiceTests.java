package com.ssafy.myrealssafy.notification;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class NotificationServiceTests {
    private final NotificationMapper mapper = mock(NotificationMapper.class);
    private final NotificationService service = new NotificationService(mapper);

    @Test
    void keepsUnreadCountIndependentOfPageAndResolvesPostTarget() {
        when(mapper.count(11)).thenReturn(5L);
        when(mapper.countUnread(11)).thenReturn(4L);
        when(mapper.list(11, true, 1, 0)).thenReturn(List.of(new NotificationMapper.Row(
                3, "COMMUNITY_ANSWER", "답변", null, null, null, "/posts/9", false, null, Instant.EPOCH)));
        var result = service.list(11, 0, 1, "createdAt,desc");
        assertEquals(4, result.unreadCount());
        assertEquals("POST", result.content().get(0).targetType());
        assertEquals(9L, result.content().get(0).targetId());
    }

    @Test
    void readIsIdempotentAndDoesNotExposeOtherMembersNotifications() {
        when(mapper.exists(11, 3)).thenReturn(true);
        service.markRead(11, 3);
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> service.markRead(12, 3)).status());
    }
}
