# MyRealSsafy ERD 및 테이블 명세서 v1.1 보완 내역

## 1. 문서 정보

| 항목 | 내용 |
|---|---|
| 프로젝트명 | MyRealSsafy |
| 문서명 | ERD 및 테이블 명세서 보완 내역 |
| 파일명 | database-v1.1.md |
| 기준 ERD | 기존 33개 테이블 ERD v2.0 |
| 기준 SQL | myrealssafy_mysql.sql |
| 문서 버전 | v1.1 |
| 수정일 | 2026.12.07 |
| 관련 문서 | requirements-v1.1.md, functional-specification-v1.1.md |
| DBMS | MySQL 8.0 |
| 인메모리 저장소 | Redis |
| 데이터 접근 기술 | MyBatis |
| 작성 목적 | 확정된 비즈니스 정책 반영 및 데이터 정합성 확보 |

### 1.1 문서 적용 원칙

- 기존 33개 테이블 구조를 최대한 유지한다.
- 기존 테이블에 존재하는 컬럼 및 제약조건은 중복 생성하지 않는다.
- 신규 테이블보다 기존 테이블의 컬럼 및 제약조건 보완을 우선한다.
- 영구적인 비즈니스 데이터는 MySQL에 저장한다.
- 이전 날씨 예보와 Refresh Token은 Redis에 저장한다.
- 기존 ERD와 본 문서가 상충하는 경우 확정된 비즈니스 정책을 우선 적용한다.
- 본 문서의 SQL은 기존 DDL과 대조한 후 적용한다.

---

## 2. 데이터베이스 설계 변경 요약

| 번호 | 테이블 | 변경 유형 | 변경 목적 |
|---|---|---|---|
| 1 | members | 서비스 로직 | 회원가입 시 여행섬 생성 |
| 2 | attractions | 컬럼 추가 | 실내외 관광지 구분 |
| 3 | travel_plans | 컬럼 및 인덱스 확인 | 일정 버전 및 모니터링 대상 조회 |
| 4 | travel_days | 기존 구조 유지 | 여행 날짜 관리 |
| 5 | travel_plan_items | 인덱스 및 정책 보완 | 방문 예정 시간 및 방문 상태 관리 |
| 6 | ai_conversations | 컬럼 추가 | 챗봇 및 플래너 대화 구분 |
| 7 | ai_plan_suggestions | 컬럼 및 제약조건 보완 | 날씨 변경 근거 및 중복 제안 방지 |
| 8 | visit_records | 컬럼 및 제약조건 확인 | GPS 방문 인증 및 멱등성 |
| 9 | attraction_rewards | 기존 구조 유지 | 관광지별 보상 규칙 |
| 10 | reward_histories | 제약조건 확인 | 최초 방문 보상 중복 방지 |
| 11 | member_objects | 기존 구조 유지 | 개별 획득 오브젝트 관리 |
| 12 | islands | 기본값 및 제약조건 보완 | 회원별 10 × 10 여행섬 |
| 13 | island_objects | 컬럼 확인 | 오브젝트 점유 크기 |
| 14 | island_placements | 제약조건 확인 | 배치 소유권 및 중복 방지 |
| 15 | travel_records | 제약조건 확인 | 방문 기록별 일기 작성 |
| 16 | notifications | 컬럼 및 관계 확인 | AI 일정 변경 알림 |

별도의 weather_forecasts 및 refresh_tokens 테이블은 생성하지 않는다.

---

## 3. 전체 테이블 구성

| 도메인 | 테이블 | 개수 |
|---|---|---:|
| 회원 및 인증 | members, social_accounts, member_preferences | 3 |
| 관광지 | regions, attraction_types, attractions, attraction_images, bookmarks | 5 |
| 여행 계획 | travel_plans, travel_days, travel_plan_items, travel_expenses | 4 |
| AI | ai_conversations, ai_messages, ai_plan_suggestions | 3 |
| 방문 인증 | visit_records | 1 |
| 오브젝트 및 보상 | island_objects, member_objects, attraction_rewards, reward_histories | 4 |
| 여행섬 | islands, island_placements, island_likes | 3 |
| 여행 기록 | travel_records, travel_photos | 2 |
| 커뮤니티 | hot_places, posts, comments, post_likes, post_attachments | 5 |
| 공지 및 알림 | notices, notifications | 2 |
| 관광 뉴스 | tourism_news | 1 |
| 합계 | | 33 |

MySQL 테이블 수는 기존 33개를 유지하는 것을 목표로 한다.

---

## 4. 회원 및 인증 도메인

### 4.1 members

#### 변경 목적

회원가입 시 기본 여행섬을 함께 생성하도록 회원가입 처리 정책을 변경한다.

#### 변경 사항

members 테이블 자체에 여행섬 ID를 추가하지 않는다.

islands 테이블에서 member_id를 외래키로 참조하며, UNIQUE 제약조건을 통해 회원당 하나의 여행섬만 존재하도록 관리한다.

#### 테이블 관계

```text
members (1) ─── (0..1) islands
```

DB 관계상 여행섬이 없는 회원이 존재할 수 있으나, 서비스 정책상 회원가입 완료 시 반드시 하나의 여행섬이 생성되어야 한다.

#### 트랜잭션 정책

```text
BEGIN
    INSERT members
    INSERT islands
COMMIT
```

여행섬 생성 실패 시 회원 생성도 롤백한다.

#### 기존 회원 처리

이미 회원정보가 존재하지만 여행섬이 없는 경우 기본 여행섬을 생성하는 마이그레이션 작업이 필요하다.

---

## 5. 관광지 도메인

### 5.1 attractions

#### 변경 목적

날씨에 따른 AI 대체 관광지 추천을 위해 관광지의 실내외 특성을 관리한다.

#### 신규 컬럼

