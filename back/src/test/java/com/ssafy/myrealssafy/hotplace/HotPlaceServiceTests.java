package com.ssafy.myrealssafy.hotplace;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.math.BigDecimal;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class HotPlaceServiceTests {
    private final HotPlaceMapper mapper = mock(HotPlaceMapper.class);
    private final HotPlaceService service = new HotPlaceService(mapper);

    @Test
    void onlyOwnerCanReadPrivatePlace() {
        when(mapper.find(3)).thenReturn(new HotPlaceMapper.Place(3, 11, "여행자", "해변", null, null,
                BigDecimal.ZERO, BigDecimal.ZERO, null, null, null, false, Instant.EPOCH, Instant.EPOCH));
        assertEquals(3, service.get(11L, 3).hotPlaceId());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> service.get(null, 3)).status());
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> service.get(12L, 3)).status());
    }

    @Test
    void onlyOwnerCanDeletePlace() {
        when(mapper.lockOwner(3)).thenReturn(11L);
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class, () -> service.delete(12, 3)).status());
        verify(mapper).lockOwner(3);
        verifyNoMoreInteractions(mapper);
    }

    @Test
    void scopeIsPassedToBothPaginationQueries() {
        when(mapper.count(11L, 11L, false)).thenReturn(21L);
        var page = service.list(11L, 11L, false, 1, 20, "createdAt,asc");
        assertEquals(2, page.totalPages());
        verify(mapper).list(11L, 11L, false, false, 20, 20);
    }
}
