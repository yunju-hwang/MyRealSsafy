-- TRIPBIT / ERDCloud MySQL DDL import
-- Source: docs/database/schema.sql (42 tables)
-- Diagram input only. Paste into ERDCloud Import > MySQL SQL/DDL.
-- No data rows, database selection, DROP or ALTER statements are included.
-- Column definitions, PK, UNIQUE and FK relationships are retained.
-- CHECK constraints and ordinary secondary indexes are omitted for diagram import.
-- Actual database initialization must use schema.sql, not this diagram file.

-- 회원
CREATE TABLE members (
    member_id BIGINT AUTO_INCREMENT NOT NULL,
    login_id VARCHAR(50) UNIQUE,
    password_hash VARCHAR(255),
    email VARCHAR(255) NOT NULL UNIQUE,
    nickname VARCHAR(30) NOT NULL UNIQUE,
    profile_image_url VARCHAR(500),
    role VARCHAR(20) NOT NULL DEFAULT 'USER',
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    email_verified BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted_at DATETIME,
    PRIMARY KEY (member_id)
) COMMENT='회원';

-- 소셜 계정
CREATE TABLE social_accounts (
    social_account_id BIGINT AUTO_INCREMENT NOT NULL,
    member_id BIGINT NOT NULL,
    provider VARCHAR(20) NOT NULL,
    provider_user_id VARCHAR(255) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (social_account_id),
    CONSTRAINT uq_social_accounts_1 UNIQUE (provider,provider_user_id),
    CONSTRAINT uq_social_accounts_2 UNIQUE (member_id,provider),
    CONSTRAINT fk_social_accounts_3 FOREIGN KEY (member_id) REFERENCES members (member_id) ON DELETE CASCADE
) COMMENT='소셜 계정';

-- 여행 취향
CREATE TABLE member_preferences (
    preference_id BIGINT AUTO_INCREMENT NOT NULL,
    member_id BIGINT NOT NULL,
    preference_type VARCHAR(30) NOT NULL,
    preference_value VARCHAR(100) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (preference_id),
    CONSTRAINT uq_member_preferences_1 UNIQUE (member_id,preference_type,preference_value),
    CONSTRAINT fk_member_preferences_2 FOREIGN KEY (member_id) REFERENCES members (member_id) ON DELETE CASCADE
) COMMENT='여행 취향';

-- 지역
CREATE TABLE regions (
    region_id BIGINT AUTO_INCREMENT NOT NULL,
    parent_region_id BIGINT,
    region_code VARCHAR(30) NOT NULL UNIQUE,
    region_name VARCHAR(100) NOT NULL,
    region_level INT NOT NULL,
    PRIMARY KEY (region_id),
    CONSTRAINT fk_regions_2 FOREIGN KEY (parent_region_id) REFERENCES regions (region_id) ON DELETE RESTRICT
) COMMENT='지역';

-- 관광지 유형
CREATE TABLE attraction_types (
    type_id INT NOT NULL,
    type_name VARCHAR(50) NOT NULL UNIQUE,
    description VARCHAR(255),
    PRIMARY KEY (type_id)
) COMMENT='관광지 유형';

-- 관광지
CREATE TABLE attractions (
    attraction_id BIGINT AUTO_INCREMENT NOT NULL,
    content_id BIGINT NOT NULL UNIQUE,
    region_id BIGINT NOT NULL,
    type_id INT NOT NULL,
    title VARCHAR(255) NOT NULL,
    address VARCHAR(500),
    detail_address VARCHAR(255),
    latitude DECIMAL(10,7) NOT NULL,
    longitude DECIMAL(10,7) NOT NULL,
    description TEXT,
    telephone VARCHAR(50),
    homepage_url VARCHAR(1000),
    indoor_type VARCHAR(20) NOT NULL DEFAULT 'UNKNOWN',
    source_updated_at DATETIME,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (attraction_id),
    CONSTRAINT fk_attractions_7 FOREIGN KEY (region_id) REFERENCES regions (region_id),
    CONSTRAINT fk_attractions_8 FOREIGN KEY (type_id) REFERENCES attraction_types (type_id)
) COMMENT='관광지';

