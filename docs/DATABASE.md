# TRIPBIT 데이터베이스 설계서

[메인 README](../README.md) · [아키텍처](ARCHITECTURE.md) · [초기 스키마](database/schema.sql)

새 DB 초기화는 [schema.sql](database/schema.sql)을 사용한다. 기존 DB에 적용할 변경은 [기존 마이그레이션](database/migrations)과 [추가 마이그레이션](../back/database/migrations)에서 현재 컬럼·제약조건과 비교한다. 신규 스키마에 포함된 변경을 다시 무조건 실행하지 않는다.

## 테이블 구조

아래는 초기화 SQL에 정의된 테이블과 컬럼 목록이다. 타입·키·외래키·체크 제약의 원본은 schema.sql에 보존한다.

| 테이블 | 컬럼 |
|---|---|
| `members` | `member_id`, `login_id`, `password_hash`, `email`, `nickname`, `profile_image_url`, `role`, `status`, `email_verified`, `created_at`, `updated_at`, `deleted_at` |
| `social_accounts` | `social_account_id`, `member_id`, `provider`, `provider_user_id`, `created_at` |
| `member_preferences` | `preference_id`, `member_id`, `preference_type`, `preference_value`, `created_at` |
| `regions` | `region_id`, `parent_region_id`, `region_code`, `region_name`, `region_level` |
| `attraction_types` | `type_id`, `type_name`, `description` |
| `attractions` | `attraction_id`, `content_id`, `region_id`, `type_id`, `title`, `address`, `detail_address`, `latitude`, `longitude`, `description`, `telephone`, `homepage_url`, `indoor_type`, `source_updated_at`, `is_active`, `created_at`, `updated_at` |
| `attraction_hub_rankings` | `base_ym`, `area_code`, `district_code`, `hub_code`, `hub_name`, `hub_rank`, `latitude`, `longitude`, `attraction_id`, `fetched_at` |
| `attraction_regional_highlights` | `region_code`, `content_id`, `display_order`, `is_active`, `updated_at` |
| `attraction_images` | `image_id`, `attraction_id`, `image_url`, `is_thumbnail`, `display_order` |
| `bookmarks` | `bookmark_id`, `member_id`, `attraction_id`, `created_at` |
| `travel_plans` | `plan_id`, `member_id`, `region_id`, `title`, `description`, `start_date`, `end_date`, `traveler_count`, `budget`, `transport_type`, `status`, `is_public`, `version`, `created_at`, `updated_at`, `deleted_at` |
| `travel_days` | `day_id`, `plan_id`, `travel_date`, `day_number`, `memo` |
| `travel_plan_items` | `item_id`, `day_id`, `attraction_id`, `visit_order`, `stay_minutes`, `estimated_cost`, `memo`, `status`, `created_at`, `updated_at` |
| `travel_expenses` | `expense_id`, `plan_id`, `item_id`, `category`, `title`, `estimated_amount`, `actual_amount`, `expense_date`, `memo`, `created_at`, `updated_at` |
| `ai_conversations` | `conversation_id`, `member_id`, `title`, `conversation_type`, `created_at`, `updated_at` |
| `ai_messages` | `message_id`, `conversation_id`, `role`, `content`, `sources`, `created_at` |
| `ai_plan_suggestions` | `suggestion_id`, `conversation_id`, `member_id`, `plan_id`, `base_version`, `suggestion_type`, `trigger_type`, `proposed_plan`, `reason`, `sources`, `status`, `deduplication_key`, `expires_at`, `approved_at`, `rejected_at`, `applied_version`, `created_at`, `updated_at` |
| `visit_records` | `visit_id`, `member_id`, `attraction_id`, `item_id`, `distance_meters`, `accuracy_meters`, `request_key`, `request_hash`, `response_snapshot`, `visited_at` |
| `island_objects` | `object_id`, `object_code`, `name`, `description`, `category`, `rarity`, `image_url`, `thumbnail_url`, `width`, `height`, `is_rotatable`, `is_active`, `created_at`, `updated_at` |
| `member_objects` | `member_object_id`, `member_id`, `object_id`, `acquired_at` |
| `attraction_rewards` | `reward_id`, `attraction_id`, `type_id`, `object_id`, `condition_type`, `is_active`, `created_at`, `updated_at` |
| `reward_histories` | `reward_history_id`, `member_id`, `attraction_id`, `reward_id`, `visit_id`, `object_id`, `member_object_id`, `idempotency_key`, `rewarded_at` |
| `islands` | `island_id`, `member_id`, `name`, `description`, `grid_width`, `grid_height`, `theme`, `is_public`, `version`, `created_at`, `updated_at` |
| `island_placements` | `placement_id`, `island_id`, `member_id`, `member_object_id`, `position_x`, `position_y`, `rotation`, `created_at`, `updated_at` |
| `island_likes` | `island_like_id`, `island_id`, `member_id`, `created_at` |
| `travel_records` | `record_id`, `visit_id`, `member_id`, `title`, `content`, `content_format`, `is_public`, `created_at`, `updated_at`, `deleted_at` |
| `travel_photos` | `photo_id`, `record_id`, `image_url`, `caption`, `display_order`, `created_at` |
| `hot_places` | `hot_place_id`, `member_id`, `attraction_id`, `title`, `category`, `address`, `latitude`, `longitude`, `description`, `image_url`, `visited_date`, `is_public`, `is_hidden`, `created_at`, `updated_at` |
| `posts` | `post_id`, `member_id`, `plan_id`, `island_id`, `board_type`, `title`, `content`, `view_count`, `status`, `created_at`, `updated_at`, `deleted_at` |
| `comments` | `comment_id`, `post_id`, `member_id`, `parent_comment_id`, `content`, `is_accepted`, `created_at`, `updated_at`, `deleted_at` |
| `post_likes` | `post_like_id`, `post_id`, `member_id`, `created_at` |
| `post_attachments` | `attachment_id`, `post_id`, `file_name`, `file_url`, `file_size`, `created_at` |
| `notices` | `notice_id`, `member_id`, `title`, `content`, `is_pinned`, `view_count`, `created_at`, `updated_at` |
| `notifications` | `notification_id`, `member_id`, `suggestion_id`, `reward_history_id`, `notification_type`, `title`, `content`, `target_url`, `is_read`, `read_at`, `created_at` |
| `tourism_news` | `news_id`, `region_id`, `title`, `summary`, `source_name`, `source_url`, `source_url_hash`, `thumbnail_url`, `published_at`, `collected_at` |
| `rag_documents` | `document_id`, `title`, `chunk_count`, `created_at` |
| `rag_chunks` | `document_id`, `chunk_number`, `content`, `embedding`, `embedding_model` |
| `region_arrival_rewards` | `region_code`, `region_name`, `object_id` |
| `region_arrival_claims` | `member_id`, `region_code`, `member_object_id` |
| `plan_share_links` | `share_id`, `plan_id`, `token_hash`, `access_role`, `expires_at` |
| `plan_share_members` | `share_id`, `member_id` |
| `region_arrival_alerts` | `member_id`, `region_code` |


