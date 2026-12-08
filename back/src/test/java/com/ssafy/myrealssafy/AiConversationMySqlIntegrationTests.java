package com.ssafy.myrealssafy;

import com.ssafy.myrealssafy.ai.dto.AiConversationView.Create;
import com.ssafy.myrealssafy.ai.dto.AiConversationView.Type;
import com.ssafy.myrealssafy.ai.service.AiConversationService;
import com.ssafy.myrealssafy.ai.service.AiPlannerMessageService;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.transaction.annotation.Transactional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

@SpringBootTest
@ActiveProfiles("test")
@EnabledIfEnvironmentVariable(named = "RUN_MYSQL_TESTS", matches = "true")
@Transactional
class AiConversationMySqlIntegrationTests {
    @Autowired
    private JdbcTemplate jdbc;

    @Autowired
    private AiConversationService conversations;

    @Autowired
    private AiPlannerMessageService plannerMessages;

    @MockitoBean
    private ChatModel model;

    @Test
    void persistsConversationTypeAndFiltersInternalMessages() {
        String code = "ai-test-" + UUID.randomUUID().toString().substring(0, 12);
        jdbc.update("INSERT INTO members (email, nickname) VALUES (?, ?)", code + "@example.com", code);
        long memberId = jdbc.queryForObject("SELECT member_id FROM members WHERE nickname = ?", Long.class, code);

        var planner = conversations.create(memberId, new Create(Type.PLANNER, "여행 계획"));
        var chatbot = conversations.create(memberId, new Create(Type.CHATBOT, null));
        assertNotNull(planner.createdAt());
        assertEquals(List.of(chatbot), conversations.list(memberId, Type.CHATBOT, 0, 20, "updatedAt,desc").content());
        jdbc.update("INSERT INTO ai_messages (conversation_id, role, content) VALUES (?, 'SYSTEM', 'internal')",
                planner.conversationId());
        jdbc.update("INSERT INTO ai_messages (conversation_id, role, content) VALUES (?, 'USER', '부산 여행')",
                planner.conversationId());
        assertEquals(1, conversations.detail(memberId, planner.conversationId()).messages().size());
        assertEquals("USER", conversations.detail(memberId, planner.conversationId()).messages().get(0).role());
        org.mockito.Mockito.when(model.call(
                org.mockito.ArgumentMatchers.any(org.springframework.ai.chat.messages.SystemMessage.class),
                org.mockito.ArgumentMatchers.any(org.springframework.ai.chat.messages.UserMessage.class))).thenReturn("""
                {"travelerCount":2}
                """);
        var reply = plannerMessages.send(memberId, planner.conversationId(), "두 명이 여행해");
        assertEquals(2, reply.conditions().travelerCount());
        assertEquals(3, conversations.detail(memberId, planner.conversationId()).messages().size());
        assertNotNull(jdbc.queryForObject(
                "SELECT JSON_EXTRACT(sources, '$.plannerConditions') FROM ai_messages WHERE message_id = ?",
                String.class, reply.messageId()));
        assertThrows(ApiException.class, () -> conversations.detail(memberId + 1, planner.conversationId()));
    }
}