-- 중심 관광지 순위
CREATE TABLE attraction_hub_rankings (
    base_ym CHAR(6) NOT NULL,
    area_code CHAR(2) NOT NULL,
    district_code CHAR(5) NOT NULL,
    hub_code VARCHAR(64) NOT NULL,
    hub_name VARCHAR(255) NOT NULL,
    hub_rank SMALLINT UNSIGNED NOT NULL,
    latitude DECIMAL(10,7) NOT NULL,
    longitude DECIMAL(10,7) NOT NULL,
    attraction_id BIGINT,
    fetched_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (base_ym, district_code, hub_code),
    CONSTRAINT fk_hub_rank_attraction FOREIGN KEY (attraction_id) REFERENCES attractions (attraction_id) ON DELETE SET NULL
) COMMENT='중심 관광지 순위';

-- 지역 대표 명소
CREATE TABLE attraction_regional_highlights (
    region_code VARCHAR(30) NOT NULL,
    content_id BIGINT NOT NULL,
    display_order INT NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (region_code, content_id)
) COMMENT='지역 대표 명소';

-- 관광지 이미지
CREATE TABLE attraction_images (
    image_id BIGINT AUTO_INCREMENT NOT NULL,
    attraction_id BIGINT NOT NULL,
    image_url VARCHAR(1000) NOT NULL,
    is_thumbnail BOOLEAN NOT NULL DEFAULT FALSE,
    display_order INT NOT NULL DEFAULT 0,
    PRIMARY KEY (image_id),
    CONSTRAINT fk_attraction_images_2 FOREIGN KEY (attraction_id) REFERENCES attractions (attraction_id) ON DELETE CASCADE
) COMMENT='관광지 이미지';

-- 관광지 북마크
CREATE TABLE bookmarks (
    bookmark_id BIGINT AUTO_INCREMENT NOT NULL,
    member_id BIGINT NOT NULL,
    attraction_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (bookmark_id),
    CONSTRAINT uq_bookmarks_1 UNIQUE (member_id,attraction_id),
    CONSTRAINT fk_bookmarks_2 FOREIGN KEY (member_id) REFERENCES members (member_id) ON DELETE CASCADE,
    CONSTRAINT fk_bookmarks_3 FOREIGN KEY (attraction_id) REFERENCES attractions (attraction_id) ON DELETE CASCADE
) COMMENT='관광지 북마크';

-- 여행 계획
CREATE TABLE travel_plans (
    plan_id BIGINT AUTO_INCREMENT NOT NULL,
    member_id BIGINT NOT NULL,
    region_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    description TEXT,
    start_date DATE NOT NULL,
    end_date DATE NOT NULL,
    traveler_count INT NOT NULL DEFAULT 1,
    budget DECIMAL(15,2),
    transport_type VARCHAR(30) NOT NULL DEFAULT 'CAR',
    status VARCHAR(20) NOT NULL DEFAULT 'DRAFT',
    is_public BOOLEAN NOT NULL DEFAULT FALSE,
    version INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted_at DATETIME,
    PRIMARY KEY (plan_id),
    CONSTRAINT uq_travel_plans_1 UNIQUE (plan_id,member_id),
    CONSTRAINT fk_travel_plans_9 FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT fk_travel_plans_region FOREIGN KEY (region_id) REFERENCES regions (region_id)
) COMMENT='여행 계획';

-- 여행 날짜
CREATE TABLE travel_days (
    day_id BIGINT AUTO_INCREMENT NOT NULL,
    plan_id BIGINT NOT NULL,
    travel_date DATE NOT NULL,
    day_number INT NOT NULL,
    memo TEXT,
    PRIMARY KEY (day_id),
    CONSTRAINT uq_travel_days_1 UNIQUE (plan_id,day_number),
    CONSTRAINT uq_travel_days_2 UNIQUE (plan_id,travel_date),
    CONSTRAINT fk_travel_days_4 FOREIGN KEY (plan_id) REFERENCES travel_plans (plan_id) ON DELETE CASCADE
) COMMENT='여행 날짜';

