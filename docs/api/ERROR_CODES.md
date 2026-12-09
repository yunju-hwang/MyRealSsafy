# MyRealSSAFY 오류 코드

## 공통 오류 응답

```json
{
  "success": false,
  "code": "PLAN_VERSION_CONFLICT",
  "message": "여행 계획이 다른 요청에 의해 변경되었습니다.",
  "data": null,
  "timestamp": "2026-12-07T12:00:00+09:00",
  "path": "/api/v1/plans/1"
}
```

- HTTP 상태는 전송 계층 의미를, `code`는 클라이언트 분기용 안정적인 식별자를 나타낸다.
- 사용자 표시 문구는 변경될 수 있으므로 프론트엔드는 `message`가 아닌 `code`로 분기한다.
- 검증 오류의 필드 상세는 구현 시 `data.errors[]` 확장을 허용한다.

## 코드 목록

| 코드 | HTTP | 의미 |
|---|---:|---|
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

## 핵심 처리 규칙

### 멱등성과 동시성

- `POST /visits`는 `requestKey`를 회원 범위에서 멱등 키로 사용한다. 동일 요청 재전송은 최초 결과를 반환하고, 같은 키로 내용이 다르면 `REQUEST_KEY_CONFLICT`다.
- AI 제안 승인은 `baseVersion`을 검사한다. 일정이 이미 변경되었다면 `PLAN_VERSION_CONFLICT`다.
- 여행섬 전체 저장은 현재 `version`을 검사하고 성공 시 1 증가시킨다. 불일치하면 `VERSION_CONFLICT`이며 부분 저장하지 않는다.
- 최초 방문 보상은 방문 기록, 보상 이력, 회원 오브젝트 생성을 하나의 트랜잭션으로 처리한다. 재방문은 정상 방문으로 기록하되 보상은 지급하지 않는다.

### 인증 쿠키

- Access Token 오류·만료는 각각 `UNAUTHORIZED`, `ACCESS_TOKEN_EXPIRED`로 구분한다.
- Refresh Token은 HttpOnly Cookie에서 읽고 Redis 상태와 대조한다. 없음·불일치·만료는 `REFRESH_TOKEN_INVALID`다.
- 로그아웃 시 Redis 세션을 폐기하고 동일 쿠키를 즉시 만료시킨다.

### GPS

- 좌표 범위 오류는 `INVALID_LOCATION`, 거리 초과는 `VISIT_OUT_OF_RANGE`, 측정 정확도 미달은 `GPS_ACCURACY_LOW`다.
- 실제 허용 반경·정확도 수치는 아직 확정되지 않았으므로 환경 설정으로 관리한다.

### AI

- AI 일정 생성과 메시지 응답은 동기 호출이다. 제한 시간 초과는 `AI_TIMEOUT`, 구조화 응답 검증 실패는 `AI_RESPONSE_INVALID`다.
- 제안은 `PENDING`일 때만 승인/거절할 수 있다. 승인 전에는 실제 일정 테이블을 변경하지 않는다.

### 여행섬 배치

- 요청의 `placements` 배열은 차분이 아니라 최종 전체 상태다. 서버는 검증 후 기존 상태를 원자적으로 교체한다.
- 소유권, 중복 배치, 격자 경계, 회전 가능 여부, 충돌을 모두 검증한 뒤 저장한다. 하나라도 실패하면 전체 롤백한다.

## 미확정 사항

오류 코드 자체는 계약 초안으로 사용할 수 있지만 GPS 수치, AI 제한 시간, 파일 업로드 제한, 외부 API 재시도 정책은 팀 합의 후 확정해야 한다.


관리자 오브젝트·보상 규칙 충돌은 409로 반환한다.

| 오류 코드 | 조건 |
|---|---|
| `OBJECT_CODE_CONFLICT` | 동일 오브젝트 코드가 이미 존재 |
| `OBJECT_GEOMETRY_IN_USE` | 획득된 오브젝트의 격자 크기 또는 회전 설정 변경 |
| `REWARD_RULE_CONFLICT` | 해당 관광지 또는 유형의 최초 방문 보상 규칙 중복 |
| `REWARD_RULE_IN_USE` | 지급 이력이 있는 규칙의 대상 또는 지급 오브젝트 변경 |
