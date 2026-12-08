# MyRealSsafy 최종 설계 정합성 검토서 v1.1

## 1. 문서 정보

| 항목 | 내용 |
|---|---|
| 프로젝트명 | MyRealSsafy |
| 문서명 | 최종 설계 정합성 검토서 |
| 버전 | v1.1 |
| 작성일 | 2026.12.07 |
| 파일명 | design-consistency-v1.1.md |
| 검토 목적 | 설계 문서 간 불일치 제거 및 개발 기준 확립 |
| 검토 상태 | 설계 초안 검토 완료, 실제 산출물 반영 및 검증 필요 |

---

## 2. 검토 대상

| 번호 | 문서 | 주요 검토 내용 |
|---|---|---|
| 01 | 비즈니스 정책 | 서비스 운영 기준 |
| 02 | 요구사항 명세서 | 기능 범위 및 우선순위 |
| 03 | 기능 명세서 | 기능별 처리 절차 |
| 04 | ERD | 테이블 관계 및 제약조건 |
| 05 | 테이블 명세서 | 컬럼 및 데이터 타입 |
| 06 | Redis 설계 명세서 | Key, Value, TTL, 장애 대응 |
| 07 | API 명세서 | 요청, 응답, 권한, 오류 |
| 08 | 시스템 아키텍처 | 모듈, 계층, 인프라 |
| 09 | SSAFY 통합 요구사항 | 기존 관통 프로젝트 요구사항 충족 여부 |

---

## 3. 문서 관리 원칙

### 3.1 문서별 기준

| 설계 항목 | 기준 문서 |
|---|---|
| 서비스 운영 정책 | 비즈니스 정책 |
| 구현 범위 | 요구사항 명세서 |
| 기능 처리 흐름 | 기능 명세서 |
| 테이블 및 컬럼 | ERD, 테이블 명세서, DDL |
| HTTP Method 및 URL | OpenAPI |
| 요청 및 응답 DTO | OpenAPI |
| Redis Key 및 TTL | Redis 설계 명세서 |
| 패키지 및 모듈 | 시스템 아키텍처 |

### 3.2 변경 관리

- 기존 요구사항 ID를 임의로 변경하지 않는다.
- 신규 요구사항은 기존 ID와 중복되지 않도록 추가한다.
- 확정된 비즈니스 정책을 모든 관련 문서에 반영한다.
- API 변경 시 프론트엔드와 백엔드 담당자가 함께 확인한다.
- DB 변경 시 ERD, 테이블 명세서 및 DDL을 함께 수정한다.
- 기존 문서와 보완 문서의 충돌 항목은 v1.1 통합 과정에서 해소한다.
- 실제 구현에 사용하는 기준 문서는 하나로 유지한다.
- 미확정 정책은 TBD로 관리하며 확정 정책과 구분한다.

---

## 4. 확정 비즈니스 정책 검토

| 번호 | 정책 | 확정 기준 | 반영 대상 |
|---|---|---|---|
| 01 | 여행섬 개수 | 회원당 1개 | DB, API |
| 02 | 방문 보상 | 관광지 최초 방문만 지급 | DB, Service |
| 03 | AI 일정 변경 | 사용자 승인 후 반영 | API, AI |
| 04 | 여행 일기 | GPS 방문 인증 기반 | DB, API |
| 05 | 오브젝트 관리 | 개별 소유 오브젝트 ID | DB, Frontend |
| 06 | 여행섬 공개 범위 | 기본 PRIVATE | DB, API |
| 07 | 여행섬 저장 | 전체 배치 일괄 저장 | API, DB |
| 08 | Refresh Token | Redis 저장 | Security, Redis |
| 09 | 이전 날씨 예보 | Redis 저장 | Weather, Redis |
| 10 | 날씨 모니터링 주기 | 1시간 | Scheduler |
| 11 | 날씨 모니터링 시작 | 여행 3일 전 | Scheduler |
| 12 | 강수확률 검토 기준 | 70% 이상 | Weather, AI |
| 13 | GPS 인증 반경 | 200m 이하 | Visit |
| 14 | GPS 허용 정확도 | 100m 이하 | Visit |
| 15 | 여행섬 기본 크기 | 10 × 10 | DB, Konva |
| 16 | 여행섬 생성 시점 | 회원가입 시 | Auth, Island |
| 17 | 챗봇 이용 권한 | 로그인 회원만 | Security, Chatbot |

위 번호는 검토서 내부 순번이며 기존 BP 식별자를 대체하지 않는다.

---

## 5. SSAFY 요구사항 충족 검토

### 5.1 기본 관통 프로젝트

