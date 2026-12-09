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

    @Test
    void savesRotatedPlacementAndIncrementsVersion() {
        var placement = new PlacementSaveRequest.Item(9L, 8, 9, 90);
        when(mapper.lockOwned(11)).thenReturn(editable());
        when(mapper.findOwnedSizes(11, java.util.Set.of(9L)))
                .thenReturn(List.of(new IslandMapper.ObjectSize(9, 1, 2, true)));
        when(mapper.insertPlacements(11, 5, List.of(placement))).thenReturn(1);
        when(mapper.bumpVersion(11, 5, 3)).thenReturn(1);
        when(mapper.findUpdatedAt(11, 5)).thenReturn(java.time.Instant.EPOCH);

        var saved = service.savePlacements(11, new PlacementSaveRequest(3, List.of(placement)));

        assertEquals(4, saved.version());
        assertEquals(1, saved.placementCount());
        var order = org.mockito.Mockito.inOrder(mapper);
        order.verify(mapper).deletePlacements(11, 5);
        order.verify(mapper).insertPlacements(11, 5, List.of(placement));
        order.verify(mapper).bumpVersion(11, 5, 3);
    }

    @Test
    void rejectsOverlapWithoutWritingAnyPlacement() {
        when(mapper.lockOwned(11)).thenReturn(editable());
        when(mapper.findOwnedSizes(11, java.util.Set.of(9L, 10L))).thenReturn(List.of(
                new IslandMapper.ObjectSize(9, 1, 2, true), new IslandMapper.ObjectSize(10, 1, 1, true)));
        var request = new PlacementSaveRequest(3, List.of(
                new PlacementSaveRequest.Item(9L, 8, 8, 90), new PlacementSaveRequest.Item(10L, 9, 8, 0)));
        assertThrows(ApiException.class, () -> service.savePlacements(11, request));
        verify(mapper).lockOwned(11);
        verify(mapper).findOwnedSizes(11, java.util.Set.of(9L, 10L));
        verifyNoMoreInteractions(mapper);
    }

    @Test
    void staleVersionIsRejectedAndEmptyListClearsPlacements() {
        when(mapper.lockOwned(11)).thenReturn(editable());
        assertThrows(ApiException.class, () -> service.savePlacements(11, new PlacementSaveRequest(2, List.of())));
        verify(mapper).lockOwned(11);
        verifyNoMoreInteractions(mapper);

        when(mapper.bumpVersion(11, 5, 3)).thenReturn(1);
        when(mapper.findUpdatedAt(11, 5)).thenReturn(java.time.Instant.EPOCH);
        assertEquals(0, service.savePlacements(11, new PlacementSaveRequest(3, List.of())).placementCount());
        verify(mapper).deletePlacements(11, 5);
        org.mockito.Mockito.verify(mapper, org.mockito.Mockito.never())
                .insertPlacements(org.mockito.ArgumentMatchers.anyLong(), org.mockito.ArgumentMatchers.anyLong(),
                        org.mockito.ArgumentMatchers.anyList());
    }

    @Test
    void updatesVisibilityAndIncrementsVersionOnlyWhenChanged() {
        when(mapper.lockOwned(11)).thenReturn(editable());
        when(mapper.updateInfo(5, 11, "여행섬", true, 3)).thenReturn(1);
        assertEquals(4, service.updateInfo(11, new IslandPatchRequest(3, null, IslandService.Visibility.PUBLIC)).version());
        assertEquals(3, service.updateInfo(11, new IslandPatchRequest(3, " 여행섬 ", null)).version());
        assertThrows(ApiException.class, () -> service.updateInfo(11, new IslandPatchRequest(2, "새 섬", null)));
    }

    @Test
    void keepsPrivatePlacementsRestrictedToOwner() {
        var island = new IslandMapper.SharedIsland(5, 11, "여행섬", null, 10, 10, "DEFAULT", false, 3);
        when(mapper.findById(5)).thenReturn(island);
        when(mapper.findByMember(11)).thenReturn(island);
        assertThrows(ApiException.class, () -> service.getById(5, null));
        assertThrows(ApiException.class, () -> service.getByMember(11, 12L));
        assertEquals(IslandService.Visibility.PRIVATE, service.getById(5, 11L).visibility());
        verify(mapper).findPlacements(11, 5);
    }

    @Test
    void updatesLikesForAnotherMembersPublicIsland() {
        when(mapper.lockById(5)).thenReturn(
                new IslandMapper.SharedIsland(5, 11, "여행섬", null, 10, 10, "DEFAULT", true, 3));
        assertThrows(ApiException.class, () -> service.setLike(5, 11, true));
        when(mapper.findLikes(5, 12L)).thenReturn(new IslandMapper.Likes(1, true), new IslandMapper.Likes(0, false));
        assertEquals(new IslandMapper.Likes(1, true), service.setLike(5, 12, true));
        assertEquals(new IslandMapper.Likes(0, false), service.setLike(5, 12, false));
        verify(mapper).addLike(5, 12);
        verify(mapper).removeLike(5, 12);
    }

    private static IslandMapper.Island editable() {
        return new IslandMapper.Island(5, "여행섬", null, 10, 10, "DEFAULT", false, 3);
    }
}