| 컬럼명 | 자료형 | NULL | 기본값 | 설명 |
|---|---|---|---|---|
| environment_type | VARCHAR(20) | N | UNKNOWN | 관광지 실내외 분류 |

#### 허용값

| 값 | 설명 |
|---|---|
| INDOOR | 실내 중심 관광지 |
| OUTDOOR | 실외 중심 관광지 |
| MIXED | 실내외 복합 관광지 |
| UNKNOWN | 분류되지 않은 관광지 |

#### 제약조건

environment_type은 정의된 네 가지 값만 허용한다.

#### 인덱스 설계

| 인덱스명 | 대상 컬럼 | 목적 |
|---|---|---|
| ix_attractions_environment_type | environment_type | 실내외 관광지 검색 |

실제 데이터 규모 및 검색 실행계획을 확인한 후 지역 조건을 포함한 복합 인덱스로 변경할 수 있다.

#### ALTER TABLE SQL

```sql
ALTER TABLE attractions
    ADD COLUMN environment_type VARCHAR(20)
        NOT NULL DEFAULT 'UNKNOWN'
        COMMENT '관광지 실내외 분류';

ALTER TABLE attractions
    ADD CONSTRAINT ck_attractions_environment_type
    CHECK (
        environment_type IN (
            'INDOOR',
            'OUTDOOR',
            'MIXED',
            'UNKNOWN'
        )
    );

CREATE INDEX ix_attractions_environment_type
    ON attractions (environment_type);
```

#### 데이터 관리 정책

- 공공데이터 수집 시 분류 규칙을 적용한다.
- 관광지 유형만으로 판단하기 어려운 경우 UNKNOWN을 사용한다.
- 관리자가 실내외 분류를 수정할 수 있다.
- 공공데이터 갱신 과정에서 관리자가 수정한 분류 정보가 불필요하게 초기화되지 않도록 한다.

---

## 6. 여행 계획 도메인

### 6.1 travel_plans

#### 변경 목적

AI 변경 제안의 유효성을 검증하고 날씨 모니터링 대상 여행 계획을 조회한다.

#### 필수 관리 컬럼

| 컬럼명 | 자료형 | 설명 |
|---|---|---|
| plan_id | BIGINT | 여행 계획 PK |
| member_id | BIGINT | 회원 FK |
| start_date | DATE | 여행 시작일 |
| end_date | DATE | 여행 종료일 |
| status | VARCHAR(20) | 여행 계획 상태 |
| version | INT | 여행 계획 버전 |

위 컬럼은 최종 설계에서 필요한 항목이며, 기존 DDL에 존재하는 컬럼은 그대로 사용한다.

#### 버전 관리 정책

- 여행 계획의 일정 구조가 변경되면 version을 증가시킨다.
- AI 변경 제안 생성 시 현재 version을 저장한다.
- AI 변경 제안 승인 시 현재 version과 제안 생성 당시 version을 비교한다.
- 버전이 일치하지 않으면 기존 제안의 적용을 제한한다.
- 일정 방문 상태 변경 역시 AI 제안의 유효성에 영향을 줄 수 있으므로 버전 증가 대상으로 관리하는 것을 권장한다.

#### 상태 관리 정책

기존 여행 계획 상태 코드에 확정 및 진행 중 상태가 존재하는지 확인한다.

모니터링 대상 상태와 기존 상태 코드의 매핑은 실제 DDL 및 OpenAPI에 맞춰 통일한다.

#### 모니터링 대상 조회 SQL 예시

```sql
SELECT plan_id,
       member_id,
       start_date,
       end_date,
       version
FROM travel_plans
WHERE start_date <= DATE_ADD(
    CURRENT_DATE, INTERVAL 3 DAY
)
AND end_date >= CURRENT_DATE
AND status IN ('CONFIRMED', 'IN_PROGRESS');
```

CONFIRMED와 IN_PROGRESS는 예시 상태값이며 기존 상태 코드 확인 후 적용한다.

#### 인덱스 추가 후보

```sql
CREATE INDEX ix_travel_plans_monitoring
    ON travel_plans (
        status,
        start_date,
        end_date
    );
```

기존 인덱스와 중복되지 않는지 확인하고 실행계획을 검증한 후 적용한다.

### 6.2 travel_days

기존 여행 일차 및 날짜 관리 구조를 유지한다.

#### 관리 정책

- 여행 계획의 시작일과 종료일 범위 내에서 여행 날짜를 관리한다.
- 날짜와 여행 계획의 관계가 일치해야 한다.
- 동일 여행 계획에서 날짜가 중복되지 않도록 한다.

### 6.3 travel_plan_items

#### 기존 컬럼 활용

| 컬럼명 | 자료형 | 설명 |
|---|---|---|
| item_id | BIGINT | 여행 일정 PK |
| day_id | BIGINT | 여행 일차 FK |
| attraction_id | BIGINT | 관광지 FK |
| visit_order | INT | 방문 순서 |
| start_time | TIME | 방문 예정 시작 시간 |
| end_time | TIME | 방문 예정 종료 시간 |
| stay_minutes | INT | 예상 체류 시간 |
| estimated_cost | DECIMAL(15,2) | 예상 비용 |
| memo | TEXT | 일정 메모 |
| status | VARCHAR(20) | 방문 상태 |

기존 SQL에 start_time, end_time, status가 존재하므로 별도의 방문 예정 시각 컬럼을 중복 추가하지 않는다.

여행 일차의 날짜와 start_time을 결합하여 실제 방문 예정 시각을 계산한다.

#### 기존 방문 상태

| 상태 | 설명 |
|---|---|
| PLANNED | 방문 예정 |
| VISITED | 방문 완료 |
| SKIPPED | 방문 생략 |

#### 날씨 모니터링 조건

- status가 PLANNED인 일정
- start_time이 존재하는 일정
- 방문 예정 시각이 지나지 않은 일정
- 관광지 좌표가 유효한 일정
- 날씨 API의 예보 범위에 포함되는 일정

