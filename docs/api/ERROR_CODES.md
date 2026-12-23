# TRIPBIT 오류 코드 명세

[메인 README](../../README.md) · [API 명세](API_SPEC.md)

현재 구현에서 반환하는 코드를 우선하며, 아래는 기존 계약의 오류 식별자 목록이다. 설계 당시 코드가 모두 현재 구현에 사용되는 것은 아니다.

| 코드 | HTTP | 의미 |
|---|---|---|
| `COMMON_INVALID_REQUEST` | 400 | 요청 값 또는 형식이 올바르지 않음 |
| `VALIDATION_FAILED` | 400 | 입력값 검증 실패 |
| `UNAUTHORIZED` | 401 | 인증 정보 없음 또는 Access Token 오류 |
| `ACCESS_TOKEN_EXPIRED` | 401 | Access Token 만료 |
| `REFRESH_TOKEN_INVALID` | 401 | Refresh Token 없음·불일치·만료 |
| `FORBIDDEN` | 403 | 권한 없음 |
| `RESOURCE_NOT_FOUND` | 404 | 리소스 없음 |
| `METHOD_NOT_ALLOWED` | 405 | 지원하지 않는 HTTP 메서드 |
| `CONFLICT` | 409 | 현재 상태와 충돌 |
| `OPTIMISTIC_LOCK_CONFLICT` | 409 | 버전 충돌 |
| `INTERNAL_SERVER_ERROR` | 500 | 서버 내부 오류 |
| `EXTERNAL_API_ERROR` | 502 | 외부 API 호출 실패 |
| `AI_TIMEOUT` | 504 | 동기 AI 처리 시간 초과 |
| `DUPLICATE_LOGIN_ID` | 409 | 로그인 ID 중복 |
| `DUPLICATE_EMAIL` | 409 | 이메일 중복 |
| `DUPLICATE_NICKNAME` | 409 | 닉네임 중복 |
| `INVALID_CREDENTIALS` | 401 | 아이디 또는 비밀번호 불일치 |
| `MEMBER_NOT_FOUND` | 404 | 회원 없음 |
| `MEMBER_SUSPENDED` | 403 | 정지 회원 |
| `ATTRACTION_NOT_FOUND` | 404 | 관광지 없음 |
| `BOOKMARK_ALREADY_EXISTS` | 409 | 이미 찜한 관광지 |
| `REGION_NOT_FOUND` | 404 | 여행 지역 없음 |
| `EXPENSE_NOT_FOUND` | 404 | 여행 계획 내 경비 없음 |
| `PLAN_NOT_FOUND` | 404 | 여행 계획 없음 |
| `PLAN_FORBIDDEN` | 403 | 여행 계획 소유권 없음 |
| `PLAN_STATUS_CONFLICT` | 409 | 허용하지 않는 여행 상태 전환 또는 시작일 이전 시작 요청 |
| `PLAN_VERSION_CONFLICT` | 409 | 여행 계획 버전 불일치 |
| `PLAN_DAY_NOT_FOUND` | 404 | 여행 계획에 해당 일차 없음 |
| `PLAN_ITEM_NOT_FOUND` | 404 | 여행 계획에 해당 세부 일정 없음 |
| `PLAN_ITEM_HAS_VISIT` | 409 | 방문 기록이 연결된 일정의 삭제 또는 방문 완료 일정의 순서 변경 제한 |
| `INVALID_PLAN_ITEM_TIME` | 422 | 세부 일정 시각 오류 |
| `ROUTE_TOO_FEW_STOPS` | 422 | 경로 비교에 필요한 관광지 부족 |
| `ROUTE_COORDINATES_MISSING` | 422 | 관광지 좌표 누락 |
| `INVALID_VISIT_ORDER` | 422 | 세부 일정 방문 순서 오류 |
| `PLAN_DATE_CONFLICT` | 409 | 일정 또는 메모가 있는 날짜를 계획 기간에서 제외할 수 없음 |
| `INVALID_PLAN_DATE_RANGE` | 422 | 여행 시작·종료일 오류 |
| `AI_CONVERSATION_NOT_FOUND` | 404 | AI 대화 없음 |
| `AI_CONVERSATION_CHANGED` | 409 | 다른 플래너 메시지가 먼저 저장됨 |
| `AI_CONVERSATION_TYPE_UNSUPPORTED` | 422 | 조건 수집은 플래너 대화에서만 지원 |
| `INVALID_PLANNER_CONDITIONS` | 422 | 여행 조건 값 오류 |
| `AI_INSUFFICIENT_ATTRACTIONS` | 422 | 여행 날짜별 관광지 후보 부족 |
| `AI_SUGGESTION_TYPE_UNSUPPORTED` | 422 | 해당 AI 제안 유형을 요청한 작업에서 지원하지 않음 |
| `AI_SUGGESTION_NOT_FOUND` | 404 | AI 제안 없음 |
| `AI_SUGGESTION_NOT_PENDING` | 409 | 대기 상태가 아닌 AI 제안 |
| `AI_SUGGESTION_PLAN_STATE_CONFLICT` | 409 | 날씨 변경을 적용할 수 없는 여행 계획 상태 |
| `AI_SUGGESTION_ITEM_STATE_CONFLICT` | 409 | 방문 예정 상태가 아니거나 방문 기록이 있는 일정 |
| `AI_SUGGESTION_EXPIRED` | 410 | AI 제안 만료 |
| `AI_SUGGESTION_INVALID` | 422 | 저장된 제안 일정의 형식 또는 범위 오류 |
| `AI_RESPONSE_INVALID` | 502 | AI 응답 구조 오류 |
| `INVALID_LOCATION` | 400 | 위도·경도 형식 오류 |
| `GPS_ACCURACY_LOW` | 422 | GPS 정확도 기준 미달 |
| `VISIT_OUT_OF_RANGE` | 422 | 방문 인증 반경 초과 |
| `REQUEST_KEY_CONFLICT` | 409 | 동일 요청 키의 내용 불일치 |
| `VISIT_NOT_FOUND` | 404 | 방문 인증 없음 |
| `REWARD_GRANT_FAILED` | 500 | 보상 지급 트랜잭션 실패 |
| `MEMBER_OBJECT_NOT_FOUND` | 404 | 보유 오브젝트 없음 |
| `ISLAND_NOT_FOUND` | 404 | 여행섬 없음 |
| `ISLAND_PRIVATE` | 403 | 비공개 여행섬 |
| `VERSION_CONFLICT` | 409 | 여행섬 버전 불일치 |
| `OBJECT_NOT_OWNED` | 403 | 본인 소유 오브젝트가 아님 |
| `DUPLICATE_PLACEMENT` | 422 | 오브젝트 중복 배치 |
| `OBJECT_OUT_OF_BOUNDS` | 422 | 섬 격자 범위 밖 배치 |
| `OBJECT_COLLISION` | 422 | 오브젝트 배치 충돌 |
| `INVALID_ROTATION` | 422 | 허용되지 않은 회전값 |
| `RECORD_REQUIRES_VISIT` | 422 | GPS 인증 없는 여행 일기 요청 |
| `RECORD_ALREADY_EXISTS` | 409 | 해당 방문의 일기가 이미 존재 |
| `RECORD_NOT_FOUND` | 404 | 여행 일기 없음 |
| `POST_NOT_FOUND` | 404 | 게시글 없음 |
| `COMMENT_NOT_FOUND` | 404 | 댓글 없음 |
| `NOTICE_NOT_FOUND` | 404 | 공지 없음 |
| `NOTIFICATION_NOT_FOUND` | 404 | 알림 없음 |
