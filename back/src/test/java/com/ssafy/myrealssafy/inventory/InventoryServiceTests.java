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

    @Test
    void returnsOwnedMemoryAndPhotos() {
        var mapper = mock(InventoryMapper.class);
        when(mapper.findMemory(11, 101)).thenReturn(new InventoryMapper.MemoryRow(
                101, 7, "등대", "/tower.png", 9L, 8L, "해변", Instant.EPOCH, 4L, "여행", "산책"));
        var photo = new InventoryMapper.Photo(3, "/memory.jpg");
        when(mapper.findPhotos(4)).thenReturn(List.of(photo));
        var service = new InventoryService(mapper);
        assertEquals(List.of(photo), service.memory(11, 101).record().photos());
        org.junit.jupiter.api.Assertions.assertThrows(com.ssafy.myrealssafy.global.api.ApiException.class,
                () -> service.memory(12, 101));
    }

    @Test
    void catalogCountsObjectTypesAndAttachesAcquisitionRules() {
        var mapper = mock(InventoryMapper.class);
        when(mapper.findCollectibles(11)).thenReturn(List.of(
                new InventoryMapper.Collectible(7, "등대", "/tower.png", "BUILDING", 1, 2, true),
                new InventoryMapper.Collectible(8, "조개", "/shell.png", "ITEM", 1, 1, false)));
        var rule = new InventoryMapper.Acquisition(7, 3L, "해변", null, "FIRST_VISIT");
        when(mapper.findAcquisitions()).thenReturn(List.of(rule));
        var catalog = new InventoryService(mapper).catalog(11);
        assertEquals(50, catalog.percentage());
        assertEquals(List.of(rule), catalog.content().get(0).acquisitionConditions());
        assertEquals(List.of(), catalog.content().get(1).acquisitionConditions());
    }
}
