package com.ssafy.myrealssafy.ai.rag;

import com.ssafy.myrealssafy.ai.dto.AiConversationView.Create;
import com.ssafy.myrealssafy.ai.dto.AiConversationView.Type;
import com.ssafy.myrealssafy.ai.service.AiConversationService;
import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledIfEnvironmentVariable;
import org.mockito.ArgumentMatchers;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.chat.prompt.Prompt;
import org.springframework.ai.embedding.EmbeddingModel;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.mock.web.MockMultipartFile;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.RequestPostProcessor;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.json.JsonMapper;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyList;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.authentication;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@SpringBootTest(properties = {
        "spring.ai.model.embedding=none",
        "spring.ai.openai.embedding.model=integration-test-embedding",
        "app.auth.jwt-secret=synthetic-test-secret-0123456789abcdef"
})
@ActiveProfiles("test")
@AutoConfigureMockMvc
@Transactional
@EnabledIfEnvironmentVariable(named = "RUN_RAG_MYSQL_TESTS", matches = "true")
class RagMySqlIntegrationTests {
    @Autowired private MockMvc mvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private JsonMapper json;
    @Autowired private AiConversationService conversations;
    @MockitoBean private EmbeddingModel embeddings;
    @MockitoBean private ChatModel chat;
    @MockitoBean private StringRedisTemplate redis;

    @Test
    void indexesSearchesPersistsSourcesAndDeletesDocuments() throws Exception {
        String nickname = "rag-it-" + UUID.randomUUID().toString().substring(0, 12);
        jdbc.update("INSERT INTO members (email, nickname) VALUES (?, ?)", nickname + "@example.com", nickname);
        long memberId = jdbc.queryForObject("SELECT member_id FROM members WHERE nickname = ?", Long.class, nickname);
        var member = principal(memberId, "USER");
        var admin = principal(memberId, "ADMIN");
        long conversation = conversations.create(memberId, new Create(Type.CHATBOT, "RAG 검증")).conversationId();
        var file = new MockMultipartFile("file", "guide.md", "text/markdown",
                "기본 여행섬은 10×10 크기이며 처음에는 비공개입니다.".getBytes(StandardCharsets.UTF_8));
        when(embeddings.embed(ArgumentMatchers.<String>anyList())).thenReturn(List.of(new float[]{1, 0}));
        when(redis.execute(ArgumentMatchers.<RedisScript<Long>>any(), anyList())).thenReturn(1L);
        when(chat.call(any(SystemMessage.class), any(UserMessage.class))).thenAnswer(call -> {
            UserMessage message = call.getArgument(1);
            assertTrue(message.getText().contains("10×10"));
            return "기본 여행섬은 10×10이고 비공개입니다.";
        });
        when(chat.call(any(Prompt.class))).thenReturn(new ChatResponse(List.of(
                new Generation(new AssistantMessage("여행섬 정보는 내 여행섬에서 확인할 수 있어요.")))));

        mvc.perform(get("/api/v1/ai/documents").with(member)).andExpect(status().isForbidden());
        var created = mvc.perform(multipart("/api/v1/ai/documents").file(file).param("title", "여행섬 안내").with(admin))
                .andExpect(status().isCreated()).andExpect(jsonPath("$.data.chunkCount").value(1)).andReturn();
        long document = json.readTree(created.getResponse().getContentAsByteArray()).path("data").path("documentId").asLong();
        assertEquals(2, jdbc.queryForObject("SELECT JSON_LENGTH(embedding) FROM rag_chunks WHERE document_id = ?",
                Integer.class, document));

        String question = """
                {"message":"기본 여행섬 크기는?"}
                """;
        mvc.perform(post("/api/v1/ai/conversations/{id}/messages", conversation).with(member)
                        .contentType("application/json").content(question))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.sources[0].type").value("RAG_DOCUMENT"))
                .andExpect(jsonPath("$.data.sources[0].resourceId").value(document))
                .andExpect(jsonPath("$.data.sources[0].title").value("여행섬 안내"));
        assertTrue(jdbc.queryForObject("""
                SELECT COUNT(*) FROM ai_messages WHERE conversation_id = ? AND role = 'ASSISTANT'
                AND JSON_UNQUOTE(JSON_EXTRACT(sources, '$.sources[0].type')) = 'RAG_DOCUMENT'
                """, Integer.class, conversation) > 0);

        mvc.perform(delete("/api/v1/ai/documents/{id}", document).with(admin)).andExpect(status().isNoContent());
        assertEquals(0, jdbc.queryForObject("SELECT COUNT(*) FROM rag_chunks WHERE document_id = ?", Integer.class, document));
        mvc.perform(post("/api/v1/ai/conversations/{id}/messages", conversation).with(member)
                        .contentType("application/json").content(question))
                .andExpect(status().isOk()).andExpect(jsonPath("$.data.sources").isEmpty())
                .andExpect(jsonPath("$.data.content").value("여행섬 정보는 내 여행섬에서 확인할 수 있어요."));
        verify(chat).call(any(SystemMessage.class), any(UserMessage.class));
        verify(chat).call(any(Prompt.class));
        verifyNoMoreInteractions(chat);
    }

    private static RequestPostProcessor principal(long memberId, String role) {
        return authentication(UsernamePasswordAuthenticationToken.authenticated(new AccessSession(memberId, "rag-test", role),
                null, List.of(new SimpleGrantedAuthority("ROLE_" + role))));
    }
}