방문 예정 시간이 설정되지 않은 일정은 자동 날씨 변경 판단 대상에서 제외하고 사용자에게 시간 설정을 안내하는 방식을 기본안으로 한다.

#### 기존 제약조건 유지

- 동일 여행 일차의 방문 순서 중복 방지
- 방문 순서 양수 검증
- 체류 시간 양수 검증
- 예상 비용 음수 방지
- 시작 시간과 종료 시간의 순서 검증
- 방문 상태 허용값 검증

---

## 7. AI 도메인

### 7.1 ai_conversations

#### 변경 목적

일반 여행 챗봇과 AI 여행 플래너의 대화 기록을 구분한다.

#### 신규 컬럼

| 컬럼명 | 자료형 | NULL | 기본값 | 설명 |
|---|---|---|---|---|
| conversation_type | VARCHAR(20) | N | PLANNER | AI 대화 유형 |

#### 허용값

| 값 | 설명 |
|---|---|
| CHATBOT | 일반 여행 정보 질의응답 |
| PLANNER | 여행 일정 생성 및 변경 |

기존 대화 데이터가 플래너 전용으로 생성되었다는 전제에서 PLANNER를 기본값으로 제안한다.

#### ALTER TABLE SQL

```sql
ALTER TABLE ai_conversations
    ADD COLUMN conversation_type VARCHAR(20)
        NOT NULL DEFAULT 'PLANNER'
        COMMENT 'AI 대화 유형';

ALTER TABLE ai_conversations
    ADD CONSTRAINT ck_ai_conversations_type
    CHECK (
        conversation_type IN (
            'CHATBOT',
            'PLANNER'
        )
    );

CREATE INDEX ix_ai_conversations_member_type
    ON ai_conversations (
        member_id,
        conversation_type,
        updated_at
    );
```

#### 데이터 접근 정책

- 로그인 회원만 대화를 생성할 수 있다.
- member_id는 인증 정보에서 획득한다.
- 회원은 자신이 생성한 대화만 조회하거나 삭제할 수 있다.
- 클라이언트가 전달한 회원 ID를 소유권 검증의 기준으로 사용하지 않는다.

### 7.2 ai_messages

기존 테이블 구조를 유지한다.

#### 기존 주요 컬럼

| 컬럼명 | 자료형 | 설명 |
|---|---|---|
| message_id | BIGINT | 메시지 PK |
| conversation_id | BIGINT | AI 대화 FK |
| role | VARCHAR(20) | 메시지 역할 |
| content | LONGTEXT | 메시지 내용 |
| sources | JSON | 답변 근거 및 출처 |
| created_at | DATETIME | 생성 시각 |

#### 메시지 역할

- USER
- ASSISTANT
- SYSTEM
- TOOL

챗봇 및 플래너 메시지는 상위 ai_conversations의 conversation_type으로 구분한다.

ai_messages에 대화 유형을 중복 저장하지 않는다.

### 7.3 ai_plan_suggestions

#### 변경 목적

날씨 변화에 따른 일정 변경 제안과 판단 근거를 영구적으로 저장한다.

#### 필수 관리 컬럼

| 컬럼명 | 자료형 | 설명 |
|---|---|---|
| suggestion_id | BIGINT | 변경 제안 PK |
| plan_id | BIGINT | 여행 계획 FK |
| base_version | INT | 제안 생성 당시 여행 계획 버전 |
| proposed_plan | JSON | 변경 제안 일정 |
| status | VARCHAR(20) | 제안 처리 상태 |
| created_at | DATETIME | 생성 시각 |
| expires_at | DATETIME | 제안 만료 시각 |

기존 DDL에 존재하는 컬럼은 그대로 활용한다.

#### 추가 컬럼 제안

| 컬럼명 | 자료형 | NULL | 설명 |
|---|---|---|---|
| trigger_type | VARCHAR(20) | N | 제안 생성 유형 |
| weather_evidence | JSON | Y | 날씨 변경 판단 근거 |
| deduplication_key | CHAR(64) | Y | 중복 제안 방지 식별값 |

#### 제안 생성 유형

| 값 | 설명 |
|---|---|
| USER_REQUEST | 사용자의 일정 생성 또는 수정 요청 |
| WEATHER_CHANGE | 날씨 위험에 따른 능동형 변경 제안 |

#### 제안 상태

| 값 | 설명 |
|---|---|
| PENDING | 승인 대기 |
| APPROVED | 승인 및 일정 반영 완료 |
| REJECTED | 사용자 거절 |
| EXPIRED | 만료 또는 적용 불가 |

#### weather_evidence JSON 예시

```json
{
  "riskType": "RAIN",
  "threshold": 70,
  "affectedItems": [
    {
      "itemId": 301,
      "attractionId": 101,
      "forecastAt": "2026-12-20T12:00:00+09:00",
      "previousProbability": 30,
      "currentProbability": 80,
      "environmentType": "OUTDOOR"
    }
  ],
  "detectedAt": "2026-12-18T10:00:00+09:00"
}
```

이전 예보 전체는 Redis에 저장하되, 실제 변경 제안의 판단에 활용된 근거는 MySQL에 함께 저장한다.

Redis 예보가 만료되어도 사용자가 기존 AI 제안의 변경 사유를 확인할 수 있어야 한다.

#### 중복 방지 식별값 생성

다음 정보를 정규화한 후 SHA-256 해시를 생성하는 방식을 제안한다.

```text
planId
+ baseVersion
+ 정렬된 변경 대상 itemId 목록
+ riskType
+ riskEpisodeId
```

강수확률 자체는 중복 방지 식별값에 포함하지 않는다.

강수확률이 75%에서 80%로 변경되어도 동일한 위험 구간이라면 동일 제안으로 판단할 수 있도록 한다.

위험 구간 식별값은 Redis 위험 상태 관리 정책과 함께 정의한다.

#### ALTER TABLE SQL