| 요구사항 | 구현 기능 | 설계 반영 | 구현 검증 |
|---|---|---|---|
| F101 | 지역별 관광정보 수집 및 표시 | 반영 | 대기 |
| F102 | 지역 및 유형별 관광지 조회 | 반영 | 대기 |
| F103 | 문화시설, 공연, 여행코스, 쇼핑 조회 | 반영 | 대기 |
| F104 | 여행 계획 수립 및 저장 | 반영 | 대기 |
| F105 | 핫플레이스 등록 및 조회 | 반영 | 대기 |
| F106 | 관광 뉴스 수집 | 추가 범위 | 대기 |
| F107 | 회원정보 관리 | 반영 | 대기 |
| F108 | 로그인, 로그아웃, 비밀번호 찾기 | 반영 | 대기 |
| F109 | 공지사항 관리 | 반영 | 대기 |
| F110 | 여행 정보 공유 게시판 | 반영 | 대기 |
| F111 | 날씨 정보 | 반영 | 대기 |
| F112 | 관광지 사진 | 반영 | 대기 |
| F113 | 일출 및 일몰 정보 | 선택 범위 | 대기 |
| F114 | 전기차 충전소 정보 | 선택 범위 | 대기 |
| 통합-01 | 관광지 이름 및 주소 검색 | 반영 | 대기 |
| 통합-02 | 관광지 상세정보 조회 | 반영 | 대기 |
| Vue SPA | Vue Router 기반 화면 전환 | 반영 | 대기 |
| Vue Q&A | 질문 및 답변 CRUD | 반영 | 대기 |

요구사항 번호는 기존 통합 요구사항 명세서 기준이다. 최종 관통 프로젝트 공식 평가 명세서가 제공되면 필수 범위 및 번호를 다시 확인한다.

### 5.2 알고리즘 요구사항

| 알고리즘 | 적용 기능 | 설계 상태 |
|---|---|---|
| Haversine | GPS 인증 및 주변 관광지 | 반영 |
| Nearest Neighbor | 여행 경로 최적화 | 반영 |
| 가중치 기반 추천 | 여행 취향 기반 관광지 추천 | 반영 |
| 격자 충돌 검사 | 여행섬 오브젝트 배치 | 반영 |
| 2-opt | 여행 경로 개선 | 선택 |

알고리즘 적용 개수뿐만 아니라 선택 근거, 시간복잡도 및 실제 성능 테스트 결과를 제출 산출물에 포함한다.

### 5.3 ChatBot 특화 모듈

| 요구사항 | 구현 내용 | 설계 상태 |
|---|---|---|
| F201 | 생성형 AI 챗봇 | 반영 |
| F202 | 챗봇 사용자 인터페이스 | 반영 |
| F203 | 비동기 HTTP 및 JSON 통신 | 반영 |
| F204 | 문서 업로드 | 추가 범위 |
| F205 | 문서 벡터 검색 | 추가 범위 |
| F206 | RAG 기반 응답 | 추가 범위 |
| F207 | 응답 품질 개선 | 추가 범위 |
| F208 | AI 고찰 및 평가 | 추가 범위 |

### 5.4 Spring AI 특화 모듈

| 요구사항 | 구현 내용 | 설계 상태 |
|---|---|---|
| F1201 | AI 구성 요소 역할 분리 | 반영 |
| F1202 | AI 서비스 연동 및 공급자 의존성 분리 | 반영 |
| F1203 | 단일 Tool Calling | 반영 |
| F1204 | 다중 Tool Calling | 반영 |
| F1205 | 실제 조회 결과 기반 응답 | 반영 |
| F1206 | Planner 기반 Tool 실행 관리 | 추가 범위 |
| F1207 | 단일 및 다중 Tool 비교 | 추가 범위 |
| F1208 | Spring AI 장점 및 한계 분석 | 추가 범위 |
| F1209 | AI 서버 분리 설계 | 추가 범위 |

### 5.5 비기능 요구사항

| 요구사항 | 대응 설계 | 검증 방법 |
|---|---|---|
| NF101 | 사용자 편의성 | 사용자 시나리오 테스트 |
| NF102 | 다양한 기기 지원 | 반응형 UI 테스트 |
| NF103 | 빠른 응답 | API 응답 시간 측정 |
| NF104 | 신뢰할 수 있는 데이터 | 공공데이터 및 AI 근거 검증 |

---

## 6. 기능별 추적성 매트릭스

### 6.1 회원 및 인증

| 기능 | API | 저장소 | 담당 모듈 |
|---|---|---|---|
| 회원가입 | POST /auth/signup | members, islands | auth, island |
| 로그인 | POST /auth/login | members, Redis | auth |
| 토큰 재발급 | POST /auth/refresh | Redis | auth |
| 로그아웃 | POST /auth/logout | Redis | auth |
| 비밀번호 찾기 | POST /auth/password/reset-request | members, Redis | auth |
| 비밀번호 재설정 | POST /auth/password/reset | members, Redis | auth |
| 회원정보 조회 | GET /members/me | members | member |
| 회원정보 수정 | PATCH /members/me | members | member |
| 회원 탈퇴 | DELETE /members/me | members 및 연관 데이터 | member |
| 여행 취향 | GET, PUT /members/me/preferences | member_preferences | member |

회원가입 시 회원과 기본 여행섬을 동일한 트랜잭션에서 생성한다.

### 6.2 관광지

| 기능 | API | 저장소 | 담당 모듈 |
|---|---|---|---|
| 관광지 수집 | 내부 수집 작업 | attractions | attraction |
| 지역 조회 | GET /regions | regions | attraction |
| 관광지 유형 조회 | GET /attraction-types | attraction_types | attraction |
| 관광지 검색 | GET /attractions | attractions | attraction |
| 상세 조회 | GET /attractions/{attractionId} | attractions, attraction_images | attraction |
| 주변 관광지 | GET /attractions/nearby | attractions | attraction |
| 취향 기반 추천 | GET /attractions/recommendations | attractions, member_preferences | attraction |

