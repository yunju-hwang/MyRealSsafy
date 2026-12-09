package com.ssafy.myrealssafy.ai.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;
import tools.jackson.databind.JsonNode;

public final class AiConversationView {
    private AiConversationView() {}

    public enum Type { CHATBOT, PLANNER }

    public record Create(@NotNull Type conversationType, @Size(max = 150) String title) {}

    public record Summary(long conversationId, Type conversationType, String title,
                          Instant createdAt, Instant updatedAt) {}

    public record Message(long messageId, String role, String content, Instant createdAt) {}

    public record HistoryMessage(long messageId, String role, String content, Instant createdAt,
                                 JsonNode recommendedAttractions, JsonNode sources, JsonNode weatherEvidence, JsonNode actions) {}

    public record Detail(long conversationId, Type conversationType, String title,
                         Instant createdAt, Instant updatedAt, List<HistoryMessage> messages) {}

    public record Page(List<Summary> content, int page, int size, long totalElements,
                       long totalPages, boolean hasNext) {}
}