```sql
ALTER TABLE ai_plan_suggestions
    ADD COLUMN trigger_type VARCHAR(20)
        NOT NULL DEFAULT 'USER_REQUEST'
        COMMENT 'AI 제안 생성 유형',

    ADD COLUMN weather_evidence JSON
        NULL
        COMMENT '날씨 변경 판단 근거',

    ADD COLUMN deduplication_key CHAR(64)
        NULL
        COMMENT '중복 제안 방지 식별값';

ALTER TABLE ai_plan_suggestions
    ADD CONSTRAINT ck_ai_suggestions_trigger_type
    CHECK (
        trigger_type IN (
            'USER_REQUEST',
            'WEATHER_CHANGE'
        )
    );

ALTER TABLE ai_plan_suggestions
    ADD CONSTRAINT uq_ai_suggestions_deduplication
    UNIQUE (deduplication_key);
```

일반 사용자 요청은 deduplication_key를 NULL로 저장할 수 있다.

날씨 기반 제안은 서비스 계층에서 중복 방지 식별값을 필수로 생성한다.

#### 승인 트랜잭션 정책

```text
BEGIN
    여행 계획 및 변경 제안 잠금
    제안 상태 검증
    여행 계획 버전 검증
    변경 대상 일정 재검증
    여행 일정 변경
    여행 계획 버전 증가
    제안 상태 APPROVED 변경
COMMIT
```

동일 여행 계획에 대한 수정 작업은 일관된 잠금 순서를 적용한다.

---

## 8. GPS 방문 인증 도메인

### 8.1 visit_records

#### 변경 목적

GPS 방문 인증 결과 및 인증 근거를 관리한다.

#### 필수 관리 컬럼

| 컬럼명 | 자료형 제안 | NULL | 설명 |
|---|---|---|---|
| visit_id | BIGINT | N | 방문 기록 PK |
| member_id | BIGINT | N | 회원 FK |
| attraction_id | BIGINT | N | 관광지 FK |
| plan_item_id | BIGINT | Y | 연결된 여행 일정 FK |
| latitude | DECIMAL(10,7) | N | 인증 위치 위도 |
| longitude | DECIMAL(10,7) | N | 인증 위치 경도 |
| accuracy | DECIMAL(10,2) | N | GPS 정확도(m) |
| distance | DECIMAL(10,2) | N | 관광지와의 거리(m) |
| measured_at | DATETIME(3) | N | GPS 위치 측정 시각 |
| request_key | VARCHAR(64) | N | 요청 중복 방지 식별값 |
| visited_at | DATETIME | N | 서버 방문 인증 완료 시각 |

위 컬럼명은 최종 설계 기준안이다. 기존 SQL에서 동일한 의미의 컬럼이 다른 이름으로 존재하는 경우 기존 이름을 유지한다.

#### 인증 기준

| 검증 항목 | 기준 |
|---|---|
| 위도 | -90~90 |
| 경도 | -180~180 |
| GPS 정확도 | 0 초과 100m 이하 |
| 관광지 거리 | 0 이상 200m 이하 |
| 측정 시각 | 허용 시간 범위 이내 |
| 요청 식별값 | 동일 회원 내 유일 |

#### 제약조건

```sql
UNIQUE (member_id, request_key)
```

GPS 정확도 및 거리 검증은 서버에서 수행한다.

운영 중 인증 기준이 변경될 수 있으므로 100m 및 200m를 DB CHECK 제약조건으로 고정하지 않는 방식을 권장한다.

DB에서는 음수 거리, 잘못된 좌표 등 데이터 자체의 유효성을 검증한다.

#### 인덱스 추가 후보

```sql
CREATE INDEX ix_visit_records_member_attraction
    ON visit_records (
        member_id,
        attraction_id
    );
```

최초 방문 여부 및 관광지별 방문 이력 조회에 활용한다.

기존 동일 인덱스가 존재하면 추가하지 않는다.

#### 멱등성 정책

- 동일 회원 및 동일 request_key 요청은 중복 저장하지 않는다.
- 동일 요청 재전송 시 기존 인증 결과를 반환한다.
- 동일 request_key에 다른 관광지 또는 다른 요청 내용이 전달되면 충돌로 처리한다.
- 새로운 request_key를 이용한 정상 재방문은 별도의 방문 기록으로 저장할 수 있다.

---

## 9. 오브젝트 및 보상 도메인

### 9.1 attraction_rewards

관광지별 오브젝트 보상 규칙을 관리하는 기존 구조를 유지한다.

#### 관리 정책

- 관광지와 지급 대상 오브젝트의 관계를 관리한다.
- 최초 방문 시 적용할 보상 규칙을 조회한다.
- 보상 규칙이 존재하지 않는 관광지는 방문 기록만 저장하는 방식을 기본안으로 한다.
- 동일 관광지에서 여러 보상 규칙이 존재하는 경우 실제 지급 대상 선정 기준을 별도로 정의한다.

### 9.2 member_objects

회원이 획득한 개별 오브젝트를 관리한다.

#### 데이터 관리 원칙

```text
island_objects
    오브젝트 종류 및 원본 정보

member_objects
    회원이 실제 획득한 개별 오브젝트
```

동일 종류의 오브젝트를 여러 번 획득하더라도 개별 member_object_id를 부여한다.

member_id와 object_id의 조합을 UNIQUE로 제한하지 않는다.

### 9.3 reward_histories

#### 변경 목적

동일 회원의 동일 관광지 최초 방문 보상만 지급하도록 데이터 무결성을 보장한다.

#### 핵심 제약조건

```sql
UNIQUE (member_id, attraction_id)
```

해당 제약조건이 기존 DDL에 존재하는 경우 추가하지 않는다.

#### 관계 관리

- 보상을 획득한 회원
- 보상을 지급한 관광지
- 보상 지급의 근거가 된 방문 기록
- 지급된 오브젝트 종류
- 실제 획득한 개별 오브젝트