-- 여행 일정 항목
CREATE TABLE travel_plan_items (
    item_id BIGINT AUTO_INCREMENT NOT NULL,
    day_id BIGINT NOT NULL,
    attraction_id BIGINT NOT NULL,
    visit_order INT NOT NULL,
    start_time TIME,
    end_time TIME,
    stay_minutes INT,
    estimated_cost DECIMAL(15,2),
    memo TEXT,
    status VARCHAR(20) NOT NULL DEFAULT 'PLANNED',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (item_id),
    CONSTRAINT uq_travel_plan_items_1 UNIQUE (day_id,visit_order),
    CONSTRAINT fk_travel_plan_items_7 FOREIGN KEY (day_id) REFERENCES travel_days (day_id) ON DELETE CASCADE,
    CONSTRAINT fk_travel_plan_items_8 FOREIGN KEY (attraction_id) REFERENCES attractions (attraction_id)
) COMMENT='여행 일정 항목';

-- 여행 경비
CREATE TABLE travel_expenses (
    expense_id BIGINT AUTO_INCREMENT NOT NULL,
    plan_id BIGINT NOT NULL,
    item_id BIGINT,
    category VARCHAR(30) NOT NULL,
    title VARCHAR(100) NOT NULL,
    estimated_amount DECIMAL(15,2),
    actual_amount DECIMAL(15,2),
    expense_date DATE,
    memo VARCHAR(500),
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (expense_id),
    CONSTRAINT fk_travel_expenses_3 FOREIGN KEY (plan_id) REFERENCES travel_plans (plan_id) ON DELETE CASCADE,
    CONSTRAINT fk_travel_expenses_4 FOREIGN KEY (item_id) REFERENCES travel_plan_items (item_id) ON DELETE SET NULL
) COMMENT='여행 경비';

-- AI 대화
CREATE TABLE ai_conversations (
    conversation_id BIGINT AUTO_INCREMENT NOT NULL,
    member_id BIGINT NOT NULL,
    title VARCHAR(150),
    conversation_type VARCHAR(20) NOT NULL DEFAULT 'PLANNER',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (conversation_id),
    CONSTRAINT uq_ai_conversations_1 UNIQUE (conversation_id,member_id),
    CONSTRAINT fk_ai_conversations_3 FOREIGN KEY (member_id) REFERENCES members (member_id)
) COMMENT='AI 대화';

-- AI 메시지
CREATE TABLE ai_messages (
    message_id BIGINT AUTO_INCREMENT NOT NULL,
    conversation_id BIGINT NOT NULL,
    role VARCHAR(20) NOT NULL,
    content LONGTEXT NOT NULL,
    sources JSON,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (message_id),
    CONSTRAINT fk_ai_messages_3 FOREIGN KEY (conversation_id) REFERENCES ai_conversations (conversation_id) ON DELETE CASCADE
) COMMENT='AI 메시지';

-- AI 일정 제안
CREATE TABLE ai_plan_suggestions (
    suggestion_id BIGINT AUTO_INCREMENT NOT NULL,
    conversation_id BIGINT,
    member_id BIGINT NOT NULL,
    plan_id BIGINT,
    base_version INT,
    suggestion_type VARCHAR(30) NOT NULL,
    trigger_type VARCHAR(30) NOT NULL DEFAULT 'USER',
    proposed_plan JSON NOT NULL,
    reason TEXT,
    sources JSON,
    status VARCHAR(20) NOT NULL DEFAULT 'PENDING',
    deduplication_key VARCHAR(255) UNIQUE,
    expires_at DATETIME,
    approved_at DATETIME,
    rejected_at DATETIME,
    applied_version INT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (suggestion_id),
    CONSTRAINT fk_ai_plan_suggestions_10 FOREIGN KEY (conversation_id,member_id) REFERENCES ai_conversations (conversation_id,member_id),
    CONSTRAINT fk_ai_plan_suggestions_11 FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT fk_ai_plan_suggestions_12 FOREIGN KEY (plan_id,member_id) REFERENCES travel_plans (plan_id,member_id)
) COMMENT='AI 일정 제안';

