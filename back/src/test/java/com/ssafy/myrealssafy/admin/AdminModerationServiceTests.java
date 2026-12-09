package com.ssafy.myrealssafy.admin;

import com.ssafy.myrealssafy.admin.AdminModerationMapper.Member;
import com.ssafy.myrealssafy.admin.AdminModerationMapper.MemberStatus;
import com.ssafy.myrealssafy.admin.AdminModerationMapper.PostStatus;
import com.ssafy.myrealssafy.auth.service.LoginTokenService;
import com.ssafy.myrealssafy.global.api.ApiException;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

class AdminModerationServiceTests {
    private final AdminModerationMapper mapper = mock(AdminModerationMapper.class);
    private final LoginTokenService tokens = mock(LoginTokenService.class);
    private final AdminModerationService service = new AdminModerationService(mapper, tokens);

    @Test
    void revokesSessionsBeforeSuspendingMember() {
        var updated = member("USER", MemberStatus.SUSPENDED);
        when(mapper.lockMember(7)).thenReturn(member("USER", MemberStatus.ACTIVE));
        when(mapper.updateMemberStatus(7, MemberStatus.SUSPENDED)).thenReturn(1);
        when(mapper.member(7)).thenReturn(updated);

        assertEquals(updated, service.changeMemberStatus(7, MemberStatus.SUSPENDED));
        var order = inOrder(mapper, tokens);
        order.verify(mapper).lockMember(7);
        order.verify(tokens).revokeAll(7);
        order.verify(mapper).updateMemberStatus(7, MemberStatus.SUSPENDED);
    }

    @Test
    void rejectsAdminAndWithdrawnMembers() {
        when(mapper.lockMember(7)).thenReturn(member("ADMIN", MemberStatus.ACTIVE),
                member("USER", MemberStatus.WITHDRAWN));
        assertThrows(ApiException.class, () -> service.changeMemberStatus(7, MemberStatus.SUSPENDED));
        assertThrows(ApiException.class, () -> service.changeMemberStatus(7, MemberStatus.ACTIVE));
        verifyNoInteractions(tokens);
    }

    @Test
    void leavesMemberStatusIntactWhenSessionRevocationFails() {
        when(mapper.lockMember(7)).thenReturn(member("USER", MemberStatus.SUSPENDED));
        doThrow(new IllegalStateException("Redis unavailable")).when(tokens).revokeAll(7);
        assertThrows(IllegalStateException.class, () -> service.changeMemberStatus(7, MemberStatus.ACTIVE));
        verify(mapper, never()).updateMemberStatus(7, MemberStatus.ACTIVE);
    }

    @Test
    void hidesPostAndHotPlace() {
        when(mapper.lockPost(7)).thenReturn("ACTIVE");
        when(mapper.setPostStatus(7, PostStatus.HIDDEN)).thenReturn(1);
        when(mapper.lockHotPlace(8)).thenReturn(false);
        when(mapper.setHotPlaceHidden(8, true)).thenReturn(1);

        service.changePostStatus(7, PostStatus.HIDDEN);
        service.setHotPlaceHidden(8, true);

        verify(mapper).setPostStatus(7, PostStatus.HIDDEN);
        verify(mapper).setHotPlaceHidden(8, true);
    }

    @Test
    void locksPostBeforeDeletingComment() {
        when(mapper.lockCommentPost(7)).thenReturn(8L);
        when(mapper.deleteComment(7)).thenReturn(1);

        service.deleteComment(7);

        var order = inOrder(mapper);
        order.verify(mapper).lockCommentPost(7);
        order.verify(mapper).deleteComment(7);
    }

    private static Member member(String role, MemberStatus status) {
        return new Member(7, "윤주", role, status, null, null);
    }
}
