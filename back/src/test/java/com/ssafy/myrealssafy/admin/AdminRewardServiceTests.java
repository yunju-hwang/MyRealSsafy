package com.ssafy.myrealssafy.admin;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class AdminRewardServiceTests {
    private final AdminRewardMapper mapper = mock(AdminRewardMapper.class);
    private final AdminRewardService service = new AdminRewardService(mapper);

    @Test
    void preservesOwnedGeometryAndAllowsDeactivation() {
        var object = object(true);
        when(mapper.lockObject(4)).thenReturn(object);
        when(mapper.isOwned(4)).thenReturn(true);
        var changedWidth = new AdminRewardController.ObjectRequest(null, null, null, null, null, null, 3, null, null, null);
        assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> service.updateObject(4, changedWidth)).status());
        verify(mapper, never()).updateObject(anyLong(), any());
        when(mapper.findObject(4)).thenReturn(object(false));
        var inactivated = new AdminRewardController.ObjectRequest(null, null, null, null, null, null, null, null, null, false);
        assertEquals(false, service.updateObject(4, inactivated).isActive());
    }

    @Test
    void rejectsAmbiguousTargetAndProtectsGrantedRule() {
        var both = new AdminRewardController.RuleRequest(3L, 2, 4L, AdminRewardController.Condition.FIRST_VISIT, true);
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> service.createRule(both)).status());
        when(mapper.lockRule(6)).thenReturn(new AdminRewardMapper.RuleRow(6, 3L, null, 4, "FIRST_VISIT", true,
                Instant.EPOCH, Instant.EPOCH));
        when(mapper.hasGrants(6)).thenReturn(true);
        var replacement = new AdminRewardController.RuleRequest(null, null, 5L, null, null);
        assertEquals(HttpStatus.CONFLICT, assertThrows(ApiException.class, () -> service.updateRule(6, replacement)).status());
        verify(mapper, never()).updateRule(anyLong(), any());
    }

    private static AdminRewardMapper.ObjectRow object(boolean active) {
        return new AdminRewardMapper.ObjectRow(4, "SHELL", "조개", null, "ITEM", AdminRewardController.Rarity.COMMON,
                "/shell.png", 1, 2, false, active, Instant.EPOCH, Instant.EPOCH);
    }
}