#### 최초 방문 판단 및 동시성 처리

```text
BEGIN
    회원 또는 방문 대상 잠금
    기존 방문 기록 존재 여부 확인
    신규 방문 기록 저장

    최초 방문인 경우:
        보상 규칙 조회
        개별 오브젝트 생성
        보상 지급 이력 저장

    여행 일정 방문 상태 갱신
COMMIT
```

최초 방문 여부는 신규 방문 기록을 저장하기 전에 확인한다.

동시 요청에 대해서는 동일 회원의 방문 인증 작업을 직렬화하고 UNIQUE 제약조건을 추가적인 안전장치로 활용한다.

보상 이력만으로 최초 방문 여부를 판단하지 않는다. 보상 규칙이 없는 관광지의 방문 기록도 최초 방문에 해당할 수 있기 때문이다.

---

## 10. 여행섬 도메인

### 10.1 islands

#### 변경 목적

회원별 기본 여행섬의 크기와 공개 범위 및 버전을 관리한다.

#### 필수 관리 컬럼

| 컬럼명 | 자료형 제안 | NULL | 기본값 |
|---|---|---|---|
| island_id | BIGINT | N | AUTO_INCREMENT |
| member_id | BIGINT | N | 없음 |
| name | VARCHAR(100) | N | 서비스에서 설정 |
| width | INT | N | 10 |
| height | INT | N | 10 |
| visibility | VARCHAR(20) | N | PRIVATE |
| version | INT | N | 0 |
| created_at | DATETIME | N | CURRENT_TIMESTAMP |
| updated_at | DATETIME | N | CURRENT_TIMESTAMP |

기존 DDL에 정의된 컬럼명 및 자료형을 우선 유지한다.

#### 핵심 제약조건

```sql
UNIQUE (member_id)
```

회원당 하나의 여행섬만 생성할 수 있다.

#### 기본값 변경 SQL 예시

기존 컬럼명이 width, height, visibility인 경우 다음과 같이 적용할 수 있다.

```sql
ALTER TABLE islands
    ALTER COLUMN width SET DEFAULT 10,
    ALTER COLUMN height SET DEFAULT 10,
    ALTER COLUMN visibility SET DEFAULT 'PRIVATE';
```

#### 기본 여행섬 생성 예시

```sql
INSERT INTO islands (
    member_id,
    name,
    width,
    height,
    visibility,
    version
)
VALUES (
    1,
    '나의 여행섬',
    10,
    10,
    'PRIVATE',
    0
);
```

#### 기존 회원 마이그레이션 예시

```sql
INSERT INTO islands (
    member_id,
    name,
    width,
    height,
    visibility,
    version
)
SELECT
    m.member_id,
    '나의 여행섬',
    10,
    10,
    'PRIVATE',
    0
FROM members m
WHERE NOT EXISTS (
    SELECT 1
    FROM islands i
    WHERE i.member_id = m.member_id
);
```

실제 적용 시 회원 탈퇴 상태 및 기존 필수 컬럼을 확인한다.

기존 여행섬의 크기를 무조건 10 × 10으로 변경하지 않는다. 기존 배치가 범위를 벗어날 수 있기 때문이다.

### 10.2 island_objects

#### 변경 목적

오브젝트의 종류별 이미지와 실제 격자 점유 크기를 관리한다.

#### 필수 관리 컬럼

| 컬럼명 | 자료형 제안 | 설명 |
|---|---|---|
| object_id | BIGINT | 오브젝트 종류 PK |
| name | VARCHAR(100) | 오브젝트 이름 |
| image_url | VARCHAR(500) | 오브젝트 이미지 |
| width | INT | 가로 점유 격자 수 |
| height | INT | 세로 점유 격자 수 |

width와 height는 이미지의 픽셀 크기가 아닌 논리 격자의 점유 크기를 의미한다.

#### 점유 크기 예시

| 오브젝트 | 가로 | 세로 |
|---|---:|---:|
| 나무 | 1 | 1 |
| 카페 | 2 | 2 |
| 바다 장식 | 3 | 2 |
| 랜드마크 | 2 | 3 |

#### 회전 정책

| 회전값 | 점유 크기 |
|---|---|
| 0° | width × height |
| 90° | height × width |
| 180° | width × height |
| 270° | height × width |

회전값 네 가지는 구현 제안이다.

### 10.3 island_placements

#### 변경 목적

회원이 보유한 개별 오브젝트의 실제 여행섬 배치 상태를 관리한다.

#### 필수 관리 컬럼

| 컬럼명 | 자료형 제안 | 설명 |
|---|---|---|
| placement_id | BIGINT | 배치 정보 PK |
| island_id | BIGINT | 여행섬 FK |
| member_id | BIGINT | 배치 소유 회원 |
| member_object_id | BIGINT | 개별 획득 오브젝트 FK |
| grid_x | INT | 논리 X좌표 |
| grid_y | INT | 논리 Y좌표 |
| rotation | INT | 회전 방향 |

#### 핵심 제약조건

```sql
UNIQUE (member_object_id)
```

동일 개별 오브젝트를 여러 위치에 배치할 수 없다.

#### 소유권 검증

다음 두 복합 외래키를 활용하는 기존 설계를 유지한다.

```text
(island_id, member_id)
    → islands(island_id, member_id)

(member_object_id, member_id)
    → member_objects(member_object_id, member_id)
```

참조 대상 테이블에는 해당 복합 컬럼의 UNIQUE 제약조건 또는 적절한 참조 키가 존재해야 한다.

이를 통해 여행섬 소유자와 배치 오브젝트 소유자가 일치하도록 보장한다.

#### 서버 영역 검증

```text
gridX >= 0
gridY >= 0

gridX + rotatedWidth <= islandWidth
gridY + rotatedHeight <= islandHeight
```

#### 서버 충돌 검증

