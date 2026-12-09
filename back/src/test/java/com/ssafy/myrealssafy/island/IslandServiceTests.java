package com.ssafy.myrealssafy.island;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.util.List;
import org.junit.jupiter.api.Test;

class IslandServiceTests {
    private final IslandMapper mapper = mock(IslandMapper.class);
    private final IslandService service = new IslandService(mapper);

    @Test
    void returnsOwnedIslandWithPlacementGeometry() {
        var placement = new IslandMapper.Placement(4, 9, 2, "등대", "/lighthouse.png", 1, 2, 3, 4, 90);
        when(mapper.findOwned(11)).thenReturn(new IslandMapper.Island(5, "여행섬", null, 10, 10, "DEFAULT", false, 3));
        when(mapper.findPlacements(11, 5)).thenReturn(List.of(placement));

        var detail = service.getMine(11);
        assertEquals(IslandService.Visibility.PRIVATE, detail.visibility());
        assertEquals(10, detail.width());
        assertEquals(3, detail.version());
        assertEquals(List.of(placement), detail.placements());
    }

    @Test
    void missingIslandDoesNotQueryPlacements() {
        assertThrows(ApiException.class, () -> service.getMine(11));
        verify(mapper).findOwned(11);
        verifyNoMoreInteractions(mapper);
    }
}
