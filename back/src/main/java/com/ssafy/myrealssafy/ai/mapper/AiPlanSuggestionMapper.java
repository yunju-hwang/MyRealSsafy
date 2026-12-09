package com.ssafy.myrealssafy.ai.mapper;

import org.apache.ibatis.annotations.Insert;
import org.apache.ibatis.annotations.Mapper;
import org.apache.ibatis.annotations.Options;

@Mapper
public interface AiPlanSuggestionMapper {
    @Insert("""
            INSERT INTO ai_plan_suggestions
                (member_id, conversation_id, suggestion_type, trigger_type, proposed_plan, reason, sources, status)
            VALUES (#{memberId}, #{conversationId}, 'CREATE', 'USER', #{proposal}, #{reason}, #{sources}, 'PENDING')
            """)
    @Options(useGeneratedKeys = true, keyProperty = "suggestionId", keyColumn = "suggestion_id")
    int insert(PendingSuggestion row);

    final class PendingSuggestion {
        public final long memberId;
        public final Long conversationId;
        public final String proposal;
        public final String reason;
        public final String sources;
        public Long suggestionId;

        public PendingSuggestion(long memberId, Long conversationId, String proposal, String reason, String sources) {
            this.memberId = memberId;
            this.conversationId = conversationId;
            this.proposal = proposal;
            this.reason = reason;
            this.sources = sources;
        }
    }
}
