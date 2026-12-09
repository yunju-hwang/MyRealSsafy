package com.ssafy.myrealssafy.community;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.Mockito.*;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpStatus;

class CommunityServiceTests {
    private final CommunityMapper mapper = mock(CommunityMapper.class);
    private final CommunityService service = new CommunityService(mapper, mock(com.ssafy.myrealssafy.notification.NotificationMapper.class));

    @Test
    void rejectsSharingUnownedOrPrivatePlan() {
        var request = new CommunityController.PostRequest(CommunityService.Board.COURSE, "여행", "일정", 3L, null, null);
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class, () -> service.create(11, request)).status());
        verify(mapper, never()).insertPost(any());
    }

    @Test
    void onlyQuestionOwnerCanAcceptDirectAnswerFromSamePost() {
        when(mapper.lockPost(1)).thenReturn(new CommunityMapper.PostState(1, 11, CommunityService.Board.QNA));
        when(mapper.findComment(2)).thenReturn(comment(5, false), comment(1, false), comment(1, true));
        assertEquals(HttpStatus.FORBIDDEN, assertThrows(ApiException.class, () -> service.acceptAnswer(12, 1, 2)).status());
        assertEquals(HttpStatus.BAD_REQUEST, assertThrows(ApiException.class, () -> service.acceptAnswer(11, 1, 2)).status());
        assertEquals(true, service.acceptAnswer(11, 1, 2).accepted());
        var operations = inOrder(mapper);
        operations.verify(mapper).clearAccepted(1);
        operations.verify(mapper).accept(1, 2);
    }

    @Test
    void togglesLikesOnlyForActivePost() {
        assertEquals(HttpStatus.NOT_FOUND, assertThrows(ApiException.class, () -> service.setLike(11, 1, true)).status());
        when(mapper.lockPost(1)).thenReturn(new CommunityMapper.PostState(1, 12, CommunityService.Board.FREE));
        when(mapper.likes(1, 11L)).thenReturn(new CommunityMapper.Likes(1, true), new CommunityMapper.Likes(0, false));
        assertEquals(new CommunityMapper.Likes(1, true), service.setLike(11, 1, true));
        assertEquals(new CommunityMapper.Likes(0, false), service.setLike(11, 1, false));
        verify(mapper).addLike(1, 11);
        verify(mapper).removeLike(1, 11);
    }

    private static CommunityMapper.Comment comment(long postId, boolean accepted) {
        return new CommunityMapper.Comment(2, postId, 12, "여행자", null, "답변", accepted, Instant.EPOCH, Instant.EPOCH);
    }
}