### 6.3 여행 계획

| 기능 | API | 저장소 | 담당 모듈 |
|---|---|---|---|
| 여행 계획 생성 | POST /plans | travel_plans, travel_days | plan |
| 여행 계획 목록 | GET /plans | travel_plans | plan |
| 여행 계획 상세 | GET /plans/{planId} | travel_plans, travel_days, travel_plan_items | plan |
| 여행 계획 수정 | PATCH /plans/{planId} | travel_plans | plan |
| 여행 계획 삭제 | DELETE /plans/{planId} | 여행 계획 관련 테이블 | plan |
| 일정 순서 변경 | PUT /plans/{planId}/item-order | travel_plan_items | plan |
| 경로 최적화 | POST /plans/{planId}/route-optimization | travel_plan_items | plan |
| 경비 관리 | /plans/{planId}/expenses | travel_expenses | plan |

### 6.4 AI 및 챗봇

| 기능 | API 또는 실행 방식 | 저장소 | 담당 모듈 |
|---|---|---|---|
| AI 대화 생성 | POST /ai/conversations | ai_conversations | ai |
| AI 메시지 전송 | POST /ai/conversations/{conversationId}/messages | ai_messages | ai, chatbot |
| AI 일정 제안 | POST /ai/plan-suggestions | ai_plan_suggestions | ai |
| 날씨 모니터링 | Scheduler | travel_plans, Redis | weather |
| 이전 예보 조회 | 내부 Redis Service | Redis | weather |
| 대체 일정 생성 | 내부 AI Service | ai_plan_suggestions | ai |
| 변경 제안 조회 | GET /ai/plan-suggestions/{suggestionId} | ai_plan_suggestions | ai |
| 변경 제안 승인 | POST /ai/plan-suggestions/{suggestionId}/approve | ai_plan_suggestions, travel_plans | ai, plan |
| 변경 제안 거절 | POST /ai/plan-suggestions/{suggestionId}/reject | ai_plan_suggestions | ai |
| 일반 챗봇 | AI Conversation API | ai_conversations, ai_messages | chatbot |

### 6.5 GPS 및 보상

| 기능 | API | 저장소 | 담당 모듈 |
|---|---|---|---|
| GPS 방문 인증 | POST /visits | visit_records | visit |
| 최초 방문 보상 | 방문 인증 내부 처리 | reward_histories, member_objects | reward |
| 방문 기록 조회 | GET /visits | visit_records | visit |
| 보상 이력 조회 | GET /members/me/rewards | reward_histories | reward |
| 보유 오브젝트 조회 | GET /inventory/objects | member_objects, island_objects | inventory |
| 오브젝트 추억 조회 | GET /inventory/objects/{memberObjectId} | 방문, 보상, 일기 관련 테이블 | inventory |

### 6.6 여행섬 및 기록

| 기능 | API | 저장소 | 담당 모듈 |
|---|---|---|---|
| 여행섬 생성 | 회원가입 내부 처리 | islands | island |
| 내 여행섬 조회 | GET /islands/me | islands, island_placements | island |
| 전체 배치 저장 | PUT /islands/me/placements | islands, island_placements | island |
| 여행섬 설정 | PATCH /islands/me | islands | island |
| 다른 회원 여행섬 | GET /members/{memberId}/island | islands | island |
| 여행 일기 작성 | POST /visits/{visitId}/records | travel_records | record |
| 여행 일기 조회 | GET /records/{recordId} | travel_records | record |
| 여행 일기 수정 | PATCH /records/{recordId} | travel_records | record |
| 여행 일기 삭제 | DELETE /records/{recordId} | travel_records | record |
| 여행 사진 관리 | /records/{recordId}/photos | travel_photos | record |

### 6.7 커뮤니티

| 기능 | API | 저장소 | 담당 모듈 |
|---|---|---|---|
| 핫플레이스 | /hot-places | hot_places | hotplace |
| 게시글 | /posts | posts | community |
| 댓글 | /posts/{postId}/comments | comments | community |
| 게시글 좋아요 | /posts/{postId}/likes/me | post_likes | community |
| Q&A | 게시글 유형 기반 API | posts, comments | community |
| 공지사항 | /notices | notices | notice |
| 알림 | /notifications | notifications | notification |

본 매트릭스의 API는 기존 OpenAPI와 v1.1 설계안을 통합하기 위한 기준안이다. 실제 OpenAPI 전체 경로와 대조한 후 최종 확정한다.

---

## 7. 데이터베이스 정합성 검토

### 7.1 필수 제약조건

| 테이블 | 제약조건 | 목적 |
|---|---|---|
| members | login_id UNIQUE | 아이디 중복 방지 |
| members | email UNIQUE | 이메일 중복 방지 |
| islands | member_id UNIQUE | 회원당 여행섬 1개 |
| visit_records | member_id + request_key UNIQUE | 방문 요청 중복 방지 |
| reward_histories | member_id + attraction_id UNIQUE | 최초 방문 보상 중복 방지 |
| island_placements | member_object_id UNIQUE | 동일 오브젝트 중복 배치 방지 |
| travel_records | visit_id UNIQUE | 방문당 일기 1개 정책 적용 시 |
| bookmarks | member_id + attraction_id UNIQUE | 찜 중복 방지 |
| post_likes | member_id + post_id UNIQUE | 좋아요 중복 방지 |

