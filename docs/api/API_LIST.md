# MyRealSSAFY API 목록

- 기준: OpenAPI 3.0.3 / Base URL `/api/v1`
- 전체 Endpoint: **102개** / 도메인: **17개**
- 인증: JWT Access Token + Redis Refresh Token(HttpOnly Cookie)
- 목록 조회: offset pagination(`page`, `size`, `sort`)
- AI 일정 생성: 동기 응답
- 여행섬 배치: 전체 상태 일괄 저장 + version 낙관적 잠금

## 확정 비즈니스 규칙

1. 회원당 여행섬은 1개다.
2. 관광지 최초 방문에만 보상을 지급한다.
3. AI 일정 변경은 사용자 승인 후 실제 일정에 반영한다.
4. 여행 일기는 GPS 인증 이후 작성하며 방문 인증당 1개다.
5. 획득 오브젝트는 개별 `memberObjectId`로 관리한다.
6. 여행섬은 기본 비공개다.
7. 여행섬 배치는 전체 최종 상태를 한 트랜잭션으로 저장한다.
8. Refresh Token은 MySQL이 아닌 Redis에 저장하고 HttpOnly Cookie로 전달한다.

## 도메인별 개수

| 도메인 | 개수 |
|---|---:|
| Auth | 6 |
| Member | 6 |
| Attraction | 5 |
| Bookmark | 3 |
| Travel Plan | 16 |
| AI Planner | 10 |
| Visit | 3 |
| Reward | 2 |
| Inventory | 2 |
| Island | 5 |
| Travel Record | 7 |
| Hot Place | 5 |
| Community | 11 |
| Notice | 2 |
| Notification | 3 |
| Admin | 14 |
| External | 2 |

## 전체 API