-- 관광지 방문 인증
CREATE TABLE visit_records (
    visit_id BIGINT AUTO_INCREMENT NOT NULL,
    member_id BIGINT NOT NULL,
    attraction_id BIGINT NOT NULL,
    item_id BIGINT,
    distance_meters DECIMAL(10,2) NOT NULL,
    accuracy_meters DECIMAL(10,2) NOT NULL,
    request_key VARCHAR(100) NOT NULL,
    request_hash CHAR(64),
    response_snapshot JSON,
    visited_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (visit_id),
    CONSTRAINT uq_visit_records_1 UNIQUE (member_id,request_key),
    CONSTRAINT uq_visit_records_2 UNIQUE (visit_id,member_id,attraction_id),
    CONSTRAINT fk_visit_records_7 FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT fk_visit_records_8 FOREIGN KEY (attraction_id) REFERENCES attractions (attraction_id),
    CONSTRAINT fk_visit_records_9 FOREIGN KEY (item_id) REFERENCES travel_plan_items (item_id) ON DELETE SET NULL
) COMMENT='관광지 방문 인증';

-- 수집 오브젝트 정의
CREATE TABLE island_objects (
    object_id BIGINT AUTO_INCREMENT NOT NULL,
    object_code VARCHAR(50) NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    description TEXT,
    category VARCHAR(30) NOT NULL,
    rarity VARCHAR(20) NOT NULL DEFAULT 'COMMON',
    image_url VARCHAR(500) NOT NULL,
    thumbnail_url VARCHAR(500),
    width INT NOT NULL DEFAULT 1,
    height INT NOT NULL DEFAULT 1,
    is_rotatable BOOLEAN NOT NULL DEFAULT FALSE,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (object_id)
) COMMENT='수집 오브젝트 정의';

-- 회원 수집품 보관함
CREATE TABLE member_objects (
    member_object_id BIGINT AUTO_INCREMENT NOT NULL,
    member_id BIGINT NOT NULL,
    object_id BIGINT NOT NULL,
    acquired_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (member_object_id),
    CONSTRAINT uq_member_objects_1 UNIQUE (member_object_id,member_id),
    CONSTRAINT uq_member_objects_2 UNIQUE (member_object_id,member_id,object_id),
    CONSTRAINT fk_member_objects_4 FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT fk_member_objects_5 FOREIGN KEY (object_id) REFERENCES island_objects (object_id)
) COMMENT='회원 수집품 보관함';

-- 관광지 보상 규칙
CREATE TABLE attraction_rewards (
    reward_id BIGINT AUTO_INCREMENT NOT NULL,
    attraction_id BIGINT,
    type_id INT,
    object_id BIGINT NOT NULL,
    condition_type VARCHAR(30) NOT NULL DEFAULT 'FIRST_VISIT',
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (reward_id),
    CONSTRAINT uq_attraction_rewards_1 UNIQUE (attraction_id,condition_type),
    CONSTRAINT uq_attraction_rewards_2 UNIQUE (type_id,condition_type),
    CONSTRAINT uq_attraction_rewards_3 UNIQUE (reward_id,object_id),
    CONSTRAINT fk_attraction_rewards_6 FOREIGN KEY (attraction_id) REFERENCES attractions (attraction_id),
    CONSTRAINT fk_attraction_rewards_7 FOREIGN KEY (type_id) REFERENCES attraction_types (type_id),
    CONSTRAINT fk_attraction_rewards_8 FOREIGN KEY (object_id) REFERENCES island_objects (object_id)
) COMMENT='관광지 보상 규칙';

-- 보상 지급 이력
CREATE TABLE reward_histories (
    reward_history_id BIGINT AUTO_INCREMENT NOT NULL,
    member_id BIGINT NOT NULL,
    attraction_id BIGINT NOT NULL,
    reward_id BIGINT NOT NULL,
    visit_id BIGINT NOT NULL,
    object_id BIGINT NOT NULL,
    member_object_id BIGINT NOT NULL UNIQUE,
    idempotency_key VARCHAR(150) NOT NULL UNIQUE,
    rewarded_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (reward_history_id),
    CONSTRAINT uq_reward_histories_1 UNIQUE (member_id,attraction_id),
    CONSTRAINT uq_reward_histories_2 UNIQUE (visit_id),
    CONSTRAINT fk_reward_histories_4 FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT fk_reward_histories_5 FOREIGN KEY (attraction_id) REFERENCES attractions (attraction_id),
    CONSTRAINT fk_reward_histories_6 FOREIGN KEY (visit_id,member_id,attraction_id) REFERENCES visit_records (visit_id,member_id,attraction_id),
    CONSTRAINT fk_reward_histories_7 FOREIGN KEY (reward_id,object_id) REFERENCES attraction_rewards (reward_id,object_id),
    CONSTRAINT fk_reward_histories_8 FOREIGN KEY (member_object_id,member_id,object_id) REFERENCES member_objects (member_object_id,member_id,object_id)
) COMMENT='보상 지급 이력';

