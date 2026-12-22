-- MY REAL SSAFY / ERD v2.0 / 42 tables (migrations 001-012 included)
-- MySQL 8.0.16+; fresh database only. No destructive DROP statements.
-- Refresh tokens: Redis, not MySQL.
CREATE DATABASE IF NOT EXISTS myrealssafy CHARACTER SET utf8mb4 COLLATE utf8mb4_0900_ai_ci;
USE myrealssafy;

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
    PRIMARY KEY (member_id),
    CONSTRAINT ck_members_1 CHECK (role IN ('USER','ADMIN')),
    CONSTRAINT ck_members_2 CHECK (status IN ('ACTIVE','SUSPENDED','WITHDRAWN')),
    CONSTRAINT ck_members_3 CHECK ((login_id IS NULL) = (password_hash IS NULL))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE member_preferences (
    preference_id BIGINT AUTO_INCREMENT NOT NULL,
    member_id BIGINT NOT NULL,
    preference_type VARCHAR(30) NOT NULL,
    preference_value VARCHAR(100) NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (preference_id),
    CONSTRAINT uq_member_preferences_1 UNIQUE (member_id,preference_type,preference_value),
    CONSTRAINT fk_member_preferences_2 FOREIGN KEY (member_id) REFERENCES members (member_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE regions (
    region_id BIGINT AUTO_INCREMENT NOT NULL,
    parent_region_id BIGINT,
    region_code VARCHAR(30) NOT NULL UNIQUE,
    region_name VARCHAR(100) NOT NULL,
    region_level INT NOT NULL,
    PRIMARY KEY (region_id),
    CONSTRAINT ck_regions_1 CHECK (region_level >= 1),
    CONSTRAINT fk_regions_2 FOREIGN KEY (parent_region_id) REFERENCES regions (region_id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE attraction_types (
    type_id INT NOT NULL,
    type_name VARCHAR(50) NOT NULL UNIQUE,
    description VARCHAR(255),
    PRIMARY KEY (type_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    CONSTRAINT ck_attractions_1 CHECK (latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_attractions_2 CHECK (longitude BETWEEN -180 AND 180),
    CONSTRAINT ck_attractions_3 CHECK (indoor_type IN ('INDOOR','OUTDOOR','MIXED','UNKNOWN')),
    KEY ix_attractions_4 (region_id,type_id),
    KEY ix_attractions_5 (title),
    KEY ix_attractions_6 (latitude,longitude),
    CONSTRAINT fk_attractions_7 FOREIGN KEY (region_id) REFERENCES regions (region_id),
    CONSTRAINT fk_attractions_8 FOREIGN KEY (type_id) REFERENCES attraction_types (type_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    KEY ix_hub_rank_area_month (area_code, base_ym, attraction_id, hub_rank),
    KEY ix_hub_rank_attraction (attraction_id),
    CONSTRAINT fk_hub_rank_attraction FOREIGN KEY (attraction_id) REFERENCES attractions (attraction_id) ON DELETE SET NULL,
    CONSTRAINT ck_hub_rank_positive CHECK (hub_rank BETWEEN 1 AND 100)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE attraction_regional_highlights (
    region_code VARCHAR(30) NOT NULL,
    content_id BIGINT NOT NULL,
    display_order INT NOT NULL,
    is_active BOOLEAN NOT NULL DEFAULT TRUE,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (region_code, content_id),
    CONSTRAINT ck_regional_highlight_display_order CHECK (display_order > 0)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE attraction_images (
    image_id BIGINT AUTO_INCREMENT NOT NULL,
    attraction_id BIGINT NOT NULL,
    image_url VARCHAR(1000) NOT NULL,
    is_thumbnail BOOLEAN NOT NULL DEFAULT FALSE,
    display_order INT NOT NULL DEFAULT 0,
    PRIMARY KEY (image_id),
    CONSTRAINT ck_attraction_images_1 CHECK (display_order >= 0),
    CONSTRAINT fk_attraction_images_2 FOREIGN KEY (attraction_id) REFERENCES attractions (attraction_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE bookmarks (
    bookmark_id BIGINT AUTO_INCREMENT NOT NULL,
    member_id BIGINT NOT NULL,
    attraction_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (bookmark_id),
    CONSTRAINT uq_bookmarks_1 UNIQUE (member_id,attraction_id),
    CONSTRAINT fk_bookmarks_2 FOREIGN KEY (member_id) REFERENCES members (member_id) ON DELETE CASCADE,
    CONSTRAINT fk_bookmarks_3 FOREIGN KEY (attraction_id) REFERENCES attractions (attraction_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    CONSTRAINT ck_travel_plans_2 CHECK (start_date <= end_date),
    CONSTRAINT ck_travel_plans_3 CHECK (traveler_count > 0),
    CONSTRAINT ck_travel_plans_4 CHECK (budget >= 0),
    CONSTRAINT ck_travel_plans_5 CHECK (version >= 0),
    CONSTRAINT ck_travel_plans_6 CHECK (status IN ('DRAFT','CONFIRMED','IN_PROGRESS','COMPLETED','CANCELLED')),
    KEY ix_travel_plans_7 (member_id,start_date),
    KEY ix_travel_plans_8 (status,start_date,end_date),
    CONSTRAINT fk_travel_plans_9 FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT fk_travel_plans_region FOREIGN KEY (region_id) REFERENCES regions (region_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE travel_days (
    day_id BIGINT AUTO_INCREMENT NOT NULL,
    plan_id BIGINT NOT NULL,
    travel_date DATE NOT NULL,
    day_number INT NOT NULL,
    memo TEXT,
    PRIMARY KEY (day_id),
    CONSTRAINT uq_travel_days_1 UNIQUE (plan_id,day_number),
    CONSTRAINT uq_travel_days_2 UNIQUE (plan_id,travel_date),
    CONSTRAINT ck_travel_days_3 CHECK (day_number > 0),
    CONSTRAINT fk_travel_days_4 FOREIGN KEY (plan_id) REFERENCES travel_plans (plan_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    CONSTRAINT ck_travel_plan_items_2 CHECK (visit_order > 0),
    CONSTRAINT ck_travel_plan_items_3 CHECK (stay_minutes > 0),
    CONSTRAINT ck_travel_plan_items_4 CHECK (estimated_cost >= 0),
    CONSTRAINT ck_travel_plan_items_5 CHECK (start_time <= end_time),
    CONSTRAINT ck_travel_plan_items_6 CHECK (status IN ('PLANNED','VISITED','SKIPPED')),
    CONSTRAINT fk_travel_plan_items_7 FOREIGN KEY (day_id) REFERENCES travel_days (day_id) ON DELETE CASCADE,
    CONSTRAINT fk_travel_plan_items_8 FOREIGN KEY (attraction_id) REFERENCES attractions (attraction_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    CONSTRAINT ck_travel_expenses_1 CHECK (estimated_amount >= 0),
    CONSTRAINT ck_travel_expenses_2 CHECK (actual_amount >= 0),
    CONSTRAINT fk_travel_expenses_3 FOREIGN KEY (plan_id) REFERENCES travel_plans (plan_id) ON DELETE CASCADE,
    CONSTRAINT fk_travel_expenses_4 FOREIGN KEY (item_id) REFERENCES travel_plan_items (item_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE ai_conversations (
    conversation_id BIGINT AUTO_INCREMENT NOT NULL,
    member_id BIGINT NOT NULL,
    title VARCHAR(150),
    conversation_type VARCHAR(20) NOT NULL DEFAULT 'PLANNER',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    PRIMARY KEY (conversation_id),
    CONSTRAINT uq_ai_conversations_1 UNIQUE (conversation_id,member_id),
    CONSTRAINT ck_ai_conversations_type CHECK (conversation_type IN ('CHATBOT', 'PLANNER')),
    KEY ix_ai_conversations_member_type (member_id, conversation_type, updated_at),
    KEY ix_ai_conversations_2 (member_id,updated_at),
    CONSTRAINT fk_ai_conversations_3 FOREIGN KEY (member_id) REFERENCES members (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE ai_messages (
    message_id BIGINT AUTO_INCREMENT NOT NULL,
    conversation_id BIGINT NOT NULL,
    role VARCHAR(20) NOT NULL,
    content LONGTEXT NOT NULL,
    sources JSON,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (message_id),
    CONSTRAINT ck_ai_messages_1 CHECK (role IN ('USER','ASSISTANT','SYSTEM','TOOL')),
    KEY ix_ai_messages_2 (conversation_id,created_at),
    CONSTRAINT fk_ai_messages_3 FOREIGN KEY (conversation_id) REFERENCES ai_conversations (conversation_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    CONSTRAINT ck_ai_plan_suggestions_1 CHECK (suggestion_type IN ('CREATE','MODIFY','WEATHER_CHANGE','ROUTE_CHANGE')),
    CONSTRAINT ck_ai_plan_suggestions_2 CHECK (trigger_type IN ('USER','SCHEDULER')),
    CONSTRAINT ck_ai_plan_suggestions_3 CHECK (status IN ('PENDING','APPROVED','REJECTED','EXPIRED')),
    CONSTRAINT ck_ai_plan_suggestions_4 CHECK (base_version >= 0),
    CONSTRAINT ck_ai_plan_suggestions_5 CHECK (applied_version >= 0),
    CONSTRAINT ck_ai_plan_suggestions_6 CHECK ((status = 'APPROVED' AND approved_at IS NOT NULL AND applied_version IS NOT NULL AND plan_id IS NOT NULL) OR (status <> 'APPROVED' AND approved_at IS NULL AND applied_version IS NULL)),
    CONSTRAINT ck_ai_plan_suggestions_7 CHECK ((status = 'REJECTED') = (rejected_at IS NOT NULL)),
    KEY ix_ai_plan_suggestions_8 (plan_id,status),
    KEY ix_ai_plan_suggestions_9 (member_id,created_at),
    CONSTRAINT fk_ai_plan_suggestions_10 FOREIGN KEY (conversation_id,member_id) REFERENCES ai_conversations (conversation_id,member_id),
    CONSTRAINT fk_ai_plan_suggestions_11 FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT fk_ai_plan_suggestions_12 FOREIGN KEY (plan_id,member_id) REFERENCES travel_plans (plan_id,member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 기존 DB에는 migrations/003-visit-request-idempotency.sql로 요청 해시와 응답 스냅샷을 추가한다.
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
    CONSTRAINT ck_visit_records_3 CHECK (distance_meters >= 0),
    CONSTRAINT ck_visit_records_4 CHECK (accuracy_meters >= 0),
    KEY ix_visit_records_5 (member_id,attraction_id),
    KEY ix_visit_records_6 (member_id,visited_at),
    CONSTRAINT fk_visit_records_7 FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT fk_visit_records_8 FOREIGN KEY (attraction_id) REFERENCES attractions (attraction_id),
    CONSTRAINT fk_visit_records_9 FOREIGN KEY (item_id) REFERENCES travel_plan_items (item_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    PRIMARY KEY (object_id),
    CONSTRAINT ck_island_objects_1 CHECK (width > 0),
    CONSTRAINT ck_island_objects_2 CHECK (height > 0),
    CONSTRAINT ck_island_objects_3 CHECK (rarity IN ('COMMON','RARE','EPIC','LEGENDARY'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE member_objects (
    member_object_id BIGINT AUTO_INCREMENT NOT NULL,
    member_id BIGINT NOT NULL,
    object_id BIGINT NOT NULL,
    acquired_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (member_object_id),
    CONSTRAINT uq_member_objects_1 UNIQUE (member_object_id,member_id),
    CONSTRAINT uq_member_objects_2 UNIQUE (member_object_id,member_id,object_id),
    KEY ix_member_objects_3 (member_id,object_id),
    CONSTRAINT fk_member_objects_4 FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT fk_member_objects_5 FOREIGN KEY (object_id) REFERENCES island_objects (object_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    CONSTRAINT ck_attraction_rewards_4 CHECK (condition_type = 'FIRST_VISIT'),
    CONSTRAINT ck_attraction_rewards_5 CHECK ((attraction_id IS NOT NULL AND type_id IS NULL) OR (attraction_id IS NULL AND type_id IS NOT NULL)),
    CONSTRAINT fk_attraction_rewards_6 FOREIGN KEY (attraction_id) REFERENCES attractions (attraction_id),
    CONSTRAINT fk_attraction_rewards_7 FOREIGN KEY (type_id) REFERENCES attraction_types (type_id),
    CONSTRAINT fk_attraction_rewards_8 FOREIGN KEY (object_id) REFERENCES island_objects (object_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    KEY ix_reward_histories_3 (member_id,rewarded_at),
    CONSTRAINT fk_reward_histories_4 FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT fk_reward_histories_5 FOREIGN KEY (attraction_id) REFERENCES attractions (attraction_id),
    CONSTRAINT fk_reward_histories_6 FOREIGN KEY (visit_id,member_id,attraction_id) REFERENCES visit_records (visit_id,member_id,attraction_id),
    CONSTRAINT fk_reward_histories_7 FOREIGN KEY (reward_id,object_id) REFERENCES attraction_rewards (reward_id,object_id),
    CONSTRAINT fk_reward_histories_8 FOREIGN KEY (member_object_id,member_id,object_id) REFERENCES member_objects (member_object_id,member_id,object_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    CONSTRAINT ck_islands_2 CHECK (grid_width > 0),
    CONSTRAINT ck_islands_3 CHECK (grid_height > 0),
    CONSTRAINT ck_islands_4 CHECK (version >= 0),
    CONSTRAINT fk_islands_5 FOREIGN KEY (member_id) REFERENCES members (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    CONSTRAINT ck_island_placements_1 CHECK (position_x >= 0),
    CONSTRAINT ck_island_placements_2 CHECK (position_y >= 0),
    CONSTRAINT ck_island_placements_3 CHECK (rotation IN (0,90,180,270)),
    KEY ix_island_placements_4 (island_id),
    CONSTRAINT fk_island_placements_5 FOREIGN KEY (island_id,member_id) REFERENCES islands (island_id,member_id) ON DELETE CASCADE,
    CONSTRAINT fk_island_placements_6 FOREIGN KEY (member_object_id,member_id) REFERENCES member_objects (member_object_id,member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE island_likes (
    island_like_id BIGINT AUTO_INCREMENT NOT NULL,
    island_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (island_like_id),
    CONSTRAINT uq_island_likes_1 UNIQUE (island_id,member_id),
    CONSTRAINT fk_island_likes_2 FOREIGN KEY (island_id) REFERENCES islands (island_id) ON DELETE CASCADE,
    CONSTRAINT fk_island_likes_3 FOREIGN KEY (member_id) REFERENCES members (member_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    KEY ix_travel_records_member_created (member_id, deleted_at, created_at, record_id),
    CONSTRAINT fk_travel_records_member FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT ck_travel_records_content_format CHECK (content_format IN ('PLAIN_TEXT', 'MARKDOWN'))
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE travel_photos (
    photo_id BIGINT AUTO_INCREMENT NOT NULL,
    record_id BIGINT NOT NULL,
    image_url VARCHAR(500) NOT NULL,
    caption VARCHAR(255),
    display_order INT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (photo_id),
    CONSTRAINT ck_travel_photos_1 CHECK (display_order >= 0),
    CONSTRAINT fk_travel_photos_2 FOREIGN KEY (record_id) REFERENCES travel_records (record_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    CONSTRAINT ck_hot_places_1 CHECK (latitude BETWEEN -90 AND 90),
    CONSTRAINT ck_hot_places_2 CHECK (longitude BETWEEN -180 AND 180),
    CONSTRAINT fk_hot_places_3 FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT fk_hot_places_4 FOREIGN KEY (attraction_id) REFERENCES attractions (attraction_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    CONSTRAINT ck_posts_1 CHECK (view_count >= 0),
    CONSTRAINT ck_posts_2 CHECK (board_type IN ('FREE','REVIEW','COURSE','ISLAND','QNA')),
    CONSTRAINT ck_posts_3 CHECK (status IN ('ACTIVE','HIDDEN','DELETED')),
    KEY ix_posts_4 (board_type,created_at),
    KEY ix_posts_5 (member_id),
    CONSTRAINT fk_posts_6 FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT fk_posts_7 FOREIGN KEY (plan_id) REFERENCES travel_plans (plan_id) ON DELETE SET NULL,
    CONSTRAINT fk_posts_8 FOREIGN KEY (island_id) REFERENCES islands (island_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    KEY ix_comments_2 (post_id,created_at),
    CONSTRAINT fk_comments_3 FOREIGN KEY (post_id) REFERENCES posts (post_id) ON DELETE CASCADE,
    CONSTRAINT fk_comments_4 FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT fk_comments_5 FOREIGN KEY (parent_comment_id,post_id) REFERENCES comments (comment_id,post_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE post_likes (
    post_like_id BIGINT AUTO_INCREMENT NOT NULL,
    post_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (post_like_id),
    CONSTRAINT uq_post_likes_1 UNIQUE (post_id,member_id),
    CONSTRAINT fk_post_likes_2 FOREIGN KEY (post_id) REFERENCES posts (post_id) ON DELETE CASCADE,
    CONSTRAINT fk_post_likes_3 FOREIGN KEY (member_id) REFERENCES members (member_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE post_attachments (
    attachment_id BIGINT AUTO_INCREMENT NOT NULL,
    post_id BIGINT NOT NULL,
    file_name VARCHAR(255) NOT NULL,
    file_url VARCHAR(500) NOT NULL,
    file_size BIGINT,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    PRIMARY KEY (attachment_id),
    CONSTRAINT ck_post_attachments_1 CHECK (file_size >= 0),
    CONSTRAINT fk_post_attachments_2 FOREIGN KEY (post_id) REFERENCES posts (post_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    CONSTRAINT ck_notices_1 CHECK (view_count >= 0),
    CONSTRAINT fk_notices_2 FOREIGN KEY (member_id) REFERENCES members (member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    CONSTRAINT ck_notifications_1 CHECK ((is_read = FALSE AND read_at IS NULL) OR (is_read = TRUE AND read_at IS NOT NULL)),
    KEY ix_notifications_2 (member_id,is_read,created_at),
    CONSTRAINT fk_notifications_3 FOREIGN KEY (member_id) REFERENCES members (member_id),
    CONSTRAINT fk_notifications_4 FOREIGN KEY (suggestion_id) REFERENCES ai_plan_suggestions (suggestion_id) ON DELETE SET NULL,
    CONSTRAINT fk_notifications_5 FOREIGN KEY (reward_history_id) REFERENCES reward_histories (reward_history_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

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
    KEY ix_tourism_news_1 (region_id,published_at),
    CONSTRAINT fk_tourism_news_2 FOREIGN KEY (region_id) REFERENCES regions (region_id) ON DELETE SET NULL
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;
CREATE TABLE rag_documents (
    document_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    title VARCHAR(150) NOT NULL,
    chunk_count INT NOT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE rag_chunks (
    document_id BIGINT NOT NULL,
    chunk_number INT NOT NULL,
    content TEXT NOT NULL,
    embedding JSON NOT NULL,
    embedding_model VARCHAR(100) NOT NULL,
    PRIMARY KEY (document_id, chunk_number),
    CONSTRAINT fk_rag_chunk_document FOREIGN KEY (document_id)
        REFERENCES rag_documents (document_id) ON DELETE CASCADE,
    INDEX ix_rag_embedding_model (embedding_model)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 아래 초기 데이터의 한글이 접속 문자셋과 관계없이 저장되도록 한다.
SET NAMES utf8mb4;

-- 지역 도착 보상 (008)
CREATE TABLE region_arrival_rewards (
    region_code VARCHAR(2) NOT NULL PRIMARY KEY,
    region_name VARCHAR(100) NOT NULL,
    object_id BIGINT NOT NULL,
    FOREIGN KEY (object_id) REFERENCES island_objects (object_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE region_arrival_claims (
    member_id BIGINT NOT NULL,
    region_code VARCHAR(2) NOT NULL,
    member_object_id BIGINT NOT NULL UNIQUE,
    PRIMARY KEY (member_id, region_code),
    FOREIGN KEY (region_code) REFERENCES region_arrival_rewards (region_code),
    FOREIGN KEY (member_object_id, member_id) REFERENCES member_objects (member_object_id, member_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO island_objects (object_code, name, category, image_url)
VALUES ('REGION_ARRIVAL_11', '경복궁', 'LANDMARK', 'https://tong.visitkorea.or.kr/cms/resource/98/3487598_image2_1.jpg'),
       ('REGION_ARRIVAL_26', '광안대교', 'LANDMARK', 'https://tong.visitkorea.or.kr/cms/resource/77/3368477_image2_1.jpg')
ON DUPLICATE KEY UPDATE object_id = island_objects.object_id;

INSERT INTO region_arrival_rewards (region_code, region_name, object_id)
SELECT '11', '서울특별시', object_id FROM island_objects WHERE object_code = 'REGION_ARRIVAL_11'
UNION ALL
SELECT '26', '부산광역시', object_id FROM island_objects WHERE object_code = 'REGION_ARRIVAL_26'
ON DUPLICATE KEY UPDATE object_id = region_arrival_rewards.object_id;

-- 여행 일정 공유 (009)
CREATE TABLE plan_share_links (
    share_id BIGINT NOT NULL AUTO_INCREMENT PRIMARY KEY,
    plan_id BIGINT NOT NULL,
    token_hash CHAR(64) CHARACTER SET ascii COLLATE ascii_bin NOT NULL UNIQUE,
    access_role VARCHAR(6) NOT NULL,
    expires_at DATETIME NOT NULL,
    CONSTRAINT ck_plan_share_role CHECK (access_role IN ('VIEWER', 'EDITOR')),
    FOREIGN KEY (plan_id) REFERENCES travel_plans (plan_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

CREATE TABLE plan_share_members (
    share_id BIGINT NOT NULL,
    member_id BIGINT NOT NULL,
    PRIMARY KEY (share_id, member_id),
    KEY ix_plan_share_member (member_id),
    FOREIGN KEY (share_id) REFERENCES plan_share_links (share_id) ON DELETE CASCADE,
    FOREIGN KEY (member_id) REFERENCES members (member_id) ON DELETE CASCADE
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

-- 지역 수집 알림과 전국 보상 (010)
CREATE TABLE region_arrival_alerts (
    member_id BIGINT NOT NULL,
    region_code VARCHAR(2) NOT NULL,
    PRIMARY KEY (member_id, region_code),
    FOREIGN KEY (member_id) REFERENCES members (member_id) ON DELETE CASCADE,
    FOREIGN KEY (region_code) REFERENCES region_arrival_rewards (region_code)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4;

INSERT INTO island_objects (object_code, name, category, image_url)
VALUES
    ('REGION_ARRIVAL_27', '대구 83타워', 'LANDMARK', '/landmarks/trophy-3d.png'),
    ('REGION_ARRIVAL_28', '인천대교', 'LANDMARK', '/landmarks/incheon-bridge-3d.png'),
    ('REGION_ARRIVAL_29', '무등산 주상절리대', 'LANDMARK', '/landmarks/trophy-3d.png'),
    ('REGION_ARRIVAL_30', '대전 한빛탑', 'LANDMARK', '/landmarks/trophy-3d.png'),
    ('REGION_ARRIVAL_31', '간절곶 소망우체통', 'LANDMARK', '/landmarks/trophy-3d.png'),
    ('REGION_ARRIVAL_41', '수원 화성', 'LANDMARK', '/landmarks/hwaseong-3d.png'),
    ('REGION_ARRIVAL_43', '단양 도담삼봉', 'LANDMARK', '/landmarks/dodam-3d.png'),
    ('REGION_ARRIVAL_44', '공주 무령왕릉', 'LANDMARK', '/landmarks/muryeong-3d.png'),
    ('REGION_ARRIVAL_46', '순천만 습지', 'LANDMARK', '/landmarks/suncheon-3d.png'),
    ('REGION_ARRIVAL_47', '경주 첨성대', 'LANDMARK', '/landmarks/cheomseongdae-3d.png'),
    ('REGION_ARRIVAL_48', '통영 거북선', 'LANDMARK', '/landmarks/trophy-3d.png'),
    ('REGION_ARRIVAL_50', '한라산', 'LANDMARK', '/landmarks/hallasan-3d.png'),
    ('REGION_ARRIVAL_51', '설악산', 'LANDMARK', '/landmarks/seoraksan-3d.png'),
    ('REGION_ARRIVAL_52', '전주 한옥마을', 'LANDMARK', '/landmarks/hanok-3d.png'),
    ('REGION_ARRIVAL_99', '독도 등대', 'LANDMARK', '/landmarks/trophy-3d.png')
ON DUPLICATE KEY UPDATE object_id = island_objects.object_id;

INSERT INTO region_arrival_rewards (region_code, region_name, object_id)
SELECT RIGHT(object_code, 2),
       CASE RIGHT(object_code, 2)
           WHEN '27' THEN '대구광역시' WHEN '28' THEN '인천광역시' WHEN '29' THEN '광주광역시'
           WHEN '30' THEN '대전·세종' WHEN '31' THEN '울산광역시' WHEN '41' THEN '경기도'
           WHEN '43' THEN '충청북도' WHEN '44' THEN '충청남도' WHEN '46' THEN '전라남도'
           WHEN '47' THEN '경상북도' WHEN '48' THEN '경상남도' WHEN '50' THEN '제주특별자치도'
           WHEN '51' THEN '강원특별자치도' WHEN '52' THEN '전북특별자치도' WHEN '99' THEN '울릉도·독도'
       END, object_id
FROM island_objects
WHERE object_code REGEXP '^REGION_ARRIVAL_(27|28|29|30|31|41|43|44|46|47|48|50|51|52|99)$'
ON DUPLICATE KEY UPDATE object_id = region_arrival_rewards.object_id;