| ID | 도메인 | Method | Endpoint | 기능 | 권한 | 우선순위 | 관련 저장소 |
|---|---|---|---|---|---|---|---|
| AUTH-001 | Auth | POST | `/auth/signup` | 회원가입 | PUBLIC | P0 | members, member_preferences |
| AUTH-002 | Auth | POST | `/auth/login` | 로그인 및 토큰 발급 | PUBLIC | P0 | members, Redis |
| AUTH-003 | Auth | POST | `/auth/refresh` | Access Token 재발급 | REFRESH | P0 | Redis |
| AUTH-004 | Auth | POST | `/auth/logout` | 로그아웃 | USER | P0 | Redis |
| AUTH-005 | Auth | GET | `/auth/social/{provider}/authorize` | 소셜 로그인 인가 URL 조회 | PUBLIC | P2 | social_accounts |
| AUTH-006 | Auth | GET | `/auth/social/{provider}/callback` | 소셜 로그인 콜백 | PUBLIC | P2 | members, social_accounts, Redis |
| MEM-001 | Member | GET | `/members/me` | 내 회원 정보 조회 | USER | P0 | members |
| MEM-002 | Member | PATCH | `/members/me` | 내 회원 정보 수정 | USER | P0 | members |
| MEM-003 | Member | DELETE | `/members/me` | 회원 탈퇴 | USER | P1 | members, Redis |
| MEM-004 | Member | GET | `/members/me/preferences` | 내 여행 취향 조회 | USER | P0 | member_preferences |
| MEM-005 | Member | PUT | `/members/me/preferences` | 내 여행 취향 전체 저장 | USER | P0 | member_preferences |
| MEM-006 | Member | GET | `/members/{memberId}` | 공개 회원 프로필 조회 | PUBLIC | P2 | members |
| ATT-001 | Attraction | GET | `/regions` | 지역 목록 조회 | PUBLIC | P0 | regions |
| ATT-002 | Attraction | GET | `/attraction-types` | 관광지 유형 목록 조회 | PUBLIC | P0 | attraction_types |
| ATT-003 | Attraction | GET | `/attractions` | 관광지 검색 | PUBLIC | P0 | attractions, attraction_images, bookmarks |
| ATT-004 | Attraction | GET | `/attractions/{attractionId}` | 관광지 상세 조회 | PUBLIC | P0 | attractions, attraction_images |
| ATT-005 | Attraction | GET | `/attractions/nearby` | 주변 관광지 조회 | PUBLIC | P1 | attractions |
| ATT-NEWS | Attraction | GET | `/tourism-news` | 관광 뉴스 목록 조회 | PUBLIC | P3 | tourism_news |
| BMK-001 | Bookmark | GET | `/bookmarks` | 내 찜 목록 조회 | USER | P0 | bookmarks, attractions |
| BMK-002 | Bookmark | POST | `/attractions/{attractionId}/bookmark` | 관광지 찜 | USER | P0 | bookmarks |
| BMK-003 | Bookmark | DELETE | `/attractions/{attractionId}/bookmark` | 관광지 찜 해제 | USER | P0 | bookmarks |
| PLN-001 | Travel Plan | POST | `/plans` | 여행 계획 생성 | USER | P0 | travel_plans, travel_days, travel_plan_items |
| PLN-002 | Travel Plan | GET | `/plans` | 내 여행 계획 목록 조회 | USER | P0 | travel_plans |
| PLN-003 | Travel Plan | GET | `/plans/{planId}` | 여행 계획 상세 조회 | USER | P0 | travel_plans, travel_days, travel_plan_items |
| PLN-004 | Travel Plan | PATCH | `/plans/{planId}` | 여행 계획 기본 정보 수정 | OWNER | P0 | travel_plans |
| PLN-005 | Travel Plan | DELETE | `/plans/{planId}` | 여행 계획 삭제 | OWNER | P1 | travel_plans |
| PLN-006 | Travel Plan | POST | `/plans/{planId}/days` | 여행 일차 추가 | OWNER | P1 | travel_days |
| PLN-007 | Travel Plan | PATCH | `/plans/{planId}/days/{dayId}` | 여행 일차 수정 | OWNER | P1 | travel_days |
| PLN-008 | Travel Plan | DELETE | `/plans/{planId}/days/{dayId}` | 여행 일차 삭제 | OWNER | P1 | travel_days |
| PLN-009 | Travel Plan | POST | `/plans/{planId}/days/{dayId}/items` | 세부 일정 추가 | OWNER | P0 | travel_plan_items |
| PLN-010 | Travel Plan | PATCH | `/plans/{planId}/items/{itemId}` | 세부 일정 수정 | OWNER | P0 | travel_plan_items |
| PLN-011 | Travel Plan | DELETE | `/plans/{planId}/items/{itemId}` | 세부 일정 삭제 | OWNER | P0 | travel_plan_items |
| PLN-012 | Travel Plan | PUT | `/plans/{planId}/items/order` | 세부 일정 순서 일괄 변경 | OWNER | P1 | travel_plan_items |
| PLN-013 | Travel Plan | GET | `/plans/{planId}/expenses` | 여행 경비 목록 조회 | OWNER | P1 | travel_expenses |
| PLN-014 | Travel Plan | POST | `/plans/{planId}/expenses` | 여행 경비 등록 | OWNER | P1 | travel_expenses |
| PLN-015 | Travel Plan | PATCH | `/plans/{planId}/expenses/{expenseId}` | 여행 경비 수정 | OWNER | P1 | travel_expenses |
| PLN-016 | Travel Plan | DELETE | `/plans/{planId}/expenses/{expenseId}` | 여행 경비 삭제 | OWNER | P1 | travel_expenses |
| AI-001 | AI Planner | POST | `/ai/conversations` | AI 대화 생성 | USER | P0 | ai_conversations |
| AI-002 | AI Planner | GET | `/ai/conversations` | AI 대화 목록 조회 | USER | P1 | ai_conversations |
| AI-003 | AI Planner | GET | `/ai/conversations/{conversationId}` | AI 대화 및 메시지 조회 | OWNER | P0 | ai_conversations, ai_messages |
| AI-004 | AI Planner | DELETE | `/ai/conversations/{conversationId}` | AI 대화 삭제 | OWNER | P1 | ai_conversations, ai_messages |
| AI-005 | AI Planner | POST | `/ai/conversations/{conversationId}/messages` | AI 메시지 전송 및 동기 응답 | OWNER | P0 | ai_messages |
| AI-006 | AI Planner | POST | `/ai/plan-suggestions` | AI 여행 일정 동기 생성 | USER | P0 | ai_plan_suggestions |
| AI-007 | AI Planner | GET | `/ai/plan-suggestions` | AI 일정 제안 목록 조회 | USER | P1 | ai_plan_suggestions |
| AI-008 | AI Planner | GET | `/ai/plan-suggestions/{suggestionId}` | AI 일정 제안 상세 조회 | OWNER | P0 | ai_plan_suggestions |
| AI-009 | AI Planner | POST | `/ai/plan-suggestions/{suggestionId}/approve` | AI 일정 제안 승인 및 반영 | OWNER | P0 | ai_plan_suggestions, travel_plans, travel_days, travel_plan_items |
| AI-010 | AI Planner | POST | `/ai/plan-suggestions/{suggestionId}/reject` | AI 일정 제안 거절 | OWNER | P0 | ai_plan_suggestions |
| VST-001 | Visit | POST | `/visits` | GPS 방문 인증 및 최초 방문 보상 | USER | P0 | visit_records, attraction_rewards, reward_histories, member_objects |
| VST-002 | Visit | GET | `/visits` | 내 방문 인증 목록 조회 | USER | P1 | visit_records |
| VST-003 | Visit | GET | `/visits/{visitId}` | 방문 인증 상세 조회 | OWNER | P1 | visit_records |
| VST-004 | Visit | GET | `/visits/statistics` | 내 방문 지도 및 통계 조회 | USER | P1 | visit_records, attractions, regions, member_objects |
| RWD-001 | Reward | GET | `/rewards/history` | 내 보상 이력 조회 | USER | P1 | reward_histories, island_objects |
| RWD-002 | Reward | GET | `/attractions/{attractionId}/reward` | 관광지 보상 미리보기 | USER | P1 | attraction_rewards, island_objects |
| INV-001 | Inventory | GET | `/inventory/objects` | 내 오브젝트 인벤토리 조회 | USER | P0 | member_objects, island_objects, island_placements |
| INV-002 | Inventory | GET | `/inventory/objects/{memberObjectId}` | 보유 오브젝트 상세·추억 조회 | OWNER | P1 | member_objects, reward_histories, visit_records, travel_records |
| ISL-001 | Island | GET | `/islands/me` | 내 여행섬 조회 | USER | P0 | islands, island_placements |
| ISL-002 | Island | PATCH | `/islands/me` | 내 여행섬 정보 수정 | OWNER | P0 | islands |
| ISL-003 | Island | PUT | `/islands/me/placements` | 여행섬 전체 배치 일괄 저장 | OWNER | P0 | islands, island_placements, member_objects |
| ISL-004 | Island | GET | `/islands/{islandId}` | 공개 여행섬 조회 | PUBLIC | P1 | islands, island_placements |
| ISL-005 | Island | GET | `/members/{memberId}/island` | 회원 공개 여행섬 조회 | PUBLIC | P1 | islands, island_placements |
| REC-001 | Travel Record | POST | `/visits/{visitId}/records` | 방문 인증 기반 여행 일기 작성 | OWNER | P0 | travel_records, travel_photos |
| REC-002 | Travel Record | GET | `/records` | 내 여행 일기 목록 조회 | USER | P1 | travel_records, travel_photos |
| REC-003 | Travel Record | GET | `/records/{recordId}` | 여행 일기 상세 조회 | PUBLIC | P1 | travel_records, travel_photos |
| REC-004 | Travel Record | PATCH | `/records/{recordId}` | 여행 일기 수정 | OWNER | P1 | travel_records, travel_photos |
| REC-005 | Travel Record | DELETE | `/records/{recordId}` | 여행 일기 삭제 | OWNER | P1 | travel_records, travel_photos |
| REC-006 | Travel Record | POST | `/records/{recordId}/photos` | 여행 일기 사진 등록 | OWNER | P1 | travel_photos |
| REC-007 | Travel Record | DELETE | `/records/{recordId}/photos/{photoId}` | 여행 일기 사진 삭제 | OWNER | P1 | travel_photos |
| REC-008 | Travel Record | POST | `/visits/{visitId}/records/draft` | AI 여행 일기 초안 생성 | OWNER | P2 | visit_records, attractions |
| HOT-001 | Hot Place | POST | `/hot-places` | 핫플레이스 등록 | USER | P1 | hot_places |
| HOT-002 | Hot Place | GET | `/hot-places` | 핫플레이스 목록 조회 | PUBLIC | P1 | hot_places |
| HOT-003 | Hot Place | GET | `/hot-places/{hotPlaceId}` | 핫플레이스 상세 조회 | PUBLIC | P1 | hot_places |
| HOT-004 | Hot Place | PATCH | `/hot-places/{hotPlaceId}` | 핫플레이스 수정 | OWNER | P1 | hot_places |
| HOT-005 | Hot Place | DELETE | `/hot-places/{hotPlaceId}` | 핫플레이스 삭제 | OWNER | P1 | hot_places |
| COM-001 | Community | POST | `/posts` | 게시글 작성 | USER | P1 | posts, post_images |
| COM-002 | Community | GET | `/posts` | 게시글 목록 조회 | PUBLIC | P1 | posts, post_likes, comments |
| COM-003 | Community | GET | `/posts/{postId}` | 게시글 상세 조회 | PUBLIC | P1 | posts, post_images |
| COM-004 | Community | PATCH | `/posts/{postId}` | 게시글 수정 | OWNER | P1 | posts, post_images |
| COM-005 | Community | DELETE | `/posts/{postId}` | 게시글 삭제 | OWNER | P1 | posts |
| COM-006 | Community | POST | `/posts/{postId}/comments` | 댓글 작성 | USER | P1 | comments |
| COM-007 | Community | GET | `/posts/{postId}/comments` | 댓글 목록 조회 | PUBLIC | P1 | comments |
| COM-008 | Community | PATCH | `/comments/{commentId}` | 댓글 수정 | OWNER | P1 | comments |
| COM-009 | Community | DELETE | `/comments/{commentId}` | 댓글 삭제 | OWNER | P1 | comments |
| COM-010 | Community | POST | `/posts/{postId}/like` | 게시글 좋아요 | USER | P1 | post_likes |
| COM-011 | Community | DELETE | `/posts/{postId}/like` | 게시글 좋아요 취소 | USER | P1 | post_likes |
| NTC-001 | Notice | GET | `/notices` | 공지사항 목록 조회 | PUBLIC | P1 | notices |
| NTC-002 | Notice | GET | `/notices/{noticeId}` | 공지사항 상세 조회 | PUBLIC | P1 | notices |
| NTF-001 | Notification | GET | `/notifications` | 내 알림 목록 조회 | USER | P1 | notifications |
| NTF-002 | Notification | PATCH | `/notifications/{notificationId}/read` | 알림 읽음 처리 | OWNER | P1 | notifications |
| NTF-003 | Notification | PATCH | `/notifications/read-all` | 모든 알림 읽음 처리 | USER | P1 | notifications |
| ADM-001 | Admin | GET | `/admin/members` | 회원 목록 조회 | ADMIN | P2 | members |
| ADM-002 | Admin | PATCH | `/admin/members/{memberId}/status` | 회원 상태 변경 | ADMIN | P2 | members |
| ADM-003 | Admin | POST | `/admin/attractions` | 관광지 등록 | ADMIN | P2 | attractions, attraction_images |
| ADM-004 | Admin | PATCH | `/admin/attractions/{attractionId}` | 관광지 수정 | ADMIN | P2 | attractions |
| ADM-005 | Admin | PATCH | `/admin/attractions/{attractionId}/active` | 관광지 활성 상태 변경 | ADMIN | P2 | attractions |
| ADM-006 | Admin | GET | `/admin/objects` | 오브젝트 마스터 목록 조회 | ADMIN | P1 | island_objects |
| ADM-007 | Admin | POST | `/admin/objects` | 오브젝트 마스터 등록 | ADMIN | P1 | island_objects |
| ADM-008 | Admin | PATCH | `/admin/objects/{objectId}` | 오브젝트 마스터 수정 | ADMIN | P1 | island_objects |
| ADM-009 | Admin | GET | `/admin/reward-rules` | 보상 규칙 목록 조회 | ADMIN | P1 | attraction_rewards |
| ADM-010 | Admin | POST | `/admin/reward-rules` | 보상 규칙 등록 | ADMIN | P1 | attraction_rewards |
| ADM-011 | Admin | PATCH | `/admin/reward-rules/{rewardId}` | 보상 규칙 수정 | ADMIN | P1 | attraction_rewards |
| ADM-012 | Admin | POST | `/admin/notices` | 공지사항 등록 | ADMIN | P1 | notices |
| ADM-013 | Admin | PATCH | `/admin/notices/{noticeId}` | 공지사항 수정 | ADMIN | P1 | notices |
| ADM-014 | Admin | DELETE | `/admin/notices/{noticeId}` | 공지사항 삭제 | ADMIN | P1 | notices |
| ADM-015 | Admin | GET | `/admin/visits` | 방문 인증 이력 조회 | ADMIN | P2 | visit_records, reward_histories |
| ADM-016 | Admin | GET | `/admin/reward-histories` | 보상 지급 이력 조회 | ADMIN | P2 | reward_histories, island_objects |
| EXT-001 | External | GET | `/external/weather` | 좌표·일자 기반 날씨 조회 | USER | P1 | external weather API, Redis cache |
| EXT-002 | External | POST | `/external/routes` | 관광지 간 경로 조회 | USER | P1 | external route API, Redis cache |