-- 기존 여행섬
CREATE TABLE islands (
    island_id BIGINT AUTO_INCREMENT NOT NULL,
    member_id BIGINT NOT NULL UNIQUE,
    name VARCHAR(100) NOT NULL,
    description VARCHAR(500),
    grid_width INT NOT NULL DEFAULT 10,
    grid_height INT NOT NULL DEFAULT 10,
    theme VARCHAR(30) NOT NULL DEFAULT 'DEFAULT',
    is_public BOOLEAN NOT NULL DEFAULT FALSE,
    version INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (island_id),
    CONSTRAINT uq_islands_1 UNIQUE (island_id,member_id),
    CONSTRAINT fk_islands_5 FOREIGN KEY (member_id) REFERENCES members (member_id)
) COMMENT='기존 여행섬';

-- 기존 여행섬 배치
CREATE TABLE island_placements (
    placement_id BIGINT AUTO_INCREMENT NOT NULL,
    island_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,
    member_object_id BIGINT NOT NULL UNIQUE,
    position_x INT NOT NULL,
    position_y INT NOT NULL,
    rotation INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (placement_id),
    CONSTRAINT fk_island_placements_5 FOREIGN KEY (island_id,member_id) REFERENCES islands (island_id,member_id) ON DELETE CASCADE,
    CONSTRAINT fk_island_placements_6 FOREIGN KEY (member_object_id,member_id) REFERENCES member_objects (member_object_id,member_id)
) COMMENT='기존 여행섬 배치';

-- 기존 여행섬 좋아요
CREATE TABLE island_likes (
    island_like_id BIGINT AUTO_INCREMENT NOT NULL,
    island_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (island_like_id),
    CONSTRAINT uq_island_likes_1 UNIQUE (island_id,member_id),
    CONSTRAINT fk_island_likes_2 FOREIGN KEY (island_id) REFERENCES islands (island_id) ON DELETE CASCADE,
    CONSTRAINT fk_island_likes_3 FOREIGN KEY (member_id) REFERENCES members (member_id) ON DELETE CASCADE
) COMMENT='기존 여행섬 좋아요';

-- 여행 일기
CREATE TABLE travel_records (
    record_id BIGINT AUTO_INCREMENT NOT NULL,
    visit_id BIGINT UNIQUE,
    member_id BIGINT NOT NULL,
    title VARCHAR(150) NOT NULL,
    content TEXT,
    content_format VARCHAR(10) NOT NULL DEFAULT 'PLAIN_TEXT',
    is_public BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted_at DATETIME,
    PRIMARY KEY (record_id),
    CONSTRAINT fk_travel_records_1 FOREIGN KEY (visit_id) REFERENCES visit_records (visit_id),
    CONSTRAINT fk_travel_records_member FOREIGN KEY (member_id) REFERENCES members (member_id)
) COMMENT='여행 일기';

-- 여행 일기 사진
CREATE TABLE travel_photos (
    photo_id BIGINT AUTO_INCREMENT NOT NULL,
    record_id BIGINT NOT NULL,
    image_url VARCHAR(500) NOT NULL,
    caption VARCHAR(255),
    display_order INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (photo_id),
    CONSTRAINT fk_travel_photos_2 FOREIGN KEY (record_id) REFERENCES travel_records (record_id) ON DELETE CASCADE
) COMMENT='여행 일기 사진';

-- 핫플레이스
CREATE TABLE hot_places (
    hot_place_id BIGINT AUTO_INCREMENT NOT NULL,
    member_id BIGINT NOT NULL,
    attraction_id BIGINT,
    title VARCHAR(150) NOT NULL,
    category VARCHAR(50),
    address VARCHAR(500),
    latitude DECIMAL(10,7) NOT NULL,
    longitude DECIMAL(10,7) NOT NULL,
    description TEXT,
    image_url VARCHAR(500),
    visited_date DATE,
    is_public BOOLEAN NOT NULL DEFAULT TRUE,
    is_hidden BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (hot_place_id),
    CONSTRAINT fk_hot_places_3 FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT fk_hot_places_4 FOREIGN KEY (attraction_id) REFERENCES attractions (attraction_id) ON DELETE SET NULL
) COMMENT='핫플레이스';