- 여행섬 크기에 맞는 2차원 격자를 생성한다.
- 오브젝트별 점유 영역을 계산한다.
- 회전 방향을 반영한다.
- 이미 점유된 격자가 존재하는지 검증한다.
- 충돌이 발생하면 전체 저장 요청을 거부한다.

오브젝트가 여러 격자를 점유할 수 있으므로 시작 좌표의 UNIQUE 제약조건만으로는 충돌을 완전히 방지할 수 없다.

#### 전체 배치 저장 트랜잭션

```text
BEGIN
    여행섬 행 잠금
    expectedVersion 검증
    오브젝트 소유권 검증
    영역 및 충돌 검증
    기존 배치 삭제
    신규 배치 일괄 저장
    여행섬 version 증가
COMMIT
```

전체 배치 교체 과정에서 placement_id가 변경될 수 있으므로 장기적으로 유지해야 하는 추억 연결은 member_object_id를 기준으로 조회한다.

---

## 11. 여행 기록 도메인

### 11.1 travel_records

#### 변경 목적

GPS 방문 인증을 완료한 방문 기록을 기준으로 여행 일기를 작성한다.

#### 핵심 제약조건

```sql
UNIQUE (visit_id)
```

동일 방문 기록에 하나의 여행 일기만 작성할 수 있다.

#### 관계

```text
visit_records (1) ─── (0..1) travel_records
```

#### 데이터 접근 정책

- 방문 기록의 member_id를 기준으로 일기 소유권을 검증한다.
- 타인의 방문 기록을 이용한 일기 생성을 제한한다.
- 여행 일기의 공개 범위와 여행섬의 공개 범위는 별도로 관리한다.
- 여행 일기 삭제 시 방문 기록 및 획득 오브젝트는 유지한다.

### 11.2 travel_photos

기존 여행 일기 및 사진 관계를 유지한다.

사진 원본의 실제 저장소는 별도로 결정하며, MySQL에는 이미지 경로 및 관련 메타데이터를 저장하는 방식을 권장한다.

### 11.3 오브젝트 추억 조회 관계

```text
member_objects
    → reward_histories
    → visit_records
    → attractions
    → travel_records
    → travel_photos
```

여행섬 배치 정보에 관광지 이름, 방문 일자, 일기 내용 등을 중복 저장하지 않는다.

기존 외래키 관계를 이용하여 필요한 정보를 조회한다.

---

## 12. 알림 도메인

### 12.1 notifications

#### 변경 목적

날씨 위험에 따른 AI 변경 제안 알림을 제공한다.

#### 필수 관리 정보

| 항목 | 설명 |
|---|---|
| notification_id | 알림 PK |
| member_id | 알림 수신 회원 |
| type | 알림 유형 |
| title | 알림 제목 |
| content | 알림 내용 |
| 대상 식별값 | AI 변경 제안 ID |
| 읽음 상태 | 읽음 여부 또는 읽음 시각 |
| created_at | 알림 생성 시각 |

기존 알림 테이블에 대상 리소스 유형 및 ID를 관리하는 컬럼이 존재하는 경우 이를 활용한다.

#### 알림 유형 예시

```text
AI_PLAN_SUGGESTION
REWARD_GRANTED
COMMUNITY_COMMENT
COMMUNITY_ANSWER
SYSTEM
```

#### 저장 정책

- AI 변경 제안과 해당 알림은 동일 트랜잭션에서 저장한다.
- 중복 변경 제안에 대한 알림을 반복 생성하지 않는다.
- 알림에서 변경 제안 상세 화면으로 연결할 수 있어야 한다.
- 변경 제안이 만료된 경우에도 기존 알림의 조회는 허용한다.

---

## 13. Redis 및 MySQL 저장소 역할 분리

| 데이터 | 저장소 | 저장 목적 |
|---|---|---|
| 회원정보 | MySQL | 영구 회원 데이터 |
| 관광지 정보 | MySQL | 관광지 검색 및 추천 |
| 여행 계획 | MySQL | 실제 여행 일정 |
| AI 대화 | MySQL | 회원별 대화 이력 |
| AI 변경 제안 | MySQL | 승인 및 거절 처리 |
| 변경 제안 날씨 근거 | MySQL | 변경 사유 및 이력 보존 |
| 방문 기록 | MySQL | 여행 방문 이력 |
| 보상 지급 이력 | MySQL | 최초 방문 보상 관리 |
| 보유 오브젝트 | MySQL | 회원 인벤토리 |
| 여행섬 배치 | MySQL | 영구 배치 상태 |
| 여행 일기 | MySQL | 여행 추억 |
| Refresh Token | Redis | 인증 세션 관리 |
| 이전 날씨 예보 | Redis | 최신 예보 비교 |
| 날씨 API 응답 캐시 | Redis | 중복 외부 호출 방지 |
| 날씨 위험 상태 | Redis | 반복 위험 감지 및 제안 제어 |
| Scheduler 실행 잠금 | Redis | 다중 실행 방지 |

날씨 예보는 임시 데이터로 관리하되, AI 변경 제안의 근거로 활용된 날씨 정보는 MySQL에 보존한다.

---

## 14. 핵심 데이터베이스 제약조건

| 테이블 | 제약조건 | 목적 |
|---|---|---|
| members | 로그인 식별자 UNIQUE | 회원 중복 방지 |
| members | 이메일 UNIQUE | 이메일 중복 방지 |
| islands | member_id UNIQUE | 회원당 하나의 여행섬 |
| visit_records | member_id, request_key UNIQUE | 방문 인증 멱등성 |
| reward_histories | member_id, attraction_id UNIQUE | 최초 방문 보상 중복 방지 |
| island_placements | member_object_id UNIQUE | 동일 오브젝트 중복 배치 방지 |
| travel_records | visit_id UNIQUE | 방문 기록별 일기 중복 방지 |
| ai_plan_suggestions | deduplication_key UNIQUE | 동일 날씨 위험 제안 중복 방지 |
| travel_plan_items | day_id, visit_order UNIQUE | 방문 순서 중복 방지 |
| ai_conversations | conversation_type CHECK | 대화 유형 검증 |
| attractions | environment_type CHECK | 실내외 분류 검증 |