## 권한 표기

- `PUBLIC`: 인증 없이 호출 가능
- `USER`: 로그인 회원
- `OWNER`: 로그인 + 대상 리소스 소유권 확인
- `ADMIN`: 관리자 권한
- `REFRESH`: HttpOnly Refresh Token 쿠키 필요

## 구현 우선순위

- `P0`: 핵심 사용자 흐름 및 데이터 무결성에 필수
- `P1`: MVP 완성도와 운영에 필요
- `P2`: 확장·관리 기능

## 가정 및 미확정 사항

- GPS 인증 반경과 허용 정확도 수치는 미확정이다. 서버 설정값으로 둔다.
- AI 동기 요청의 타임아웃·회원별 쿼터는 미확정이다.
- 이미지 업로드 저장소와 최대 파일 크기는 미확정이다. 현재 계약은 업로드 완료 URL을 받는다.
- 소셜 제공자, 날씨 API, 경로 API 공급자는 미확정이다.
- Production URL은 `https://api.example.com` placeholder다.
- 커뮤니티의 Q&A 답변 채택, 섬 좋아요, 업적은 v2 ERD에 확정 컬럼/테이블이 없어 이번 계약에서 제외했다.
- 기존 첨부 SQL은 32개 테이블·Refresh Token MySQL 테이블을 포함한 구버전이었다. 본 계약은 후속 대화의 33-table v2(Refresh Token Redis, `attraction_rewards`)를 우선한다.