-- 커뮤니티 게시글
CREATE TABLE posts (
    post_id BIGINT AUTO_INCREMENT NOT NULL,
    member_id BIGINT NOT NULL,
    plan_id BIGINT,
    island_id BIGINT,
    board_type VARCHAR(30) NOT NULL,
    title VARCHAR(200) NOT NULL,
    content LONGTEXT NOT NULL,
    view_count BIGINT NOT NULL DEFAULT 0,
    status VARCHAR(20) NOT NULL DEFAULT 'ACTIVE',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted_at DATETIME,
    PRIMARY KEY (post_id),
    CONSTRAINT fk_posts_6 FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT fk_posts_7 FOREIGN KEY (plan_id) REFERENCES travel_plans (plan_id) ON DELETE SET NULL,
    CONSTRAINT fk_posts_8 FOREIGN KEY (island_id) REFERENCES islands (island_id) ON DELETE SET NULL
) COMMENT='커뮤니티 게시글';

-- 게시글 댓글
CREATE TABLE comments (
    comment_id BIGINT AUTO_INCREMENT NOT NULL,
    post_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,
    parent_comment_id BIGINT,
    content TEXT NOT NULL,
    is_accepted BOOLEAN NOT NULL DEFAULT FALSE,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    deleted_at DATETIME,
    PRIMARY KEY (comment_id),
    CONSTRAINT uq_comments_1 UNIQUE (comment_id,post_id),
    CONSTRAINT fk_comments_3 FOREIGN KEY (post_id) REFERENCES posts (post_id) ON DELETE CASCADE,
    CONSTRAINT fk_comments_4 FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT fk_comments_5 FOREIGN KEY (parent_comment_id,post_id) REFERENCES comments (comment_id,post_id)
) COMMENT='게시글 댓글';

-- 게시글 좋아요
CREATE TABLE post_likes (
    post_like_id BIGINT AUTO_INCREMENT NOT NULL,
    post_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (post_like_id),
    CONSTRAINT uq_post_likes_1 UNIQUE (post_id,member_id),
    CONSTRAINT fk_post_likes_2 FOREIGN KEY (post_id) REFERENCES posts (post_id) ON DELETE CASCADE,
    CONSTRAINT fk_post_likes_3 FOREIGN KEY (member_id) REFERENCES members (member_id) ON DELETE CASCADE
) COMMENT='게시글 좋아요';

-- 게시글 첨부
CREATE TABLE post_attachments (
    attachment_id BIGINT AUTO_INCREMENT NOT NULL,
    post_id BIGINT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_url VARCHAR(500) NOT NULL,
    file_size BIGINT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (attachment_id),
    CONSTRAINT fk_post_attachments_2 FOREIGN KEY (post_id) REFERENCES posts (post_id) ON DELETE CASCADE
) COMMENT='게시글 첨부';

-- 공지사항
CREATE TABLE notices (
    notice_id BIGINT AUTO_INCREMENT NOT NULL,
    member_id BIGINT NOT NULL,
    title VARCHAR(200) NOT NULL,
    content LONGTEXT NOT NULL,
    is_pinned BOOLEAN NOT NULL DEFAULT FALSE,
    view_count BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (notice_id),
    CONSTRAINT fk_notices_2 FOREIGN KEY (member_id) REFERENCES members (member_id)
) COMMENT='공지사항';

-- 회원 알림
CREATE TABLE notifications (
    notification_id BIGINT AUTO_INCREMENT NOT NULL,
    member_id BIGINT NOT NULL,
    suggestion_id BIGINT,
    reward_history_id BIGINT,
    notification_type VARCHAR(30) NOT NULL,
    title VARCHAR(150) NOT NULL,
    content VARCHAR(1000),
    target_url VARCHAR(500),
    is_read BOOLEAN NOT NULL DEFAULT FALSE,
    read_at DATETIME,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (notification_id),
    CONSTRAINT fk_notifications_3 FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT fk_notifications_4 FOREIGN KEY (suggestion_id) REFERENCES ai_plan_suggestions (suggestion_id) ON DELETE SET NULL,
    CONSTRAINT fk_notifications_5 FOREIGN KEY (reward_history_id) REFERENCES reward_histories (reward_history_id) ON DELETE SET NULL
) COMMENT='회원 알림';

