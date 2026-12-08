package com.ssafy.myrealssafy.ai.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.time.Instant;
import java.util.List;

public final class AiConversationView {
    private AiConversationView() {}

    public enum Type { CHATBOT, PLANNER }

    public record Create(@NotNull Type conversationType, @Size(max = 150) String title) {}

    public record Summary(long conversationId, Type conversationType, String title,
                          Instant createdAt, Instant updatedAt) {}

    public record Message(long messageId, String role, String content, Instant createdAt) {}

    public record Detail(long conversationId, Type conversationType, String title,
                         Instant createdAt, Instant updatedAt, List<Message> messages) {}

    public record Page(List<Summary> content, int page, int size, long totalElements,
                       long totalPages, boolean hasNext) {}
}
