package com.ssafy.myrealssafy.ai.controller;

import com.ssafy.myrealssafy.ai.dto.AiConversationView.Create;
import com.ssafy.myrealssafy.ai.dto.AiConversationView.Detail;
import com.ssafy.myrealssafy.ai.dto.AiConversationView.Page;
import com.ssafy.myrealssafy.ai.dto.AiConversationView.Summary;
import com.ssafy.myrealssafy.ai.dto.AiConversationView.Type;
import com.ssafy.myrealssafy.ai.service.AiConversationService;
import com.ssafy.myrealssafy.ai.service.AiChatbotMessageService;
import com.ssafy.myrealssafy.ai.service.AiPlannerMessageService;
import com.ssafy.myrealssafy.ai.service.AiPlanSuggestionService;
import com.ssafy.myrealssafy.auth.service.LoginTokenService.AccessSession;
import com.ssafy.myrealssafy.global.api.ApiResponse;
import jakarta.validation.Valid;
import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.Min;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import jakarta.validation.constraints.Positive;
import org.springframework.http.CacheControl;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/v1/ai/conversations")
public class AiConversationController {
    private final AiConversationService conversations;

    private final AiPlannerMessageService messages;

    private final AiPlanSuggestionService suggestions;
    private final AiChatbotMessageService chatbot;

    public AiConversationController(AiConversationService conversations, AiPlannerMessageService messages,
            AiPlanSuggestionService suggestions, AiChatbotMessageService chatbot) {
        this.conversations = conversations;
        this.messages = messages;
        this.suggestions = suggestions;
        this.chatbot = chatbot;
    }

    @PostMapping
    public ResponseEntity<ApiResponse<Summary>> create(@AuthenticationPrincipal AccessSession session,
            @Valid @RequestBody Create request) {
        return ResponseEntity.status(HttpStatus.CREATED).cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("AI 대화 생성 완료", conversations.create(session.memberId(), request)));
    }

    @GetMapping
    public ResponseEntity<ApiResponse<Page>> list(@AuthenticationPrincipal AccessSession session,
            @RequestParam(name = "conversationType", required = false) Type type,
            @RequestParam(name = "page", defaultValue = "0") @Min(0) int page,
            @RequestParam(name = "size", defaultValue = "20") @Min(1) @Max(100) int size,
            @RequestParam(name = "sort", defaultValue = "updatedAt,desc") String sort) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("AI 대화 목록 조회 완료", conversations.list(session.memberId(), type, page, size, sort)));
    }

    @GetMapping("/{conversationId}")
    public ResponseEntity<ApiResponse<Detail>> detail(@AuthenticationPrincipal AccessSession session,
            @PathVariable("conversationId") @Positive long conversationId) {
        return ResponseEntity.ok().cacheControl(CacheControl.noStore())
                .body(ApiResponse.success("AI 대화 상세 조회 완료", conversations.detail(session.memberId(), conversationId)));
    }

    @DeleteMapping("/{conversationId}")
    public ResponseEntity<Void> delete(@AuthenticationPrincipal AccessSession session,
            @PathVariable("conversationId") @Positive long conversationId) {
        conversations.delete(session.memberId(), conversationId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/{conversationId}/messages")
    public ResponseEntity<ApiResponse<?>> send(
            @AuthenticationPrincipal AccessSession session, @PathVariable("conversationId") @Positive long conversationId,
            @Valid @RequestBody MessageRequest request) {
        if (request.suggestionId() != null) {
            return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success("AI 일정 수정 제안 완료",
                    suggestions.revise(session.memberId(), conversationId, request.suggestionId(), request.message())));
        }
        Object reply = conversations.findOwned(session.memberId(), conversationId).conversationType() == Type.CHATBOT
                ? chatbot.send(session.memberId(), conversationId, request.message(), Boolean.TRUE.equals(request.useDocuments()))
                : messages.send(session.memberId(), conversationId, request.message());
        return ResponseEntity.ok().cacheControl(CacheControl.noStore()).body(ApiResponse.success("AI 메시지 처리 완료", reply));
    }

    public record MessageRequest(@NotBlank @Size(max = 10000) String message, @Positive Long suggestionId, Boolean useDocuments) {}
}