-- 관광 소식
CREATE TABLE tourism_news (
    news_id BIGINT AUTO_INCREMENT NOT NULL,
    region_id BIGINT,
    title VARCHAR(500) NOT NULL,
    summary TEXT,
    source_name VARCHAR(100),
    source_url VARCHAR(1000) NOT NULL,
    source_url_hash CHAR(64) NOT NULL UNIQUE,
    thumbnail_url VARCHAR(1000),
    published_at DATETIME,
    collected_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (news_id),
    CONSTRAINT fk_tourism_news_2 FOREIGN KEY (region_id) REFERENCES regions (region_id) ON DELETE SET NULL
) COMMENT='관광 소식';

-- AI 참고문서
CREATE TABLE rag_documents (
    document_id BIGINT NOT NULL AUTO_INCREMENT,
    title VARCHAR(150) NOT NULL,
    chunk_count INT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (document_id)
) COMMENT='AI 참고문서';

-- AI 문서 청크·임베딩
CREATE TABLE rag_chunks (
    document_id BIGINT NOT NULL,
    chunk_number INT NOT NULL,
    content TEXT NOT NULL,
    embedding JSON NOT NULL,
    embedding_model VARCHAR(100) NOT NULL,
    PRIMARY KEY (document_id, chunk_number),
    CONSTRAINT fk_rag_chunk_document FOREIGN KEY (document_id) REFERENCES rag_documents (document_id) ON DELETE CASCADE
) COMMENT='AI 문서 청크·임베딩';

-- 지역 도착 수집품 규칙
CREATE TABLE region_arrival_rewards (
    region_code VARCHAR(2) NOT NULL,
    region_name VARCHAR(100) NOT NULL,
    object_id BIGINT NOT NULL,
    FOREIGN KEY (object_id) REFERENCES island_objects (object_id),
    PRIMARY KEY (region_code)
) COMMENT='지역 도착 수집품 규칙';

-- 지역 수집품 지급 이력
CREATE TABLE region_arrival_claims (
    member_id BIGINT NOT NULL,
    region_code VARCHAR(2) NOT NULL,
    member_object_id BIGINT NOT NULL UNIQUE,
    PRIMARY KEY (member_id, region_code),
    FOREIGN KEY (region_code) REFERENCES region_arrival_rewards (region_code),
    FOREIGN KEY (member_object_id, member_id) REFERENCES member_objects (member_object_id, member_id)
) COMMENT='지역 수집품 지급 이력';

-- 여행 일정 공유 링크
CREATE TABLE plan_share_links (
    share_id BIGINT NOT NULL AUTO_INCREMENT,
    plan_id BIGINT NOT NULL,
    token_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    access_role VARCHAR(6) NOT NULL,
    expires_at DATETIME NOT NULL,
    FOREIGN KEY (plan_id) REFERENCES travel_plans (plan_id) ON DELETE CASCADE,
    PRIMARY KEY (share_id)
) COMMENT='여행 일정 공유 링크';

-- 공유 일정 참여자
CREATE TABLE plan_share_members (
    share_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,
    PRIMARY KEY (share_id, member_id),
    FOREIGN KEY (share_id) REFERENCES plan_share_links (share_id) ON DELETE CASCADE,
    FOREIGN KEY (member_id) REFERENCES members (member_id) ON DELETE CASCADE
) COMMENT='공유 일정 참여자';

-- 지역 수집품 안내 이력
CREATE TABLE region_arrival_alerts (
    member_id BIGINT NOT NULL,
    region_code VARCHAR(2) NOT NULL,
    PRIMARY KEY (member_id, region_code),
    FOREIGN KEY (member_id) REFERENCES members (member_id) ON DELETE CASCADE,
    FOREIGN KEY (region_code) REFERENCES region_arrival_rewards (region_code)
) COMMENT='지역 수집품 안내 이력';
