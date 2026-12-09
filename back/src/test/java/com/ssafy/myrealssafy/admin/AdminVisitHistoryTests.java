package com.ssafy.myrealssafy.admin;

import com.ssafy.myrealssafy.admin.AdminVisitHistoryMapper.Filter;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import org.apache.ibatis.session.Configuration;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class AdminVisitHistoryTests {
    private final AdminVisitHistoryMapper mapper = mock(AdminVisitHistoryMapper.class);
    private final AdminVisitHistoryService service = new AdminVisitHistoryService(mapper);

    @Test
    void rejectsInvertedPeriodBeforeQuerying() {
        Instant date = Instant.parse("2026-12-09T00:00:00Z");
        assertThrows(ApiException.class, () -> service.visits(new Filter(null, null, date, date), 0, 20));
        verifyNoInteractions(mapper);
    }

    @Test
    void appliesRewardFiltersToCountAndPage() {
        Filter filter = new Filter(7L, 18L, null, null);
        when(mapper.countRewards(filter)).thenReturn(45L);
        when(mapper.rewards(filter, 20, 20)).thenReturn(List.of());

        var result = service.rewards(filter, 1, 20);

        assertEquals(45L, result.totalElements());
        assertEquals(3L, result.totalPages());
        assertTrue(result.hasNext());
        verify(mapper).rewards(filter, 20, 20);
    }

    @Test
    void buildsHalfOpenTimeRangeAgainstTheCorrectColumn() {
        Configuration configuration = new Configuration();
        configuration.addMapper(AdminVisitHistoryMapper.class);
        Instant start = Instant.parse("2026-12-09T00:00:00Z");
        var parameters = Map.of("filter", new Filter(7L, 18L, start, start.plusSeconds(60)),
                "size", 20, "offset", 0L);
        String prefix = AdminVisitHistoryMapper.class.getName() + ".";
        for (var entry : Map.of("countVisits", "visited_at", "visits", "visited_at",
                "countRewards", "rewarded_at", "rewards", "rewarded_at").entrySet()) {
            String sql = configuration.getMappedStatement(prefix + entry.getKey()).getBoundSql(parameters).getSql();
            assertTrue(sql.contains("r.member_id = ?"), sql);
            assertTrue(sql.contains("r.attraction_id = ?"), sql);
            assertTrue(sql.contains("r." + entry.getValue() + " >= ?"), sql);
            assertTrue(sql.contains("r." + entry.getValue() + " < ?"), sql);
        }
    }
}
