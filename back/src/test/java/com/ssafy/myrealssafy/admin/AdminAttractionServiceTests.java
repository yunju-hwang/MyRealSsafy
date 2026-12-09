package com.ssafy.myrealssafy.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import com.ssafy.myrealssafy.attraction.mapper.TourImportMapper;
import com.ssafy.myrealssafy.attraction.tour.TourSyncService;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;
import org.springframework.transaction.PlatformTransactionManager;

class AdminAttractionServiceTests {
    private final AdminAttractionMapper mapper = mock(AdminAttractionMapper.class);
    private final AdminAttractionService service = new AdminAttractionService(mapper);

    @Test
    void usesSameContentIdWhenChangingActivation() {
        when(mapper.lock(1)).thenReturn(row(true));
        when(mapper.find(1)).thenReturn(row(false));
        var result = service.changeActive(1, false);
        assertEquals(101, result.contentId());
        assertFalse(result.isActive());
        verify(mapper).setActive(1, false);
        var patch = new AdminAttractionController.Write(102L, null, null, "새 이름", null, null, null, null, null, null);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> service.update(1, patch)).status());
        verify(mapper, never()).update(anyLong(), any());
    }

    @Test
    void missingTourKeyReportsUnavailableWithoutUsingMapper() {
        var importMapper = mock(TourImportMapper.class);
        var sync = new TourSyncService("", importMapper, mock(PlatformTransactionManager.class));
        assertEquals(HttpStatus.SERVICE_UNAVAILABLE,
                assertThrows(ApiException.class, () -> sync.sync("26", null, 1, 20)).status());
        verifyNoInteractions(importMapper);
    }

    private static AdminAttractionMapper.Row row(boolean active) {
        return new AdminAttractionMapper.Row(1, 101, 26, 12, "해변", null, BigDecimal.ZERO, BigDecimal.ZERO,
                null, "OUTDOOR", active, Instant.EPOCH, Instant.EPOCH);
    }
}