## 핵심 관계

- 지역 계층과 관광지 유형 → 관광지 → 이미지·중심 순위·방문 기록.
- 회원 → 여행 계획 → 날짜별 일정 → 방문지·경비. 공유 링크와 참여 권한은 별도 관리.
- 회원 → 소셜 계정. 제공자별 외부 사용자 ID로 인증하며 기존 이메일 충돌 시 자동 연결하지 않는다.
- 회원 → 방문 기록·일기·사진, 보유 오브젝트·보상 이력, 지역 도착 지급 이력.
- AI 대화 → 메시지·제안. 참고문서 → 청크·임베딩.
- 기존 여행섬 테이블은 호환 기능이며 지역 수집품 지급의 필수 의존성이 아니다.



## 데이터베이스 설계 원칙

- 외래키와 UNIQUE 제약으로 소유 관계와 중복을 검증합니다.
- 관광지 콘텐츠 ID, 내부 관광지 ID와 공공데이터 지역 코드를 구분합니다.
- 순위·대표 명소는 관광지 본문과 분리해 갱신·운영합니다.
- 영구 업무 데이터는 MySQL에 저장하고 만료·인증 상태는 Redis와 분리합니다.
- 초기 스키마와 기존 DB 마이그레이션을 구분하고 현재 구조를 확인한 뒤 적용합니다.

## 핵심 관계도

```mermaid
erDiagram
    MEMBERS ||--o{ SOCIAL_ACCOUNTS : authenticates
    MEMBERS ||--o{ TRAVEL_PLANS : owns
    TRAVEL_PLANS ||--o{ TRAVEL_DAYS : contains
    TRAVEL_DAYS ||--o{ TRAVEL_PLAN_ITEMS : schedules
    ATTRACTIONS ||--o{ TRAVEL_PLAN_ITEMS : referenced
    REGIONS ||--o{ ATTRACTIONS : locates
    ATTRACTION_TYPES ||--o{ ATTRACTIONS : classifies
    ATTRACTIONS ||--o{ ATTRACTION_IMAGES : illustrates
    ATTRACTIONS ||--o{ ATTRACTION_HUB_RANKINGS : ranks
    MEMBERS ||--o{ VISIT_RECORDS : visits
    MEMBERS ||--o{ TRAVEL_RECORDS : writes
    MEMBERS ||--o{ MEMBER_OBJECTS : collects
    TRAVEL_PLANS ||--o{ PLAN_SHARE_LINKS : shares
    PLAN_SHARE_LINKS ||--o{ PLAN_SHARE_MEMBERS : permits
```

주요 관계를 요약한 그림이며 전체 컬럼·외래키·제약조건은 초기 스키마를 기준으로 확인합니다.