기존 제약조건과 동일한 제약조건을 중복 추가하지 않는다.

---

## 15. 인덱스 설계

| 테이블 | 인덱스 대상 | 사용 목적 |
|---|---|---|
| attractions | environment_type | 실내 관광지 검색 |
| travel_plans | status, start_date, end_date | 날씨 모니터링 대상 조회 |
| travel_plan_items | day_id, status | 미방문 일정 조회 |
| ai_conversations | member_id, conversation_type, updated_at | 대화 유형별 목록 조회 |
| ai_messages | conversation_id, created_at | 대화 메시지 조회 |
| ai_plan_suggestions | plan_id, status | 승인 대기 제안 조회 |
| visit_records | member_id, attraction_id | 최초 방문 여부 조회 |
| member_objects | member_id | 인벤토리 조회 |
| island_placements | island_id | 여행섬 배치 조회 |
| notifications | 회원 및 읽음 상태, 생성 시각 | 회원별 알림 조회 |

인덱스는 기존 PK, FK, UNIQUE 인덱스와 중복 여부를 확인한다.

실제 쿼리에 대해 EXPLAIN을 수행하여 필요한 인덱스만 적용한다.

---

## 16. 트랜잭션 및 동시성 제어

| 기능 | 대상 테이블 | 제어 방식 |
|---|---|---|
| 회원가입 | members, islands | 트랜잭션, UNIQUE |
| GPS 방문 인증 | visit_records, travel_plan_items | 트랜잭션, 요청 식별값 |
| 최초 방문 보상 | member_objects, reward_histories | 행 잠금, UNIQUE |
| AI 제안 생성 | ai_plan_suggestions, notifications | 트랜잭션, 중복 방지 Key |
| AI 변경 승인 | travel_plans, travel_plan_items, ai_plan_suggestions | 행 잠금, 버전 검증 |
| 여행섬 저장 | islands, island_placements | 행 잠금, 버전 검증 |
| 여행 일기 작성 | travel_records, travel_photos | 트랜잭션, UNIQUE |

### 16.1 버전 기반 변경 검증 예시

```sql
UPDATE islands
SET version = version + 1
WHERE island_id = #{islandId}
AND version = #{expectedVersion};
```

MyBatis에서 영향받은 행의 개수를 확인한다.

영향받은 행이 0개인 경우 버전 충돌 또는 대상 데이터 부재로 처리한다.

전체 배치 저장과 버전 변경은 반드시 동일 트랜잭션에 포함한다.

### 16.2 동시성 제어 원칙

- SELECT를 통한 사전 확인만으로 중복을 방지하지 않는다.
- 필요한 경우 SELECT FOR UPDATE를 활용한다.
- DB UNIQUE 제약조건을 최종 안전장치로 사용한다.
- 동일한 데이터에 접근하는 기능은 일관된 잠금 순서를 유지한다.
- 외부 API 및 LLM 호출 중 DB 트랜잭션을 장시간 유지하지 않는다.
- MySQL 저장 완료 이후 Redis 예보 상태를 갱신한다.
- MySQL과 Redis 간 실패 복구는 재시도 및 멱등성으로 처리한다.

---

## 17. SQL 변경 적용 계획

### 17.1 신규 컬럼 추가 대상

기존 SQL에 해당 컬럼이 존재하지 않는 경우에만 적용한다.

```sql
-- 1. 관광지 실내외 분류

ALTER TABLE attractions
    ADD COLUMN environment_type VARCHAR(20)
        NOT NULL DEFAULT 'UNKNOWN';

ALTER TABLE attractions
    ADD CONSTRAINT ck_attractions_environment_type
    CHECK (
        environment_type IN (
            'INDOOR',
            'OUTDOOR',
            'MIXED',
            'UNKNOWN'
        )
    );


-- 2. AI 대화 유형

ALTER TABLE ai_conversations
    ADD COLUMN conversation_type VARCHAR(20)
        NOT NULL DEFAULT 'PLANNER';

ALTER TABLE ai_conversations
    ADD CONSTRAINT ck_ai_conversations_type
    CHECK (
        conversation_type IN (
            'CHATBOT',
            'PLANNER'
        )
    );


-- 3. AI 변경 제안 근거 및 중복 방지

ALTER TABLE ai_plan_suggestions
    ADD COLUMN trigger_type VARCHAR(20)
        NOT NULL DEFAULT 'USER_REQUEST',
    ADD COLUMN weather_evidence JSON NULL,
    ADD COLUMN deduplication_key CHAR(64) NULL;

ALTER TABLE ai_plan_suggestions
    ADD CONSTRAINT ck_ai_suggestions_trigger_type
    CHECK (
        trigger_type IN (
            'USER_REQUEST',
            'WEATHER_CHANGE'
        )
    );

ALTER TABLE ai_plan_suggestions
    ADD CONSTRAINT uq_ai_suggestions_deduplication
    UNIQUE (deduplication_key);
```

### 17.2 추가 확인 대상

| 테이블 | 확인 사항 |
|---|---|
| travel_plans | version 컬럼 및 상태값 |
| visit_records | GPS 정확도, 측정 시각, 거리, 요청 식별값 |
| islands | 기본 가로·세로 크기 및 공개 범위 |
| island_objects | 오브젝트 점유 크기 |
| island_placements | 복합 외래키 및 개별 오브젝트 UNIQUE |
| reward_histories | 회원 및 관광지 복합 UNIQUE |
| travel_records | 방문 기록 UNIQUE |
| notifications | AI 제안 연결 식별값 |

### 17.3 적용 순서

