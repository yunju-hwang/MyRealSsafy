package com.ssafy.myrealssafy.inventory;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import org.junit.jupiter.api.Test;

class InventoryServiceTests {
    @Test
    void listsIndividuallyOwnedObjectsUsingPlacementAndCategoryFilters() {
        var mapper = mock(InventoryMapper.class);
        var service = new InventoryService(mapper);
        var first = new InventoryMapper.Item(101, 7, "등대", "BUILDING", "/tower.png", 1, 2, true, false, Instant.EPOCH);
        var second = new InventoryMapper.Item(102, 7, "등대", "BUILDING", "/tower.png", 1, 2, true, false, Instant.EPOCH);
        when(mapper.count(11, false, "BUILDING")).thenReturn(2L);
        when(mapper.list(11, false, "BUILDING", true, 20, 0)).thenReturn(List.of(first, second));
        var page = service.list(11, false, " BUILDING ", 0, 20, "acquiredAt,desc");
        assertEquals(List.of(101L, 102L), page.content().stream().map(InventoryMapper.Item::memberObjectId).toList());
        assertEquals(2, page.totalElements());
        assertFalse(page.hasNext());
        verify(mapper).list(11, false, "BUILDING", true, 20, 0);
    }
}