### 7.2 필수 컬럼 검토

| 테이블 | 확인 대상 | 목적 |
|---|---|---|
| attractions | latitude, longitude | GPS 거리 계산 |
| attractions | indoor_type | 실내외 관광지 구분 |
| travel_plans | version | 일정 동시 수정 방지 |
| travel_plan_items | 방문 예정 시간 | 날씨 예보 비교 |
| travel_plan_items | 방문 상태 | 완료 일정 보호 |
| ai_conversations | conversation_type | 챗봇 및 플래너 분리 |
| ai_plan_suggestions | base_version | 오래된 제안 적용 방지 |
| ai_plan_suggestions | status | 제안 상태 관리 |
| ai_plan_suggestions | proposed_plan | 변경 제안 보존 |
| ai_plan_suggestions | 변경 근거 및 식별 정보 | 중복 제안 방지 및 설명 |
| visit_records | accuracy | GPS 정확도 검증 |
| visit_records | measured_at | 위치 측정 시각 검증 |
| visit_records | request_key | 멱등성 보장 |
| island_objects | width, height | 오브젝트 점유 영역 |
| islands | width, height | 여행섬 격자 크기 |
| islands | version | 배치 저장 충돌 방지 |
| island_placements | grid_x, grid_y | 논리 좌표 저장 |
| island_placements | rotation | 오브젝트 회전 |
| posts | post_type | 일반 게시글 및 Q&A 구분 |

실제 DDL에 해당 컬럼이 존재하는지 확인한다. 동일한 목적의 기존 컬럼이 있다면 중복 생성하지 않는다.

### 7.3 데이터 타입 통일

| 데이터 | 권장 타입 |
|---|---|
| 식별자 | BIGINT |
| 날짜 | DATE |
| 시각 | DATETIME 또는 일관된 UTC 저장 방식 |
| 금액 | DECIMAL |
| 위도 및 경도 | DECIMAL |
| 버전 | BIGINT |
| 상태 | VARCHAR 및 허용값 검증 |
| AI 제안 데이터 | JSON |
| 공개 여부 | VARCHAR 또는 명확한 Boolean 정책 |

API의 camelCase와 DB의 snake_case는 MyBatis 매핑을 통해 연결한다.

---

## 8. Redis 정합성 검토

| 데이터 | Redis | MySQL | 최종 기준 |
|---|---|---|---|
| Refresh Token | O | X | Redis |
| 비밀번호 재설정 토큰 | O | X | Redis |
| 이전 날씨 예보 | O | X | Redis |
| 날씨 조회 캐시 | O | X | Redis |
| 실제 여행 계획 | X | O | MySQL |
| AI 변경 제안 | 보조 캐시 가능 | O | MySQL |
| AI 승인 상태 | X | O | MySQL |
| 방문 기록 | X | O | MySQL |
| 보상 지급 이력 | X | O | MySQL |
| 보유 오브젝트 | X | O | MySQL |
| 여행섬 배치 | X | O | MySQL |
| 알림 | 보조 캐시 가능 | O | MySQL |

### 8.1 Redis 운영 검토

- Refresh Token 만료 및 폐기 정책 확인
- Key Namespace 중복 여부 확인
- 이전 예보와 일반 날씨 캐시 분리
- 예보 대상 시각과 API 조회 시각 구분
- TTL 만료 시 초기 예보 처리
- Redis 장애 시 인증 안전성 확보
- Redis 장애 시 날씨 모니터링 실패 처리
- MySQL 저장 성공 이후 예보 비교 기준 갱신
- Redis 데이터 유실 시 영구 데이터 보호

---

## 9. API 정합성 검토

### 9.1 API 공통 규칙

| 항목 | 기준 |
|---|---|
| Base URL | /api/v1 |
| 통신 방식 | REST API |
| 데이터 형식 | JSON |
| 파일 업로드 | multipart/form-data |
| 인증 | Authorization Bearer |
| Refresh Token | HttpOnly Cookie |
| 요청 필드 | camelCase |
| 응답 필드 | camelCase |
| 날짜 형식 | ISO 8601 |
| 성공 응답 | 공통 Response Wrapper |
| 오류 응답 | 공통 Error Response |
| 삭제 성공 | 204 또는 확정된 공통 응답 |

### 9.2 경로 통일 기준

| 기능 | 통일 기준 |
|---|---|
| 보유 오브젝트 목록 | GET /inventory/objects |
| 오브젝트 추억 | GET /inventory/objects/{memberObjectId} |
| 여행 일기 작성 | POST /visits/{visitId}/records |
| 다른 회원 여행섬 | GET /members/{memberId}/island |
| 관광지 유형 필터 | typeId |

기존 OpenAPI와 보완 문서 간 URL 및 파라미터 명칭을 통일한다.

### 9.3 응답 DTO 검토

각 API는 실제 응답 데이터의 구조를 명시해야 한다.

다음 항목을 OpenAPI Schema에 포함한다.

