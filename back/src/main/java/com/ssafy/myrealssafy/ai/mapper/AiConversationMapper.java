package com.ssafy.myrealssafy.ai.mapper;

import com.ssafy.myrealssafy.ai.dto.AiConversationView.Create;
import com.ssafy.myrealssafy.ai.dto.AiConversationView.Message;
import com.ssafy.myrealssafy.ai.dto.AiConversationView.Summary;
import com.ssafy.myrealssafy.ai.dto.AiConversationView.Type;
import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Param;

@Mapper
public interface AiConversationMapper {
    int insert(InsertConversation conversation);

    Summary findOwned(@Param("memberId") long memberId, @Param("conversationId") long conversationId);

    long countOwned(@Param("memberId") long memberId, @Param("type") Type type);

    List<Summary> listOwned(@Param("memberId") long memberId, @Param("type") Type type,
            @Param("descending") boolean descending, @Param("size") int size, @Param("offset") long offset);

    List<HistoryRow> findVisibleMessages(@Param("memberId") long memberId,
                                      @Param("conversationId") long conversationId);

    List<Message> findRecentVisibleMessages(@Param("memberId") long memberId,
            @Param("conversationId") long conversationId, @Param("limit") int limit);

    Long lockOwned(@Param("memberId") long memberId, @Param("conversationId") long conversationId);

    void detachSuggestions(@Param("memberId") long memberId, @Param("conversationId") long conversationId);

    int deleteOwned(@Param("memberId") long memberId, @Param("conversationId") long conversationId);

    SavedConditions findLatestConditions(@Param("conversationId") long conversationId);

    int insertMessage(InsertMessage message);

    void touch(@Param("conversationId") long conversationId);

    record HistoryRow(long messageId, String role, String content, Instant createdAt, String metadata) {}

    record SavedConditions(long messageId, String conditionsJson) {}

    final class InsertMessage {
        private final long conversationId;
        private final String role;
        private final String content;
        private final String metadata;
        private Long messageId;

        public InsertMessage(long conversationId, String role, String content, String metadata) {
            this.conversationId = conversationId;
            this.role = role;
            this.content = content;
            this.metadata = metadata;
        }

        public long getConversationId() { return conversationId; }
        public String getRole() { return role; }
        public String getContent() { return content; }
        public String getMetadata() { return metadata; }
        public Long getMessageId() { return messageId; }
        public void setMessageId(Long messageId) { this.messageId = messageId; }
    }

    final class InsertConversation {
        private final long memberId;
        private final Create request;
        private Long conversationId;

        public InsertConversation(long memberId, Create request) {
            this.memberId = memberId;
            this.request = request;
        }

        public long getMemberId() { return memberId; }
        public Create getRequest() { return request; }
        public Long getConversationId() { return conversationId; }
        public void setConversationId(Long conversationId) { this.conversationId = conversationId; }
    }
}
