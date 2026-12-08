package com.ssafy.myrealssafy.ai.mapper;

import com.ssafy.myrealssafy.ai.dto.AiConversationView.Create;
import com.ssafy.myrealssafy.ai.dto.AiConversationView.Message;
import com.ssafy.myrealssafy.ai.dto.AiConversationView.Summary;
import com.ssafy.myrealssafy.ai.dto.AiConversationView.Type;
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

    List<Message> findVisibleMessages(@Param("memberId") long memberId,
                                      @Param("conversationId") long conversationId);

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