- 필드명
- 데이터 타입
- 필수 여부
- Null 허용 여부
- Enum 허용값
- 예시 데이터
- 배열 요소 구조
- 페이지네이션 정보

ApiResponse의 data를 모든 API에서 단순 object로만 정의하지 않는다.

### 9.4 오류 코드 통일

| HTTP Status | 대표 오류 |
|---|---|
| 400 | INVALID_REQUEST, VALIDATION_FAILED |
| 401 | INVALID_CREDENTIALS, TOKEN_EXPIRED |
| 403 | ACCESS_DENIED |
| 404 | RESOURCE_NOT_FOUND |
| 409 | VERSION_CONFLICT, DUPLICATE_LOGIN_ID |
| 422 | VISIT_OUT_OF_RANGE, GPS_ACCURACY_LOW |
| 429 | RATE_LIMIT_EXCEEDED |
| 500 | INTERNAL_SERVER_ERROR |
| 502 | EXTERNAL_API_ERROR |
| 503 | SERVICE_UNAVAILABLE |
| 504 | EXTERNAL_API_TIMEOUT |

기존 OpenAPI에 정의된 상태 코드와 오류 코드를 우선 확인하여 중복 명칭을 제거한다.

---

## 10. 상태값 정합성 검토

| 대상 | 상태값 |
|---|---|
| 회원 권한 | USER, ADMIN |
| AI 대화 유형 | CHATBOT, PLANNER |
| 여행 계획 | DRAFT, CONFIRMED, IN_PROGRESS, COMPLETED, CANCELLED |
| AI 제안 | PENDING, APPROVED, REJECTED, EXPIRED |
| 공개 범위 | PRIVATE, PUBLIC |
| 관광지 실내외 | INDOOR, OUTDOOR, MIXED, UNKNOWN |
| 알림 읽음 | READ, UNREAD 또는 Boolean |

상태값은 통일 후보이며 기존 DDL 및 OpenAPI Enum과 대조한 후 확정한다.

프론트엔드, 백엔드, DB에서 동일한 의미의 상태를 서로 다른 문자열로 관리하지 않는다.

---

## 11. 트랜잭션 정합성 검토

| 기능 | 동일 트랜잭션 처리 대상 |
|---|---|
| 회원가입 | 회원, 기본 여행섬 |
| 여행 계획 생성 | 계획, 여행 일차 |
| 일정 순서 변경 | 일정 항목, 계획 버전 |
| AI 제안 생성 | 제안, 알림 |
| AI 제안 승인 | 계획 수정, 버전 증가, 제안 상태 |
| GPS 인증 | 방문 기록, 보상, 오브젝트, 일정 상태 |
| 여행섬 저장 | 기존 배치 교체, 신규 배치, 버전 증가 |
| 여행 일기 작성 | 일기 메타데이터 |

외부 API 호출은 가능한 한 DB 트랜잭션 밖에서 수행한다.

AI 응답 생성과 검증을 완료한 후 짧은 DB 트랜잭션으로 제안을 저장한다.

MySQL과 Redis는 단일 로컬 트랜잭션으로 함께 롤백되지 않으므로 실패 및 재시도 정책을 별도로 적용한다.

---

## 12. 동시성 정합성 검토

| 발생 상황 | 대응 방법 |
|---|---|
| 동일 아이디 동시 가입 | DB UNIQUE |
| 동일 Refresh Token 동시 재발급 | Redis 원자적 교체 |
| 동일 GPS 요청 재전송 | requestKey UNIQUE |
| 동일 관광지 동시 방문 인증 | 회원 잠금 및 보상 UNIQUE |
| 동일 여행 계획 동시 수정 | version 검증 |
| 오래된 AI 제안 승인 | baseVersion 검증 |
| 동일 AI 제안 중복 승인 | 상태 검증 및 원자적 변경 |
| 동일 날씨 위험 반복 감지 | 제안 식별값 및 중복 검증 |
| 여행섬 동시 편집 | version 검증 |
| Scheduler 중복 실행 | 실행 락 및 DB 중복 방지 |

---

## 13. 핵심 사용자 시나리오 검토

### 13.1 회원가입

1. 사용자가 회원가입 정보를 입력한다.
2. 서버가 입력값 및 중복 여부를 검증한다.
3. 회원정보를 저장한다.
4. 10 × 10 기본 여행섬을 생성한다.
5. 두 작업이 성공한 경우에만 가입을 완료한다.

검증 기준: 여행섬 생성 실패 시 회원가입도 롤백되어야 한다.

### 13.2 AI 여행 계획 생성

1. 사용자가 여행 조건을 입력한다.
2. AI가 실제 관광지 및 날씨 정보를 조회한다.
3. 여행 일정을 생성한다.
4. 서버가 관광지 ID와 일정 데이터를 검증한다.
5. AI 제안을 저장한다.
6. 사용자가 승인한다.
7. 실제 여행 계획을 생성한다.

검증 기준: 승인 이전에는 실제 여행 계획이 생성되지 않아야 한다.

### 13.3 날씨 변화 기반 일정 변경

