-- ai_conversations에 conversation_type이 없는 기존 MySQL DB에 한 번만 적용한다.
-- 기존 대화가 있다면 플래너 대화라는 v1.1 전제와 맞는지 먼저 확인한다.
ALTER TABLE ai_conversations
    ADD COLUMN conversation_type VARCHAR(20) NOT NULL DEFAULT 'PLANNER' AFTER title,
    ADD CONSTRAINT ck_ai_conversations_type CHECK (conversation_type IN ('CHATBOT', 'PLANNER')),
    ADD INDEX ix_ai_conversations_member_type (member_id, conversation_type, updated_at);
