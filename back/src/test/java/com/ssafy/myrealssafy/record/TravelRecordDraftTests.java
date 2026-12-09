package com.ssafy.myrealssafy.record;

import com.ssafy.myrealssafy.global.api.ApiException;
import java.time.Instant;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.Mockito.*;

class TravelRecordDraftTests {
    private final TravelRecordMapper mapper = mock(TravelRecordMapper.class);
    private final ChatModel model = mock(ChatModel.class);
    @SuppressWarnings("unchecked")
    private final ObjectProvider<ChatModel> models = mock(ObjectProvider.class);
    private final TravelRecordDraftService service = new TravelRecordDraftService(mapper, models, new JsonMapper());

    @Test
    void generatesEditableDraftWithoutSaving() {
        givenVisit();
        when(model.call(any(SystemMessage.class), any(UserMessage.class))).thenAnswer(call -> {
            UserMessage message = call.getArgument(1);
            assertTrue(message.getText().contains("\"visitDate\":\"2026-12-10\""));
            assertTrue(message.getText().contains("산책"));
            return """
                    {"title":"해변 산책","content":"해변을 걸었다."}
                    """;
        });

        assertEquals(new TravelRecordDraftService.Draft("해변 산책", "해변을 걸었다."), service.generate(7, 8, "산책"));
        verify(mapper).findDraftVisit(7, 8);
        verifyNoMoreInteractions(mapper);
    }

    @Test
    void rejectsMissingOrUnownedVisitBeforeModelLookup() {
        assertThrows(ApiException.class, () -> service.generate(7, 8, "산책"));
        verifyNoInteractions(models, model);
    }

    @Test
    void rejectsInvalidModelResponse() {
        givenVisit();
        when(model.call(any(SystemMessage.class), any(UserMessage.class))).thenReturn("{\"title\":\"제목\"}");
        assertThrows(ApiException.class, () -> service.generate(7, 8, "산책"));
    }

    private void givenVisit() {
        when(mapper.findDraftVisit(7, 8)).thenReturn(
                new TravelRecordMapper.DraftVisit("해변", Instant.parse("2026-12-09T16:00:00Z")));
        when(models.getIfAvailable()).thenReturn(model);
    }
}