1. Scheduler가 1시간마다 실행된다.
2. 여행 3일 전부터 모니터링 대상을 조회한다.
3. 최신 날씨 예보를 조회한다.
4. Redis의 이전 예보와 비교한다.
5. 강수확률 70% 이상 및 일정 영향 여부를 확인한다.
6. 동일 위험에 대한 기존 제안을 확인한다.
7. 실내 대체 관광지를 검색한다.
8. AI가 대체 일정을 생성한다.
9. 서버가 변경 제안을 검증한다.
10. MySQL에 제안 및 알림을 저장한다.
11. 관련 일정의 평가 완료 후 Redis 예보를 갱신한다.
12. 사용자가 승인하면 실제 일정을 변경한다.

검증 기준: 사용자 승인 없이 기존 일정이 변경되지 않아야 한다.

### 13.4 GPS 방문 인증 및 보상

1. 브라우저에서 GPS 정보를 수집한다.
2. 서버에서 회원 인증 및 요청 중복 여부를 확인한다.
3. GPS 정확도가 100m 이하인지 확인한다.
4. 관광지와 사용자 간 거리가 200m 이하인지 확인한다.
5. 방문 기록을 저장한다.
6. 최초 방문 여부를 확인한다.
7. 최초 방문인 경우 오브젝트를 지급한다.
8. 보상 이력을 저장한다.
9. 연결된 여행 일정의 방문 상태를 갱신한다.

검증 기준: 동시 요청이 발생하더라도 동일 관광지 보상은 한 번만 지급한다.

### 13.5 여행섬 꾸미기

1. 사용자가 여행섬을 조회한다.
2. 보유 오브젝트를 조회한다.
3. Konva Canvas에서 오브젝트를 배치한다.
4. 프론트엔드에서 임시 충돌 검사를 수행한다.
5. 전체 배치 데이터를 서버로 전송한다.
6. 서버에서 소유권, 충돌, 격자 범위, 버전을 검증한다.
7. 전체 배치를 저장한다.
8. 여행섬 버전을 증가시킨다.

검증 기준: 일부 오브젝트라도 유효하지 않으면 전체 저장을 실패 처리한다.

### 13.6 여행 추억 조회

1. 사용자가 여행섬의 오브젝트를 클릭한다.
2. memberObjectId를 서버에 전달한다.
3. 보유 오브젝트의 소유권을 검증한다.
4. 오브젝트 획득 이력을 조회한다.
5. 연결된 방문 기록을 조회한다.
6. 여행 일기가 존재하면 함께 조회한다.
7. 사용자에게 여행 추억을 표시한다.

검증 기준: 타인의 비공개 방문 기록 및 여행 일기가 노출되지 않아야 한다.

---

## 14. 설계 보완 이슈 관리

