package com.ssafy.myrealssafy.ai.service;

import com.ssafy.myrealssafy.ai.dto.AiConversationView.Create;
import com.ssafy.myrealssafy.ai.dto.AiConversationView.Detail;
import com.ssafy.myrealssafy.ai.dto.AiConversationView.HistoryMessage;
import com.ssafy.myrealssafy.ai.dto.AiConversationView.Page;
import com.ssafy.myrealssafy.ai.dto.AiConversationView.Summary;
import com.ssafy.myrealssafy.ai.dto.AiConversationView.Type;
import com.ssafy.myrealssafy.ai.mapper.AiConversationMapper;
import com.ssafy.myrealssafy.ai.mapper.AiConversationMapper.InsertConversation;
import com.ssafy.myrealssafy.ai.mapper.AiConversationMapper.HistoryRow;
import com.ssafy.myrealssafy.global.api.ApiException;
import java.util.List;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;

@Service
public class AiConversationService {
    private final AiConversationMapper mapper;

    private final JsonMapper json;

    public AiConversationService(AiConversationMapper mapper, JsonMapper json) {
        this.mapper = mapper;
        this.json = json;
    }

    @Transactional
    public Summary create(long memberId, Create request) {
        String title = request.title() == null || request.title().isBlank() ? null : request.title().strip();
        var insert = new InsertConversation(memberId, new Create(request.conversationType(), title));
        if (mapper.insert(insert) != 1 || insert.getConversationId() == null) {
            throw new IllegalStateException("AI 대화를 저장하지 못했습니다.");
        }
        return findOwned(memberId, insert.getConversationId());
    }

    @Transactional(readOnly = true)
    public Page list(long memberId, Type type, int page, int size, String sort) {
        boolean descending = switch (sort) {
            case "updatedAt,desc" -> true;
            case "updatedAt,asc" -> false;
            default -> throw new ApiException(HttpStatus.BAD_REQUEST, "VALIDATION_FAILED", "지원하지 않는 AI 대화 정렬 방식입니다.");
        };
        long total = mapper.countOwned(memberId, type);
        long offset = (long) page * size;
        List<Summary> content = offset < total ? mapper.listOwned(memberId, type, descending, size, offset) : List.of();
        long totalPages = (total / size) + (total % size == 0 ? 0 : 1);
        return new Page(content, page, size, total, totalPages, (long) page + 1 < totalPages);
    }

    @Transactional(readOnly = true)
    public Detail detail(long memberId, long conversationId) {
        // 소유 대화를 찾은 뒤 화면에 공개할 수 있는 메시지만 읽는다.
        var conversation = findOwned(memberId, conversationId);
        return new Detail(conversationId, conversation.conversationType(), conversation.title(),
                conversation.createdAt(), conversation.updatedAt(), mapper.findVisibleMessages(memberId, conversationId)
                        .stream().map(row -> historyMessage(conversation.conversationType(), row)).toList());
    }

    private HistoryMessage historyMessage(Type type, HistoryRow row) {
        JsonNode attractions = json.createArrayNode();
        JsonNode sources = json.createArrayNode();
        JsonNode weather = null;
        JsonNode actions = json.createArrayNode();
        if (type == Type.CHATBOT && "ASSISTANT".equals(row.role()) && row.metadata() != null) {
            var stored = json.readTree(row.metadata());
            // 기존 관광지 답변은 출처 배열만 저장했다. 새 답변은 조회 당시의 화면 데이터도 복원한다.
            if (stored.isArray()) {
                sources = stored;
            } else {
                actions = arrayOrEmpty(stored.path("actions"));
                attractions = arrayOrEmpty(stored.path("recommendedAttractions"));
                sources = arrayOrEmpty(stored.path("sources"));
                if (stored.path("weatherEvidence").isObject()) weather = stored.path("weatherEvidence");
            }
        }
        return new HistoryMessage(row.messageId(), row.role(), row.content(), row.createdAt(), attractions, sources, weather, actions);
    }

    private JsonNode arrayOrEmpty(JsonNode value) {
        return value.isArray() ? value : json.createArrayNode();
    }

    @Transactional
    public void delete(long memberId, long conversationId) {
        if (mapper.lockOwned(memberId, conversationId) == null) throw missingConversation();

        // 제안은 보존하고 대화 연결만 해제한다. 메시지는 대화 삭제 시 FK로 함께 정리된다.
        mapper.detachSuggestions(memberId, conversationId);
        if (mapper.deleteOwned(memberId, conversationId) != 1) throw missingConversation();
    }

    public Summary findOwned(long memberId, long conversationId) {
        var conversation = mapper.findOwned(memberId, conversationId);
        if (conversation == null) {
            throw missingConversation();
        }
        return conversation;
    }

    private static ApiException missingConversation() {
        return new ApiException(HttpStatus.NOT_FOUND, "AI_CONVERSATION_NOT_FOUND", "AI 대화를 찾을 수 없습니다.");
    }
}