## 검증 범위

OpenAPI 문법과 로컬 `$ref`, operationId 중복, path parameter 일치를 정적 검증한다. Apidog 실제 Import는 별도 수행 전까지 검증 완료로 간주하지 않는다.


### 관광지 탐색 화면 연동

`/explore`는 지역·유형 선택지를 `GET /regions`, `GET /attraction-types`에서 읽는다. `GET /attractions`에 키워드와 선택한 `regionId`, `typeId`를 전달하고 `page`, `size=12`로 페이지를 나눈다. 목록이나 지도 핀에서 관광지를 선택하면 `GET /attractions/{attractionId}`에서 상세 정보를 읽는다.

백엔드는 MySQL에 수집한 한국관광공사 TourAPI 데이터를 조회한다. 화면의 사진은 응답의 `thumbnailUrl`을 사용하며 개략도는 현재 검색 페이지의 위도·경도를 기준으로 핀을 표시한다.


### AI 항로 설계소 화면 연동

`/planner`에서 로그인한 회원은 선택한 지역의 `regionId`, 시작일, 종료일, 인원, 예산, 이동수단, 취향과 기타 요청을 `POST /ai/plan-suggestions`로 보낸다. 시작일과 종료일이 있는 최대 7일 여행을 지원한다. 당일치기는 달력에서 고른 날짜를 시작일과 종료일에 동일하게 전달한다. 화면은 응답의 `proposedPlan.days`에 있는 관광지를 일차별 타임라인에 표시하고, 선택 일차의 `GET /attractions/{attractionId}` 응답 좌표로 경로 개략도를 구성한다.

사용자가 내 여행에 담기를 선택하면 `POST /ai/plan-suggestions/{suggestionId}/approve`로 제안을 승인한다. `/trips?server=1`은 `GET /plans`의 목록을 표시하며, 승인으로 받은 `planId`의 상세 화면은 `GET /plans/{planId}`를 호출한다.
