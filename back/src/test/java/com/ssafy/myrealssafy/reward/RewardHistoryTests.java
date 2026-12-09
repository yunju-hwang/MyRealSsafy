package com.ssafy.myrealssafy.reward;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class RewardHistoryTests {
    private final RewardHistoryMapper mapper = mock(RewardHistoryMapper.class);
    private final RewardHistoryService service = new RewardHistoryService(mapper);

    @Test
    void returnsOwnedRewardRecordsWithPaging() {
        var reward = new RewardHistoryMapper.Entry(901, 101, "해운대", 801, 1001, 11,
                "조개", "/shell.png", Instant.EPOCH);
        when(mapper.count(11)).thenReturn(3L);
        when(mapper.findPage(11, true, 2, 2)).thenReturn(List.of(reward));
        var page = service.list(11, 1, 2, "grantedAt,desc");
        assertEquals(List.of(reward), page.content());
        assertEquals(3, page.totalElements());
        assertEquals(2, page.totalPages());
        assertFalse(page.hasNext());
        assertEquals(List.of(), service.list(11, 2, 2, "grantedAt,desc").content());
    }

    @Test
    void rejectsUnsupportedSortBeforeQuerying() {
        assertThrows(ApiException.class, () -> service.list(11, 0, 20, "createdAt,desc"));
        verifyNoInteractions(mapper);
    }
}