1. 기존 MySQL DDL을 백업한다.
2. 기존 컬럼 및 제약조건을 조회한다.
3. 신규 컬럼을 추가한다.
4. 기존 데이터의 유효성을 확인한다.
5. 필요한 데이터 마이그레이션을 수행한다.
6. CHECK 및 UNIQUE 제약조건을 적용한다.
7. 필요한 인덱스를 추가한다.
8. ERDCloud 설계에 변경 사항을 반영한다.
9. MyBatis DTO 및 Mapper를 수정한다.
10. 통합 테스트를 수행한다.

MySQL DDL은 암묵적 커밋이 발생할 수 있으므로 전체 ALTER TABLE 작업을 일반적인 DML 트랜잭션처럼 롤백할 수 있다고 가정하지 않는다.

---

## 18. ERDCloud 반영 체크리스트

### 관광지

- [ ] attractions.environment_type 추가
- [ ] 실내외 분류 허용값 정의
- [ ] 관광지 검색 인덱스 확인

### 여행 계획

- [ ] travel_plans.version 확인
- [ ] 여행 계획 상태값 확인
- [ ] travel_plan_items.start_time 및 end_time 확인
- [ ] PLANNED, VISITED, SKIPPED 상태 유지

### AI

- [ ] ai_conversations.conversation_type 추가
- [ ] CHATBOT, PLANNER 유형 정의
- [ ] ai_plan_suggestions.trigger_type 추가
- [ ] ai_plan_suggestions.weather_evidence 추가
- [ ] ai_plan_suggestions.deduplication_key 추가
- [ ] 중복 방지 UNIQUE 제약조건 추가
- [ ] base_version 및 expires_at 확인

### GPS 및 보상

- [ ] GPS 정확도 컬럼 확인
- [ ] GPS 측정 시각 컬럼 확인
- [ ] 인증 거리 컬럼 확인
- [ ] 요청 식별값 UNIQUE 확인
- [ ] 최초 방문 보상 UNIQUE 확인
- [ ] 보상 이력과 개별 획득 오브젝트 관계 확인

### 여행섬

- [ ] 회원별 여행섬 UNIQUE 확인
- [ ] 기본 가로 크기 10 설정
- [ ] 기본 세로 크기 10 설정
- [ ] 기본 공개 범위 PRIVATE 설정
- [ ] 여행섬 version 확인
- [ ] 오브젝트 점유 크기 확인
- [ ] 배치 소유권 복합 FK 확인
- [ ] 개별 오브젝트 중복 배치 UNIQUE 확인

### 여행 기록 및 알림

- [ ] 방문 기록별 여행 일기 UNIQUE 확인
- [ ] 여행 일기 삭제 시 방문 기록 유지 확인
- [ ] AI 변경 제안 알림 연결 구조 확인

---

## 19. 데이터베이스 검증 시나리오

| 테스트 ID | 테스트 항목 | 기대 결과 |
|---|---|---|
| DB-TC-001 | 회원가입 | 회원 및 기본 여행섬 생성 |
| DB-TC-002 | 여행섬 생성 실패 | 회원 생성 롤백 |
| DB-TC-003 | 동일 회원 여행섬 중복 생성 | UNIQUE 위반 |
| DB-TC-004 | 잘못된 실내외 분류값 저장 | CHECK 위반 |
| DB-TC-005 | 잘못된 AI 대화 유형 저장 | CHECK 위반 |
| DB-TC-006 | 동일 AI 제안 Key 저장 | UNIQUE 위반 |
| DB-TC-007 | 동일 방문 인증 요청 저장 | 중복 저장 방지 |
| DB-TC-008 | 동일 관광지 보상 중복 지급 | UNIQUE 위반 |
| DB-TC-009 | 동일 종류 오브젝트 복수 획득 | 개별 ID로 저장 |
| DB-TC-010 | 타인 소유 오브젝트 배치 | 소유권 검증 실패 |
| DB-TC-011 | 동일 개별 오브젝트 중복 배치 | UNIQUE 위반 |
| DB-TC-012 | 여행섬 버전 충돌 | 저장 거부 |
| DB-TC-013 | 전체 배치 저장 중 실패 | 기존 배치 유지 |
| DB-TC-014 | 동일 방문 기록 일기 중복 생성 | UNIQUE 위반 |
| DB-TC-015 | 여행 일기 삭제 | 방문 및 보상 이력 유지 |
| DB-TC-016 | AI 제안 승인 중 실패 | 일정 및 제안 상태 롤백 |
| DB-TC-017 | Redis 날씨 데이터 만료 | MySQL AI 제안 근거 유지 |

---

## 20. 최종 설계 요약

| 항목 | 설계 결과 |
|---|---|
| MySQL 테이블 수 | 기존 33개 유지 목표 |
| 신규 날씨 예보 테이블 | 생성하지 않음 |
| 신규 Refresh Token 테이블 | 생성하지 않음 |
| 관광지 실내외 분류 | attractions 컬럼 활용 |
| AI 챗봇 | 기존 AI 대화 및 메시지 테이블 활용 |
| AI 날씨 변경 근거 | ai_plan_suggestions JSON 컬럼 활용 |
| GPS 인증 기준 | 서버 설정 및 서비스 검증 |
| 최초 방문 보상 | 트랜잭션 및 UNIQUE |
| 여행섬 생성 | 회원가입 트랜잭션 |
| 여행섬 기본 크기 | 10 × 10 |
| 여행섬 저장 | 전체 배치 일괄 저장 |
| 동시성 제어 | 버전 검증 및 행 잠금 |
| Redis | 인증 및 날씨 임시 데이터 관리 |

본 문서는 기존 ERD 및 테이블 명세서의 변경 사항을 정의한다. 실제 SQL 적용 전 전체 기존 DDL과 대조하여 컬럼명, 자료형, 제약조건 및 인덱스의 정합성을 최종 확인한다.