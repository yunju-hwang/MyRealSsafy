package com.ssafy.myrealssafy.notice;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.time.Instant;
import org.junit.jupiter.api.Test;

class NoticeServiceTests {
    @Test
    void updatesPinWithoutRequiringTitleOrContent() {
        var mapper = mock(NoticeMapper.class);
        var service = new NoticeService(mapper);
        when(mapper.lock(7)).thenReturn(7L);
        when(mapper.find(7)).thenReturn(new NoticeMapper.Detail(7, "공지", "본문", true, 0, Instant.EPOCH, Instant.EPOCH));
        assertEquals(true, service.update(7, new NoticeController.Patch(null, null, true)).isPinned());
        verify(mapper).update(7, null, null, true);
        assertThrows(ApiException.class, () -> service.update(7, new NoticeController.Patch(null, null, null)));
    }
}
