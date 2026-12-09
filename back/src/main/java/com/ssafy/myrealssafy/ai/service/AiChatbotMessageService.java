package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.ai.dto.AiConversationView.Message;
import com.ssafy.myrealssafy.ai.dto.AiConversationView.Type;
import com.ssafy.myrealssafy.ai.mapper.AiConversationMapper;
import com.ssafy.myrealssafy.ai.mapper.AiConversationMapper.InsertMessage;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.net.SocketTimeoutException;
import java.net.http.HttpTimeoutException;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.messages.SystemMessage;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.ai.chat.model.ChatModel;
import org.springframework.beans.factory.ObjectProvider;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataAccessException;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.data.redis.core.script.RedisScript;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.PlatformTransactionManager;
import org.springframework.transaction.support.TransactionTemplate;

@Service
public class AiChatbotMessageService {
    private static final RedisScript<Long> COUNT_REQUEST = RedisScript.of("""
            local count = redis.call('INCR', KEYS[1])
            if count == 1 then redis.call('EXPIRE', KEYS[1], 60) end
            return count
            """, Long.class);

    private static final String INSTRUCTIONS = """
            한국어 여행 도우미로서 여행 준비와 일반 여행 질문에 간결하게 답한다.
            실시간 날씨, 영업시간, 가격, 교통 상황은 확인할 수 없으므로 확인한 것처럼 말하지 않는다.
            이 대화에는 일정 저장이나 수정 기능이 없다. 사용자가 요청하면 앱의 AI 여행 플래너로 안내한다.
            여행과 관련 없는 질문은 여행 질문으로 안내한다.
            """;

    private final AiConversationMapper conversations;
    private final ObjectProvider<ChatModel> models;
    private final StringRedisTemplate redis;
    private final String keyPrefix;
    private final TransactionTemplate transaction;

    public AiChatbotMessageService(AiConversationMapper conversations, ObjectProvider<ChatModel> models,
            StringRedisTemplate redis, @Value("${app.auth.redis-key-prefix}") String keyPrefix,
            PlatformTransactionManager manager) {
        this.conversations = conversations;
        this.models = models;
        this.redis = redis;
        this.keyPrefix = keyPrefix;
        this.transaction = new TransactionTemplate(manager);
    }

    public Reply send(long memberId, long conversationId, String question) {
        var model = models.getIfAvailable();
        if (model == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "AI 모델이 설정되지 않았습니다.");
        }
        checkRateLimit(memberId);
        var history = conversations.findRecentVisibleMessages(memberId, conversationId, 6);
        String answer = ask(model, history, question.strip());
        // 모델을 기다리는 동안 대화 잠금을 보유하지 않는다. 저장 시 최신 메시지를 확인한다.
        long messageId = Objects.requireNonNull(transaction.execute(status -> {
            if (conversations.lockOwned(memberId, conversationId) == null) {
                throw new ApiException(HttpStatus.NOT_FOUND, "AI_CONVERSATION_NOT_FOUND", "AI 대화를 찾을 수 없습니다.");
            }
            if (latestId(history) != latestId(conversations.findRecentVisibleMessages(memberId, conversationId, 1))) {
                throw new ApiException(HttpStatus.CONFLICT, "AI_CONVERSATION_CHANGED", "대화가 변경됐습니다. 다시 시도해 주세요.");
            }
            save(conversationId, "USER", question.strip());
            long replyId = save(conversationId, "ASSISTANT", answer);
            conversations.touch(conversationId);
            return replyId;
        }));
        return new Reply(conversationId, Type.CHATBOT, messageId, "ASSISTANT", answer);
    }

    private void checkRateLimit(long memberId) {
        Long requests;
        try {
            requests = redis.execute(COUNT_REQUEST, List.of(keyPrefix + ":ai:chatbot-rate:" + memberId));
        } catch (DataAccessException ex) {
            requests = null;
        }
        if (requests == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "SERVICE_UNAVAILABLE", "AI 챗봇을 잠시 이용할 수 없습니다.");
        }
        if (requests > 10) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS, "RATE_LIMIT_EXCEEDED", "잠시 후 다시 시도해 주세요.");
        }
    }

    private String ask(ChatModel model, List<Message> history, String question) {
        var prompt = new ArrayList<org.springframework.ai.chat.messages.Message>();
        prompt.add(new SystemMessage(INSTRUCTIONS));
        for (int i = history.size() - 1; i >= 0; i--) {
            var message = history.get(i);
            String content = message.content();
            int length = Math.min(content.codePointCount(0, content.length()), 1000);
            String excerpt = content.substring(0, content.offsetByCodePoints(0, length));
            prompt.add("USER".equals(message.role()) ? new UserMessage(excerpt) : new AssistantMessage(excerpt));
        }
        prompt.add(new UserMessage(question));
        String answer;
        try {
            answer = model.call(prompt.toArray(org.springframework.ai.chat.messages.Message[]::new));
        } catch (RuntimeException ex) {
            for (Throwable cause = ex; cause != null; cause = cause.getCause()) {
                if (cause instanceof SocketTimeoutException || cause instanceof HttpTimeoutException) {
                    throw new ApiException(HttpStatus.GATEWAY_TIMEOUT, "AI_TIMEOUT", "AI 응답 시간이 초과됐습니다.");
                }
            }
            throw new ApiException(HttpStatus.BAD_GATEWAY, "EXTERNAL_API_ERROR", "AI 모델 응답을 받지 못했습니다.");
        }
        if (answer == null || answer.isBlank() || answer.length() > 10000) {
            throw new ApiException(HttpStatus.BAD_GATEWAY, "AI_RESPONSE_INVALID", "AI 답변을 처리할 수 없습니다.");
        }
        return answer.strip();
    }

    private long save(long conversationId, String role, String content) {
        var row = new InsertMessage(conversationId, role, content, null);
        if (conversations.insertMessage(row) != 1 || row.getMessageId() == null) {
            throw new IllegalStateException("AI 대화 메시지를 저장하지 못했습니다.");
        }
        return row.getMessageId();
    }

    private static long latestId(List<Message> messages) {
        return messages.isEmpty() ? 0 : messages.get(0).messageId();
    }

    public record Reply(long conversationId, Type conversationType, long messageId, String role, String content) {}
}