| ID | 검토 항목 | 보완 내용 | 우선순위 | 상태 |
|---|---|---|---|---|
| CON-001 | 회원가입 | 기본 여행섬 생성 트랜잭션 | P0 | 설계 반영 |
| CON-002 | 여행섬 | 회원당 1개 UNIQUE | P0 | DDL 확인 |
| CON-003 | 날씨 | Redis 이전 예보 저장 | P0 | 설계 반영 |
| CON-004 | 날씨 | 모니터링 주기 및 기간 | P0 | 설계 반영 |
| CON-005 | 날씨 | 강수확률 70% 기준 | P0 | 설계 반영 |
| CON-006 | 관광지 | 실내외 분류 데이터 | P0 | DDL 및 데이터 확인 |
| CON-007 | AI | 동일 위험 제안 중복 방지 | P0 | 상세 구현 확인 |
| CON-008 | AI | 계획 버전 및 제안 버전 | P0 | DDL 확인 |
| CON-009 | AI | 승인 전 일정 변경 금지 | P0 | 설계 반영 |
| CON-010 | 챗봇 | 대화 유형 분리 | P0 | DDL 확인 |
| CON-011 | 챗봇 | 회원 전용 접근 | P0 | 설계 반영 |
| CON-012 | GPS | 인증 반경 및 정확도 | P0 | 설계 반영 |
| CON-013 | GPS | 요청 멱등성 | P0 | DDL 확인 |
| CON-014 | 보상 | 최초 방문 보상 중복 방지 | P0 | DDL 확인 |
| CON-015 | 여행섬 | 기본 크기 10 × 10 | P0 | 설계 반영 |
| CON-016 | 여행섬 | 전체 배치 저장 | P0 | 설계 반영 |
| CON-017 | 여행섬 | 동시 편집 충돌 방지 | P0 | DDL 확인 |
| CON-018 | API | 응답 DTO 구체화 | P0 | OpenAPI 확인 |
| CON-019 | API | URL 및 필드명 통일 | P0 | OpenAPI 확인 |
| CON-020 | 회원 | 회원 탈퇴 우선순위 P0 | P0 | OpenAPI 확인 |
| CON-021 | 회원 | 회원 탈퇴 데이터 정책 | P0 | [확정](../functional-spec.md#func-mem-009-회원-탈퇴) |
| CON-022 | 기록 | 방문당 일기 작성 개수 | P1 | 결정 필요 |
| CON-023 | 기록 | 사진 저장 방식 | P1 | 결정 필요 |
| CON-024 | 외부 API | 날씨 예보 제공 범위 | P0 | 실제 API 확인 |
| CON-025 | 외부 API | 관광지 데이터 수집 및 갱신 | P0 | 실제 API 확인 |
| CON-026 | 보안 | Refresh Token 및 Cookie 정책 | P0 | 설정 확인 |
| CON-027 | 문서 | 요구사항 ID 추적성 | P0 | 통합 문서 확인 |
| CON-028 | 알고리즘 | 복잡도 및 성능 분석 | P1 | 구현 후 검증 |
| CON-029 | 배포 | 환경변수 및 API Key 관리 | P0 | 설정 확인 |
| CON-030 | 문서 | v1.1 최종 기준 문서 통합 | P0 | 반영 필요 |

---

## 15. 미확정 정책 관리

| 항목 | 권장안 | 상태 |
|---|---|---|
| Access Token TTL | 30분 | 확정 필요 |
| Refresh Token TTL | 7일 | 확정 필요 |
| 이전 날씨 예보 TTL | 72시간 | 확정 필요 |
| 날씨 조회 캐시 TTL | 30분 | 확정 필요 |
| GPS 측정 시각 유효기간 | 60초 | 확정 필요 |
| 여행섬 초기 버전 | 0 | 확정 필요 |
| 오브젝트 회전값 | 0, 90, 180, 270 | 에셋 확인 필요 |
| 여행 일기 작성 개수 | 방문 기록당 1개 | 확정 필요 |
| 회원 탈퇴 | 개인정보 제거, 여행 데이터 비공개 보존, 게시글·댓글 작성자 표시 변경 | 확정 |
| 알림 방식 | REST Polling | 권장 |
| 이미지 저장소 | 개발 환경 로컬, 운영 환경 별도 검토 | 확정 필요 |
| 배포 방식 | Docker Compose | 권장 |
| RAG Vector Store | 추가 기능 구현 시 결정 | 보류 |

권장안은 확정된 비즈니스 정책과 구분한다.

---

## 16. 핵심 통합 테스트 명세

| TC ID | 테스트 항목 | 예상 결과 |
|---|---|---|
| TC-001 | 정상 회원가입 | 회원 및 여행섬 생성 |
| TC-002 | 여행섬 생성 실패 | 회원가입 롤백 |
| TC-003 | 중복 아이디 가입 | 가입 실패 |
| TC-004 | 정상 로그인 | Access Token 및 Cookie 발급 |
| TC-005 | 토큰 재발급 | 신규 토큰 발급 |
| TC-006 | 로그아웃 후 재발급 | 실패 |
| TC-007 | 비회원 챗봇 호출 | 인증 오류 |
| TC-008 | 회원 챗봇 호출 | 정상 응답 |
| TC-009 | 타인 AI 대화 조회 | 접근 거부 |
| TC-010 | 여행 시작 4일 전 | 모니터링 제외 |
| TC-011 | 여행 시작 3일 전 | 모니터링 포함 |
| TC-012 | 강수확률 69% | 강수 기준 미충족 |
| TC-013 | 강수확률 70% | 일정 영향 검토 |
| TC-014 | 이전 예보 없이 강수확률 80% | 현재 위험 검토 |
| TC-015 | 동일 위험 반복 감지 | 중복 제안 미생성 |
| TC-016 | 날씨 API 실패 | 기존 정상 예보 유지 |
| TC-017 | AI 응답 검증 실패 | 실제 일정 유지 |
| TC-018 | AI 제안 생성 | 기존 일정 유지 |
| TC-019 | 정상 AI 제안 승인 | 실제 일정 반영 |
| TC-020 | AI 제안 거절 | 기존 일정 유지 |
| TC-021 | 오래된 제안 승인 | 버전 충돌 |
| TC-022 | 동일 제안 동시 승인 | 한 번만 반영 |
| TC-023 | 거리 200m, 정확도 100m | 방문 인증 성공 |
| TC-024 | 거리 201m | 방문 인증 실패 |
| TC-025 | 정확도 101m | 방문 인증 실패 |
| TC-026 | 최초 관광지 방문 | 보상 지급 |
| TC-027 | 동일 관광지 재방문 | 추가 보상 없음 |
| TC-028 | 동일 requestKey 재요청 | 중복 방문 및 보상 없음 |
| TC-029 | 동일 관광지 동시 방문 | 보상 한 번 지급 |
| TC-030 | 보상 저장 실패 | 방문 관련 트랜잭션 롤백 |
| TC-031 | 타인 오브젝트 배치 | 저장 실패 |
| TC-032 | 격자 범위 초과 | 저장 실패 |
| TC-033 | 오브젝트 충돌 | 저장 실패 |
| TC-034 | 동일 오브젝트 중복 배치 | 저장 실패 |
| TC-035 | 정상 전체 배치 저장 | 저장 성공 및 버전 증가 |
| TC-036 | 일부 배치 데이터 오류 | 전체 저장 실패 |
| TC-037 | 여행섬 동시 저장 | 버전 충돌 |
| TC-038 | 여행섬 재접속 | 기존 배치 복원 |
| TC-039 | 방문 기록 없이 일기 작성 | 작성 실패 |
| TC-040 | 오브젝트 추억 조회 | 연결 방문 및 일기 조회 |
| TC-041 | 타인 비공개 여행섬 조회 | 접근 거부 |
| TC-042 | 타인 비공개 여행 일기 조회 | 접근 거부 |
| TC-043 | Q&A 질문 등록 및 삭제 | 정상 처리 |
| TC-044 | Q&A 답변 등록 및 삭제 | 정상 처리 |
| TC-045 | 비밀번호 재설정 토큰 재사용 | 실패 |
| TC-046 | 회원 탈퇴 | 확정된 탈퇴 정책에 따라 처리 |

GPS 경계값 테스트는 서버 거리 계산 결과를 제어할 수 있는 테스트 데이터로 수행한다.

---

## 17. 개발 착수 체크리스트

### 17.1 설계 문서

- [ ] 비즈니스 정책 최종 확인
- [ ] 요구사항 명세서 v1.1 통합
- [ ] 기능 명세서 v1.1 통합
- [ ] 요구사항 및 기능 ID 연결 확인
- [ ] ERDCloud 최종 반영
- [ ] MySQL DDL 최종 반영
- [ ] Redis 설계 최종 확인
- [ ] OpenAPI v1.1 반영
- [ ] API 요청 및 응답 DTO 확인
- [ ] 시스템 아키텍처 확인

### 17.2 개발 환경

- [ ] Java 및 Spring Boot 버전 확정
- [ ] Spring AI 호환성 확인
- [ ] MySQL 실행
- [ ] Redis 실행
- [ ] Vue 및 Vite 실행
- [ ] 환경변수 예시 파일 작성
- [ ] .gitignore 확인
- [ ] GitHub 협업 권한 확인
- [ ] Branch 및 Commit 규칙 확정
- [ ] 외부 API Key 발급 및 연결 확인

### 17.3 데이터베이스

- [ ] 전체 DDL 실행 성공
- [ ] FK 생성 오류 없음
- [ ] UNIQUE 제약조건 확인
- [ ] 초기 지역 및 관광지 유형 데이터 삽입
- [ ] 관광지 데이터 수집
- [ ] 실내외 분류 데이터 확보
- [ ] 오브젝트 기본 데이터 삽입
- [ ] 관광지별 보상 규칙 삽입
- [ ] 테스트 데이터 구성

### 17.4 API

- [ ] OpenAPI Import 성공
- [ ] Swagger UI 접속
- [ ] API Base URL 통일
- [ ] 공통 응답 형식 확정
- [ ] 공통 오류 코드 확정
- [ ] 인증 방식 확정
- [ ] API별 담당자 지정
- [ ] 프론트엔드 Mock 응답 준비

### 17.5 UI

- [ ] 공통 디자인 시스템 확정
- [ ] 메인 화면 설계
- [ ] 로그인 및 회원가입 설계
- [ ] 관광지 검색 화면 설계
- [ ] 여행 계획 화면 설계
- [ ] AI 플래너 화면 설계
- [ ] 챗봇 UI 설계
- [ ] AI 변경 비교 화면 설계
- [ ] GPS 방문 인증 화면 설계
- [ ] 여행섬 화면 설계
- [ ] 여행 일기 화면 설계
- [ ] 반응형 UI 기준 확정

---

## 18. 개발 완료 기준

### Definition of Done

각 기능은 다음 조건을 충족한 경우 개발 완료로 처리한다.

- 요구사항 명세서의 기능 조건을 충족한다.
- 기능 명세서의 정상 및 예외 흐름을 구현한다.
- API 명세서와 실제 요청 및 응답이 일치한다.
- 데이터베이스 제약조건을 준수한다.
- 인증 및 소유권 검증을 수행한다.
- 핵심 비즈니스 로직의 테스트가 통과한다.
- 프론트엔드 연동이 완료된다.
- 오류 발생 시 적절한 사용자 안내를 제공한다.
- 코드 리뷰 및 통합 Branch 반영이 완료된다.
- 변경된 설계 문서를 최신 상태로 유지한다.

---

## 19. 최종 검토 결과

| 검토 영역 | 설계 상태 | 실제 검증 |
|---|---|---|
| 비즈니스 정책 | 주요 정책 확정 | 세부 정책 확인 필요 |
| 요구사항 | 보완안 작성 | 원본 통합 필요 |
| 기능 명세 | 보완안 작성 | API 대조 필요 |
| ERD 및 DB | 보완 방향 정의 | 실제 DDL 검증 필요 |
| Redis | 저장 정책 정의 | 실행 테스트 필요 |
| API | 보완 방향 정의 | OpenAPI 통합 필요 |
| 아키텍처 | 설계안 작성 | 개발 환경 확인 필요 |
| 테스트 | 핵심 시나리오 정의 | 구현 후 실행 필요 |

현재 설계는 MyRealSsafy의 기본 여행 서비스와 AI 능동형 여행 플래너, GPS 방문 인증, 최초 방문 보상, 여행섬 꾸미기 및 여행 기록 기능을 구현할 수 있는 구조로 구성되어 있다.

설계 문서 간 주요 충돌 사항을 정리하였으며, 실제 ERD 및 OpenAPI 반영과 개발 환경 검증을 완료한 후 최종 개발 기준선을 확정한다.

이후 신규 기능 추가보다 P0 기능 구현 및 핵심 사용자 시나리오의 안정적인 동작을 우선한다.