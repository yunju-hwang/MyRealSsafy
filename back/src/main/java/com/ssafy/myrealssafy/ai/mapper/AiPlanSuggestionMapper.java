package com.ssafy.myrealssafy.ai.mapper;

import java.time.Instant;
import java.util.List;
import org.apache.ibatis.annotations.Param;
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

    long countOwned(@Param("memberId") long memberId, @Param("filter") Filter filter);

    List<Summary> listOwned(@Param("memberId") long memberId, @Param("filter") Filter filter,
            @Param("descending") boolean descending, @Param("size") int size, @Param("offset") long offset);

    DetailRow findOwned(@Param("memberId") long memberId, @Param("suggestionId") long suggestionId);

    DecisionRow lockOwned(@Param("memberId") long memberId, @Param("suggestionId") long suggestionId);

    DecisionRow findRevisionSource(@Param("memberId") long memberId, @Param("conversationId") long conversationId,
                                   @Param("suggestionId") long suggestionId, @Param("lock") boolean lock);

    int approve(@Param("memberId") long memberId, @Param("suggestionId") long suggestionId,
                @Param("planId") long planId, @Param("version") int version, @Param("at") Instant at);

    int reject(@Param("memberId") long memberId, @Param("suggestionId") long suggestionId, @Param("at") Instant at);

    record DecisionRow(Long planId, Integer baseVersion, String suggestionType, String status,
                       boolean expired, String proposedPlan) {}

    enum Status { PENDING, APPROVED, REJECTED, EXPIRED }
    enum TriggerType { USER, SCHEDULER }
    enum SuggestionType { CREATE, MODIFY, WEATHER_CHANGE, ROUTE_CHANGE }

    record Filter(Long planId, Status status, TriggerType triggerType, SuggestionType suggestionType) {}

    record Summary(long suggestionId, Long planId, String suggestionType, String triggerType,
                   String status, String reason, Instant createdAt, Instant expiresAt) {}

    record DetailRow(long suggestionId, Long planId, String suggestionType, String triggerType,
                     String status, String reason, Instant createdAt, Instant expiresAt, Integer baseVersion,
                     boolean applicable, String proposedPlan, String sources) {}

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
