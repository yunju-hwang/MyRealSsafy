# MyRealSsafy API 명세서 v1.1 보완 내역

## 1. 문서 정보

| 항목 | 내용 |
|---|---|
| 프로젝트명 | MyRealSsafy |
| 문서명 | API 명세서 보완 내역 |
| 파일명 | api-v1.1.md |
| 문서 버전 | v1.1 |
| 작성일 | 2026.12.07 |
| 기준 명세 | OpenAPI 3.0.3 |
| 기존 API 수 | 102개 |
| 기존 도메인 수 | 17개 |
| Base URL | /api/v1 |
| API 설계 방식 | REST API |
| 데이터 형식 | JSON |
| 인증 방식 | JWT + Redis Refresh Token |
| API 문서화 | Swagger, Apidog |
| 관련 문서 | requirements-v1.1.md, functional-specification-v1.1.md, database-v1.1.md, redis-specification.md |

### 1.1 작성 목적

- 확정된 비즈니스 정책을 API 계약에 반영한다.
- 기존 기능 명세서와 OpenAPI의 경로 불일치를 해소한다.
- 누락된 필수 API를 보완한다.
- 프론트엔드와 백엔드의 요청 및 응답 형식을 통일한다.
- API별 권한, 데이터 검증, 예외 처리 기준을 정의한다.

### 1.2 적용 원칙

- 기존 API ID와 경로를 최대한 유지한다.
- 신규 API는 기존 ID와 중복되지 않도록 추가한다.
- 기존 OpenAPI에 정의된 Request Schema를 우선 확인한다.
- 본 문서의 DTO는 v1.1 변경 계약안으로 사용한다.
- 변경되지 않은 API는 기존 OpenAPI 명세를 유지한다.
- API 문서 변경 버전과 URL 버전은 별도로 관리한다.
- 문서 버전이 v1.1로 변경되더라도 Base URL은 /api/v1을 유지한다.

---

## 2. 공통 API 규칙

### 2.1 기본 규칙

| 항목 | 규칙 |
|---|---|
| Base URL | /api/v1 |
| Content-Type | application/json |
| 파일 업로드 | multipart/form-data |
| 문자 인코딩 | UTF-8 |
| JSON 필드명 | camelCase |
| DB 컬럼명 | snake_case |
| 식별자 | Long |
| 날짜 | yyyy-MM-dd |
| 시간 | HH:mm:ss |
| 날짜 및 시각 | ISO 8601 |
| 서비스 표시 시간대 | Asia/Seoul |
| 금액 | KRW |
| 거리 | meter |
| GPS 정확도 | meter |
| 강수확률 | 0~100 |
| 격자 좌표 | 0부터 시작하는 정수 |

### 2.2 HTTP Method

| Method | 목적 |
|---|---|
| GET | 리소스 조회 |
| POST | 리소스 생성 및 명시적 작업 실행 |
| PUT | 리소스 전체 상태 교체 |
| PATCH | 리소스 일부 수정 |
| DELETE | 리소스 삭제 |

### 2.3 인증 및 권한

| 권한 | 설명 |
|---|---|
| PUBLIC | 비회원 접근 가능 |
| USER | 로그인 회원 |
| OWNER | 로그인 회원 및 리소스 소유자 |
| ADMIN | 관리자 |
| REFRESH | 유효한 Refresh Token Cookie 필요 |

OWNER 권한은 요청에 포함된 memberId를 신뢰하지 않고 JWT 인증 정보와 DB 소유권을 비교하여 검증한다.

### 2.4 인증 Header

```http
Authorization: Bearer {accessToken}
Content-Type: application/json
```

Refresh Token은 HttpOnly Cookie로 전달한다.

```http
Cookie: refreshToken={refreshToken}
```

Refresh Token을 일반 JSON 응답에 포함하지 않는다.

---

## 3. 공통 응답 형식

### 3.1 성공 응답

```json
{
  "success": true,
  "message": "요청이 성공적으로 처리되었습니다.",
  "data": {
    "id": 101
  }
}
```

### 3.2 실패 응답

```json
{
  "success": false,
  "code": "VALIDATION_FAILED",
  "message": "입력값을 확인해주세요.",
  "data": null,
  "details": [
    {
      "field": "email",
      "reason": "올바른 이메일 형식이 아닙니다."
    }
  ]
}
```

details는 필드 단위 검증 오류가 존재하는 경우에만 제공한다.

서버 내부 예외 메시지, SQL, Stack Trace, 인증 토큰 등은 응답에 포함하지 않는다.

### 3.3 공통 Response DTO

```java
public record ApiResponse<T>(
    boolean success,
    String message,
    T data
) {}
```

```java
public record ErrorResponse(
    boolean success,
    String code,
    String message,
    Object data,
    List<FieldErrorDetail> details
) {}
```

```java
public record FieldErrorDetail(
    String field,
    String reason
) {}
```

### 3.4 OpenAPI 응답 Schema 정책

기존의 범용 ApiResponse만 참조하는 응답을 기능별 응답 Schema로 보완한다.

예시:

```yaml
VisitCreateResponse:
  type: object
  required:
    - success
    - message
    - data
  properties:
    success:
      type: boolean
    message:
      type: string
    data:
      $ref: '#/components/schemas/VisitResult'
```

Java에서는 ApiResponse<T>를 공통으로 사용하되, OpenAPI에서는 data의 실제 자료형이 확인되도록 정의한다.

### 3.5 HTTP 상태 코드

| Status | 의미 |
|---|---|
| 200 | 조회, 수정 및 작업 성공 |
| 201 | 리소스 생성 성공 |
| 204 | 응답 본문 없는 처리 성공 |
| 400 | 잘못된 요청 및 입력값 |
| 401 | 인증 실패 |
| 403 | 접근 권한 없음 |
| 404 | 리소스 없음 |
| 409 | 중복 또는 버전 충돌 |
| 422 | 비즈니스 정책 검증 실패 |
| 429 | 요청 횟수 초과 |
| 500 | 내부 서버 오류 |
| 502 | 외부 API 응답 오류 |
| 503 | 서비스 일시 이용 불가 |
| 504 | 외부 API 응답 시간 초과 |

204 응답에는 JSON 본문을 포함하지 않는다.

---

## 4. 페이지네이션

### 4.1 요청 Query Parameter

| 필드 | 자료형 | 기본값 제안 | 설명 |
|---|---|---|---|
| page | Integer | 0 | 페이지 번호 |
| size | Integer | 20 | 페이지당 데이터 수 |
| sort | String | API별 정의 | 정렬 조건 |

최대 size는 100으로 제한하는 것을 기본안으로 한다.

### 4.2 요청 예시

```http
GET /api/v1/attractions?page=0&size=20
```

### 4.3 응답 예시

```json
{
  "success": true,
  "message": "조회 성공",
  "data": {
    "content": [],
    "page": 0,
    "size": 20,
    "totalElements": 120,
    "totalPages": 6,
    "hasNext": true
  }
}
```

### 4.4 정렬 정책

정렬 조건은 API별 허용 필드 목록을 정의한다.

사용자 입력값을 MyBatis SQL의 문자열 치환 방식으로 직접 연결하지 않는다.

---

## 5. API 변경 목록

### 5.1 기존 API 보완

| API ID | Method | Endpoint | 변경 내용 |
|---|---|---|---|
| AUTH-001 | POST | /auth/signup | 기본 여행섬 생성 |
| AUTH-002 | POST | /auth/login | Redis 세션 저장 |
| AUTH-003 | POST | /auth/refresh | Refresh Token Rotation |
| AUTH-004 | POST | /auth/logout | Redis 세션 폐기 |
| MEM-003 | DELETE | /members/me | 회원 탈퇴 P0 변경 |
| ATT-003 | GET | /attractions | 실내외 분류 필터 |
| ATT-004 | GET | /attractions/{attractionId} | 실내외 분류 응답 |
| ATT-005 | GET | /attractions/nearby | GPS 주변 관광지 조회 |
| PLN-001 | POST | /plans | 초기 버전 반환 |
| PLN-003 | GET | /plans/{planId} | 일정 버전 및 방문 상태 |
| PLN-004 | PATCH | /plans/{planId} | 버전 검증 |
| PLN-005 | DELETE | /plans/{planId} | P0 변경 |
| PLN-009 | POST | /plans/{planId}/days/{dayId}/items | 버전 검증 |
| PLN-010 | PATCH | /plans/{planId}/items/{itemId} | 방문 예정 시간 및 버전 |
| PLN-011 | DELETE | /plans/{planId}/items/{itemId} | 버전 검증 |
| PLN-012 | PUT | /plans/{planId}/items/order | 전체 순서 및 버전 검증 |
| AI-001 | POST | /ai/conversations | 대화 유형 구분 |
| AI-002 | GET | /ai/conversations | 대화 유형별 조회 |
| AI-003 | GET | /ai/conversations/{conversationId} | 대화 유형 반환 |
| AI-005 | POST | /ai/conversations/{conversationId}/messages | 챗봇 및 플래너 분기 |
| AI-006 | POST | /ai/plan-suggestions | AI 일정 생성 및 검증 |
| AI-007 | GET | /ai/plan-suggestions | 날씨 제안 목록 |
| AI-008 | GET | /ai/plan-suggestions/{suggestionId} | 변경 근거 및 비교 정보 |
| AI-009 | POST | /ai/plan-suggestions/{suggestionId}/approve | 버전 및 방문 상태 검증 |
| AI-010 | POST | /ai/plan-suggestions/{suggestionId}/reject | 거절 및 중복 제안 방지 |
| VST-001 | POST | /visits | GPS 인증 정책 및 보상 |
| INV-001 | GET | /inventory/objects | 개별 오브젝트 및 배치 상태 |
| INV-002 | GET | /inventory/objects/{memberObjectId} | 방문 및 일기 조회 |
| ISL-001 | GET | /islands/me | 10 × 10 여행섬 및 버전 |
| ISL-003 | PUT | /islands/me/placements | 전체 배치 및 충돌 검증 |
| REC-001 | POST | /visits/{visitId}/records | 방문 기록별 일기 작성 |
| NTF-001 | GET | /notifications | AI 변경 제안 알림 |
| NTF-002 | PATCH | /notifications/{notificationId}/read | 읽음 상태 관리 |
| ADM-004 | PATCH | /admin/attractions/{attractionId} | 실내외 분류 수정 |
| EXT-001 | GET | /external/weather | 정규화된 예보 응답 |

### 5.2 신규 API 추가 제안

| API ID | Method | Endpoint | 기능 | 권한 | 우선순위 |
|---|---|---|---|---|---|
| AUTH-007 | GET | /auth/check-id | 로그인 ID 중복 확인 | PUBLIC | P0 |
| AUTH-008 | GET | /auth/check-email | 이메일 중복 확인 | PUBLIC | P0 |
| AUTH-009 | POST | /auth/password/reset-request | 비밀번호 재설정 요청 | PUBLIC | P0 |
| AUTH-010 | POST | /auth/password/reset | 비밀번호 재설정 | PUBLIC | P0 |
| MEM-007 | PATCH | /members/me/password | 비밀번호 변경 | USER | P0 |
| ATT-006 | GET | /attractions/recommendations | 취향 기반 관광지 추천 | USER | P0 |
| PLN-017 | PATCH | /plans/{planId}/status | 여행 계획 상태 변경 | OWNER | P0 |
| PLN-018 | POST | /plans/{planId}/route-optimization | 여행 경로 최적화 | OWNER | P0 |
| PLN-019 | PATCH | /plans/{planId}/visibility | 여행 계획 공개 설정 | OWNER | P1 |
| PLN-020 | POST | /plans/{planId}/copy | 내 여행 계획 또는 공개 여행 계획 복제 | USER | P1 |
| OBJ-001 | GET | /objects | 오브젝트 도감 조회 | USER | P1 |
| VST-004 | GET | /visits/statistics | 방문 통계 조회 | USER | P1 |

신규 API 후보는 총 12개이다.

모두 추가할 경우 기존 102개에서 114개로 증가한다.

일반 챗봇은 기존 AI 대화 API를 활용하므로 별도의 대화 CRUD API를 중복 생성하지 않는다.

---

## 6. 회원가입 API

### 6.1 AUTH-001 회원가입

| 항목 | 내용 |
|---|---|
| Method | POST |
| Endpoint | /auth/signup |
| 권한 | PUBLIC |
| 우선순위 | P0 |
| Request DTO | SignupRequest |
| Response DTO | SignupResponse |
| 성공 상태 | 201 |
| 관련 테이블 | members, islands, member_preferences |

#### Request Body

```json
{
  "loginId": "traveluser",
  "password": "Travel1234!",
  "passwordConfirm": "Travel1234!",
  "email": "user@example.com",
  "nickname": "여행자",
  "termsAgreed": true
}
```

#### 요청 필드

| 필드 | 자료형 | 필수 | 설명 |
|---|---|---|---|
| loginId | String | Y | 로그인 ID |
| password | String | Y | 비밀번호 |
| passwordConfirm | String | Y | 비밀번호 확인 |
| email | String | Y | 이메일 |
| nickname | String | Y | 닉네임 |
| termsAgreed | Boolean | Y | 필수 약관 동의 |

#### Response Body

```json
{
  "success": true,
  "message": "회원가입이 완료되었습니다.",
  "data": {
    "memberId": 101,
    "loginId": "traveluser",
    "nickname": "여행자",
    "island": {
      "islandId": 201,
      "name": "나의 여행섬",
      "width": 10,
      "height": 10,
      "visibility": "PRIVATE",
      "version": 0
    }
  }
}
```

#### 비즈니스 로직

1. 필수 입력값을 검증한다.
2. 로그인 ID와 이메일 중복을 확인한다.
3. 비밀번호와 확인값 일치 여부를 확인한다.
4. 필수 약관 동의 여부를 검증한다.
5. 비밀번호를 해시 처리한다.
6. 회원 정보를 저장한다.
7. 회원의 기본 여행섬을 생성한다.
8. 회원 및 여행섬 저장을 동일 트랜잭션으로 처리한다.
9. 회원가입 결과를 반환한다.

#### 예외 처리

| HTTP | Error Code | 조건 |
|---|---|---|
| 400 | VALIDATION_FAILED | 필수값 또는 형식 오류 |
| 400 | PASSWORD_MISMATCH | 비밀번호 확인 불일치 |
| 400 | TERMS_NOT_AGREED | 필수 약관 미동의 |
| 409 | DUPLICATE_LOGIN_ID | 로그인 ID 중복 |
| 409 | DUPLICATE_EMAIL | 이메일 중복 |
| 500 | INTERNAL_SERVER_ERROR | 회원가입 처리 실패 |

---

## 7. 인증 API

### 7.1 AUTH-002 로그인

```http
POST /api/v1/auth/login
```

#### Request

```json
{
  "loginId": "traveluser",
  "password": "Travel1234!"
}
```

#### Response

```json
{
  "success": true,
  "message": "로그인 성공",
  "data": {
    "accessToken": "access-token-value",
    "tokenType": "Bearer",
    "expiresIn": 1800,
    "member": {
      "memberId": 101,
      "nickname": "여행자",
      "role": "USER"
    }
  }
}
```

#### Response Header 예시

```http
Set-Cookie: refreshToken=token-value; HttpOnly; Secure; SameSite=Lax; Path=/api/v1/auth; Max-Age=604800
```

#### 처리 정책

- 회원 인증 성공 후 Access Token과 Refresh Token을 생성한다.
- Refresh Token 해시를 Redis에 저장한다.
- Redis 저장 실패 시 로그인 성공 응답을 반환하지 않는다.
- Access Token 유효기간은 30분을 기본안으로 한다.
- Refresh Token 유효기간은 7일을 기본안으로 한다.

Cookie의 SameSite 설정은 실제 프론트엔드와 백엔드 배포 환경에 따라 결정한다.

### 7.2 AUTH-003 토큰 재발급

```http
POST /api/v1/auth/refresh
```

권한: REFRESH

Request Body: 없음

Refresh Token은 HttpOnly Cookie로 전달한다.

#### Response

```json
{
  "success": true,
  "message": "토큰이 재발급되었습니다.",
  "data": {
    "accessToken": "new-access-token",
    "tokenType": "Bearer",
    "expiresIn": 1800
  }
}
```

새로운 Refresh Token은 Set-Cookie Header로 전달한다.

#### 처리 정책

- Refresh Token의 서명과 만료를 검증한다.
- Redis에 저장된 토큰 해시를 검증한다.
- 새로운 토큰을 발급한다.
- 기존 Refresh Token을 원자적으로 교체한다.
- 동일 토큰을 이용한 동시 재발급을 제한한다.

#### 예외

| HTTP | Error Code |
|---|---|
| 401 | INVALID_TOKEN |
| 401 | TOKEN_EXPIRED |
| 401 | REFRESH_TOKEN_REVOKED |
| 503 | SERVICE_UNAVAILABLE |

### 7.3 AUTH-004 로그아웃

```http
POST /api/v1/auth/logout
```

성공 응답: 204 No Content

#### 처리 정책

- 현재 세션의 Refresh Token을 Redis에서 삭제한다.
- 회원별 세션 목록에서 해당 세션을 제거한다.
- Refresh Token Cookie를 만료시킨다.
- 프론트엔드는 Access Token을 삭제한다.

별도의 Access Token 즉시 폐기 정책을 적용하지 않는 경우 기존 Access Token은 만료 시점까지 유효할 수 있다.

### 7.4 AUTH-007 로그인 ID 중복 확인

```http
GET /api/v1/auth/check-id?loginId=traveluser
```

```json
{
  "success": true,
  "message": "중복 확인 완료",
  "data": {
    "available": false
  }
}
```

중복 확인은 사전 검증 기능이며 실제 회원가입 시 DB UNIQUE 제약조건을 다시 검증한다.

### 7.5 AUTH-008 이메일 중복 확인

```http
GET /api/v1/auth/check-email?email=user%40example.com
```

```json
{
  "success": true,
  "message": "중복 확인 완료",
  "data": {
    "available": true
  }
}
```

회원정보 노출을 최소화하고 반복 조회에 대한 요청 횟수 제한을 적용한다.

### 7.6 AUTH-009 비밀번호 재설정 요청

```http
POST /api/v1/auth/password/reset-request
```

```json
{
  "email": "user@example.com"
}
```

#### Response

```json
{
  "success": true,
  "message": "등록된 이메일인 경우 비밀번호 재설정 안내가 발송됩니다.",
  "data": null
}
```

이메일 존재 여부에 따라 외부 응답을 다르게 반환하지 않는다.

재설정 토큰은 Redis에 해시 형태로 저장한다.

### 7.7 AUTH-010 비밀번호 재설정

```http
POST /api/v1/auth/password/reset
```

```json
{
  "resetToken": "one-time-token",
  "newPassword": "NewTravel1234!",
  "passwordConfirm": "NewTravel1234!"
}
```

성공 응답: 204 No Content

#### 처리 정책

- Redis 재설정 토큰 검증
- 토큰 일회성 소비
- 비밀번호 해시 변경
- 기존 Refresh Token 세션 폐기

### 7.8 MEM-007 비밀번호 변경

```http
PATCH /api/v1/members/me/password
```

```json
{
  "currentPassword": "Travel1234!",
  "newPassword": "NewTravel1234!",
  "passwordConfirm": "NewTravel1234!"
}
```

성공 응답: 204 No Content

비밀번호 변경 완료 후 기존 세션을 폐기하고 재로그인을 요구한다.

---

## 8. 관광지 API

### 8.1 ATT-003 관광지 검색

```http
GET /api/v1/attractions
```

#### Query Parameter

| 필드 | 자료형 | 필수 | 설명 |
|---|---|---|---|
| regionId | Long | N | 지역 ID |
| typeId | Long | N | 관광지 유형 ID |
| keyword | String | N | 관광지명 및 주소 검색 |
| environmentType | String | N | 실내외 분류 |
| page | Integer | N | 페이지 |
| size | Integer | N | 조회 개수, 기본 24개 |
| sort | String | N | 기본 `popularity,desc`. `name,asc`와 `name,desc`도 지원 |

전국 인기순은 시도별 인기순을 구한 뒤 각 지역의 1위, 2위 순으로 번갈아 표시한다. 지역을 선택하면 대표 명소를 먼저 표시한다. 검색어를 입력하면 이름이 정확히 일치하는 관광지를 우선한다.

#### 요청 예시

```http
GET /api/v1/attractions?regionId=26&environmentType=INDOOR&page=0&size=20
```

#### 관광지 목록 응답 DTO 예시

```json
{
  "attractionId": 101,
  "name": "부산시립미술관",
  "typeId": 14,
  "address": "부산광역시 해운대구",
  "latitude": 35.168,
  "longitude": 129.137,
  "environmentType": "INDOOR",
  "thumbnailUrl": "/images/attractions/101.jpg",
  "bookmarked": false
}
```

관광지 정보는 응답 형식 설명을 위한 예시 데이터이다.

#### 실내외 분류

| 값 | 설명 |
|---|---|
| INDOOR | 실내 |
| OUTDOOR | 실외 |
| MIXED | 실내외 복합 |
| UNKNOWN | 미분류 |

### 8.2 ATT-004 관광지 상세 조회

```http
GET /api/v1/attractions/{attractionId}
```

#### Response Data

```json
{
  "attractionId": 101,
  "name": "관광지 이름",
  "typeId": 14,
  "environmentType": "INDOOR",
  "address": "관광지 주소",
  "latitude": 35.168,
  "longitude": 129.137,
  "description": "관광지 소개",
  "images": [
    {
      "imageId": 1,
      "imageUrl": "/images/attractions/101.jpg"
    }
  ],
  "bookmarked": false
}
```

### 8.3 ATT-005 주변 관광지 조회

```http
GET /api/v1/attractions/nearby?latitude=35.16&longitude=129.16&radius=200
```

#### Query Parameter

| 필드 | 자료형 | 필수 | 설명 |
|---|---|---|---|
| latitude | Double | Y | 현재 위도 |
| longitude | Double | Y | 현재 경도 |
| radius | Integer | N | 검색 반경(m), 기본 1,000, 범위 1~50,000 |
| typeId | Long | N | 관광지 유형 필터 |
| page | Integer | N | 페이지 |
| size | Integer | N | 조회 개수 |

#### Response Data

```json
{
  "content": [
    {
      "attractionId": 101,
      "name": "관광지 이름",
      "latitude": 35.1605,
      "longitude": 129.1604,
      "distanceMeters": 66.4,
      "withinVisitRadius": true
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "hasNext": false
}
```

주변 관광지 검색 반경과 GPS 방문 인증 반경은 별도의 정책으로 관리한다.

주변 관광지 조회 결과만으로 방문 인증 성공을 보장하지 않는다.

### 8.4 ATT-006 취향 기반 추천

```http
GET /api/v1/attractions/recommendations?regionId=26&size=10
```

로그인 회원의 여행 취향을 조회하여 관광지 유형 및 선호도를 기반으로 추천한다.

검색 조건은 선택 지역 `regionId`, 관광지 유형 `typeId`, 결과 수 `size`(기본 10, 최대 100)이다.
응답의 `data`는 관광지 ID, 이름, 유형, 주소, 좌표, 추천 점수 `score`, 추천 사유 `reason`을 포함한 배열이다.

선호 유형 매칭은 우선순위 1·2·3에 5·4·3점, 여행 목적·선호 장소에 3점, 음식 선호에 2점을 더한다. 같은 점수에서는 찜 수와 중복을 제외한 방문 회원 수의 합이 높은 순서로 조회한다. 취향이 없으면 이 집계로 일반 추천을 제공한다.

---

## 9. 여행 계획 API

### 9.1 PLN-001 여행 계획 생성

```http
POST /api/v1/plans
```

#### Request

```json
{
  "title": "부산 2박 3일 여행",
  "regionId": 26,
  "startDate": "2026-12-20",
  "endDate": "2026-12-22",
  "travelerCount": 2,
  "budget": 300000,
  "description": "부산 겨울 여행"
}
```

#### Response Data

```json
{
  "planId": 201,
  "title": "부산 2박 3일 여행",
  "startDate": "2026-12-20",
  "endDate": "2026-12-22",
  "regionId": 26,
  "status": "DRAFT",
  "version": 0,
  "days": [
    { "dayNumber": 1, "travelDate": "2026-12-20" },
    { "dayNumber": 2, "travelDate": "2026-12-21" },
    { "dayNumber": 3, "travelDate": "2026-12-22" }
  ]
}
```

대표 지역과 인원은 필수다. 여행 기간은 시작일·종료일을 포함해 1~366일이며, 계획과 일차를 동일 트랜잭션으로 생성한다.

### PLN-002 내 여행 계획 목록 조회

`GET /api/v1/plans`는 로그인 회원의 삭제되지 않은 계획을 반환한다. `status`로 상태를 필터링하고, `page`와 `size`로 페이지를 조회한다. 시작일 내림차순이 기본이며 `sort=startDate,asc`로 오름차순을 선택할 수 있다.

### 9.2 PLN-003 여행 계획 상세 조회

```http
GET /api/v1/plans/{planId}
```

로그인 회원은 자신의 계획과 다른 회원의 공개 계획을 조회할 수 있다. 삭제되었거나 없는 계획은 404, 다른 회원의 비공개 계획은 403이다. 경비는 예상액과 실제 지출의 합계로 제공한다.

#### Response Data

```json
{
  "planId": 201,
  "title": "부산 2박 3일 여행",
  "startDate": "2026-12-20",
  "endDate": "2026-12-22",
  "status": "DRAFT",
  "budget": 300000,
  "version": 3,
  "expenseTotals": { "estimatedTotal": 120000, "actualTotal": 0 },
  "days": [
    {
      "dayId": 301,
      "dayNumber": 1,
      "travelDate": "2026-12-20",
      "items": [
        {
          "itemId": 401,
          "attractionId": 101,
          "attractionName": "해운대",
          "environmentType": "OUTDOOR",
          "visitOrder": 1,
          "startTime": "12:00:00",
          "endTime": "13:00:00",
          "status": "PLANNED"
        }
      ]
    }
  ]
}
```

### 9.3 PLN-004 여행 계획 수정

```http
PATCH /api/v1/plans/{planId}
```

```json
{
  "title": "수정된 부산 여행",
  "budget": 350000,
  "expectedVersion": 3
}
```

#### Response Data

```json
{
  "planId": 201,
  "version": 4
}
```

`expectedVersion`과 현재 DB 버전이 일치하는 경우에만 수정하고 새 버전을 반환한다. 수정 가능 항목은 제목, 설명, 예산, 시작일, 종료일, 상태, 공개 여부다. 기간 변경 시 겹치는 날짜의 일차 ID와 일정을 유지하고, 일차 번호는 새 시작일 기준으로 다시 매긴다. 일정이나 일차 메모가 있는 날짜를 제외하면 `PLAN_DATE_CONFLICT`와 409를 반환한다.

#### PLN-005 여행 계획 삭제

`DELETE /api/v1/plans/{planId}`는 소유자에게 204를 반환한다. 삭제 시각을 기록해 목록·상세 조회에서 제외하고, 날짜별 일정과 방문 인증·보상 기록은 보존한다.

### 9.4 PLN-009 세부 일정 추가

```http
POST /api/v1/plans/{planId}/days/{dayId}/items
```

```json
{
  "attractionId": 102,
  "visitOrder": 2,
  "startTime": "14:00:00",
  "endTime": "15:00:00",
  "estimatedCost": 10000,
  "memo": "카페 방문",
  "expectedVersion": 4
}
```

성공 시 201과 신규 `itemId`, 갱신된 계획 `version`을 반환한다. 방문 순서는 1부터 시작하며, 중간에 추가하면 기존 순서를 뒤로 민다.

### 9.5 PLN-010 세부 일정 수정

```http
PATCH /api/v1/plans/{planId}/items/{itemId}
```

```json
{
  "startTime": "15:00:00",
  "endTime": "16:00:00",
  "expectedVersion": 5
}
```

방문 예정 시간이 변경된 경우 해당 일정의 이전 날씨 예보 및 위험 상태를 무효화하거나 다음 모니터링에서 재설정한다.

### 9.6 PLN-011 세부 일정 삭제

```http
DELETE /api/v1/plans/{planId}/items/{itemId}?expectedVersion=6
```

#### Response Data

```json
{
  "planId": 201,
  "version": 7
}
```

성공 시 200과 갱신된 계획 버전을 반환하고, 남은 방문 순서를 정리한다. 방문 인증과 연결된 일정은 `PLAN_ITEM_HAS_VISIT`와 409를 반환해 연결을 보존한다.

### 9.7 PLN-012 일정 순서 일괄 변경

```http
PUT /api/v1/plans/{planId}/items/order
```

#### Request

```json
{
  "expectedVersion": 7,
  "days": [
    {
      "dayId": 301,
      "itemIds": [402, 401, 403]
    }
  ]
}
```

#### Response Data

```json
{
  "planId": 201,
  "version": 8
}
```

#### 검증 정책

- 계획 소유권 확인
- 일차 소속 확인
- 일정 소속 확인
- 일정 ID 중복 확인
- 변경 대상 일차의 전체 일정 포함 여부 확인
- 같은 일차 내 재정렬만 허용
- 방문 완료 또는 방문 인증이 연결된 일정의 순서 변경은 409
- 순서가 동일한 요청은 현재 버전 반환
- 버전 검증
- 전체 순서 변경 트랜잭션 적용

일차 간 일정 이동을 허용하는 경우 원본 일차와 대상 일차의 전체 순서를 함께 전달하도록 한다.

### 9.8 PLN-017 여행 계획 상태 변경

```http
PATCH /api/v1/plans/{planId}/status
```

```json
{
  "status": "IN_PROGRESS",
  "expectedVersion": 8
}
```

#### 상태값

| 상태 | 설명 |
|---|---|
| DRAFT | 초안 |
| CONFIRMED | 확정된 여행 예정 |
| IN_PROGRESS | 여행 진행 중 |
| COMPLETED | 여행 완료 |
| CANCELLED | 여행 취소 |

소유자는 DRAFT → CONFIRMED → IN_PROGRESS → COMPLETED 순서로 직접 변경한다. 한국 시간으로 시작일 당일부터 IN_PROGRESS로 변경할 수 있다. 완료 전에는 취소할 수 있으며, COMPLETED와 CANCELLED 상태에서 다른 상태로 바꿀 수 없다. 미방문 일정이 있어도 완료할 수 있고 일정 상태와 방문 기록은 보존한다.

성공 시 `planId`, 현재 `status`, `version`을 반환한다. 현재와 같은 상태를 요청하면 버전은 유지된다. 다른 상태로 변경할 때만 버전이 증가하며, 버전이나 상태 전환 조건이 맞지 않으면 409를 반환한다.

### 여행 경로 조회

`GET /api/v1/plans/{planId}/route?dayId=301`는 일차의 저장된 방문 순서로 관광지 좌표와 직선거리 합계를 반환한다. 로그인한 소유자 또는 공개 계획 조회 권한이 있는 회원이 이용할 수 있다.

### 9.9 PLN-018 여행 경로 최적화

```http
POST /api/v1/plans/{planId}/route-optimization
```

```json
{
  "dayId": 301,
  "transportType": "WALK",
  "expectedVersion": 8
}
```

#### Response Data

```json
{
  "planId": 201,
  "dayId": 301,
  "baseVersion": 8,
  "distanceType": "STRAIGHT_LINE",
  "originalOrder": [401, 402, 403],
  "optimizedOrder": [401, 403, 402],
  "originalDistanceMeters": 8500,
  "optimizedDistanceMeters": 6200,
  "savedDistanceMeters": 2300
}
```

경로 최적화 결과는 제안으로 반환한다. 첫 관광지와 방문 완료 일정의 위치를 고정한다. 출발지로 돌아오는 구간은 더하지 않는다.
Haversine 직선거리를 기준으로 가까운 관광지부터 배치하고, 구간을 한 번 뒤집어 개선할 수 있는지 확인한다. 더 짧은 경로가 없으면 기존 순서를 반환한다. `transportType`은 선택값이며 직선거리 계산에는 영향을 주지 않는다. 도로 거리와 이동 시간은 제공하지 않는다.

실제 일정 순서는 사용자가 결과를 확인한 후 PLN-012 API를 호출하여 변경한다.

---

### PLN-019 여행 계획 공개 설정

`PATCH /api/v1/plans/{planId}/visibility`에 `{"isPublic":true,"expectedVersion":0}`을 보낸다. 소유자만 변경할 수 있고, 실제 공개 상태가 바뀌면 버전이 증가한다. 응답으로 계획 ID, 공개 여부, 버전을 반환한다. 공개 상태의 `detailPath`는 로그인한 회원이 조회할 수 있는 API 경로이며, 비공개 상태에서는 null이다.

### PLN-020 여행 계획 복제

`POST /api/v1/plans/{planId}/copy`는 별도 본문 없이 호출한다. 내 계획 또는 다른 회원의 공개 계획을 복제할 수 있다. 새 계획은 호출자 소유의 비공개 `DRAFT`이며 버전은 0이다. 제목, 대표 지역, 기간, 인원, 이동수단, 일차 및 관광지의 방문 순서·시간·체류 시간만 복제한다. 계획 설명, 메모, 예산, 예상 비용, 경비, 방문·보상 기록은 제외한다. 관광지 일정 상태는 `PLANNED`로 초기화한다.

## 10. AI 대화 및 챗봇 API

### 10.1 설계 원칙

- 챗봇과 AI 플래너는 사용자 화면에서 별도 기능으로 제공한다.
- AI 대화 및 메시지 저장 테이블은 공통으로 활용한다.
- conversationType을 이용하여 대화 목적을 구분한다.
- 서버에서 대화 유형에 따라 프롬프트 및 Tool 사용 범위를 결정한다.
- 로그인 회원만 AI 기능을 사용할 수 있다.

### 10.2 AI-001 AI 대화 생성

```http
POST /api/v1/ai/conversations
```

#### Request

```json
{
  "conversationType": "CHATBOT",
  "title": "부산 여행 정보 질문"
}
```

#### Response Data

```json
{
  "conversationId": 501,
  "conversationType": "CHATBOT",
  "title": "부산 여행 정보 질문",
  "createdAt": "2026-12-07T10:00:00+09:00"
}
```

#### 대화 유형

`conversationType`은 필수다. 제목은 선택 입력이다.

| 값 | 설명 |
|---|---|
| CHATBOT | 일반 여행 정보 질의응답 |
| PLANNER | 여행 일정 생성 및 수정 |

### 10.3 AI-002 대화 목록 조회

```http
GET /api/v1/ai/conversations?conversationType=CHATBOT&page=0&size=20
```

현재 로그인 회원의 대화만 조회한다.

### 10.4 AI-003 대화 상세 조회

```http
GET /api/v1/ai/conversations/{conversationId}
```

#### Response Data

```json
{
  "conversationId": 501,
  "conversationType": "CHATBOT",
  "title": "부산 여행 정보 질문",
  "messages": [
    {
      "messageId": 601,
      "role": "USER",
      "content": "부산에서 비 오는 날 갈 만한 곳을 알려줘.",
      "createdAt": "2026-12-07T10:01:00+09:00"
    },
    {
      "messageId": 602,
      "role": "ASSISTANT",
      "content": "실내 관광지를 추천해 드릴게요.",
      "createdAt": "2026-12-07T10:01:03+09:00"
    }
  ]
}
```

서버 내부 SYSTEM 메시지 및 TOOL 실행 상세정보는 일반 사용자에게 그대로 노출하지 않는다.

챗봇 답변의 각 메시지에서 저장된 `recommendedAttractions`, `sources`, `weatherEvidence`, `actions`를 제공한다. 이전에 출처만 저장된 답변에서는 `sources`만 복원한다. 데이터가 없는 배열은 비어 있고 예보 근거는 null이다.

#### AI-004 대화 삭제

`DELETE /api/v1/ai/conversations/{conversationId}` 요청이 성공하면 `204 No Content`를 반환한다. 본인 대화의 메시지는 함께 삭제하고, 연결된 여행 일정 제안은 대화 연결만 해제해 보존한다. 삭제됐거나 접근할 수 없는 대화는 `404 AI_CONVERSATION_NOT_FOUND`를 반환한다.

### 10.5 AI-005 AI 메시지 전송

```http
POST /api/v1/ai/conversations/{conversationId}/messages
```

#### Request

```json
{
  "message": "부산에서 비 오는 날 갈 만한 관광지를 추천해줘."
}
```

#### CHATBOT 응답

로그인 회원은 자신이 생성한 CHATBOT 대화에 `message`를 보낸다.

```json
{
  "conversationId": 501,
  "conversationType": "CHATBOT",
  "messageId": 602,
  "role": "ASSISTANT",
  "content": "실내 박물관을 추천해요.",
  "recommendedAttractions": [
    {"attractionId": 42, "name": "실내 박물관", "address": "부산", "environmentType": "INDOOR"}
  ],
  "sources": [
    {"type": "ATTRACTION_DATABASE", "resourceId": 42, "title": "실내 박물관"}
  ]
}
```

최근 메시지 최대 6개를 문맥에 포함한다. 응답 생성이 성공하면 질문과 답변을 함께 저장한다. 회원당 첫 요청부터 60초 동안 최대 10회까지 허용하며, 초과 시 `429 RATE_LIMIT_EXCEEDED`를 반환한다. 관광지 검색은 활성 관광지 DB에서 최대 5개를 조회한다. `recommendedAttractions`와 `sources`에 DB 결과 및 출처를 반환하며, 조회 결과가 없으면 빈 배열이다. 관광지 이름과 방문 날짜를 지정한 날씨 요청은 예보 조회 도구를 사용한다. 시각이 없으면 한국 시간 정오를 기준으로 조회한다. 성공 시 `weatherEvidence`에 관광지 ID, 조회 기준 시각, 내부 예보 값(예보 시각, 조회 시각, 날씨 상태, 기온, 강수확률)을 제공하고 `sources`에 `WEATHER_FORECAST`를 포함한다. 관광지 결과가 여러 건이거나 예보 구간을 조회할 수 없으면 추가 조건을 안내하며 날씨 근거는 null이다. 한 메시지에 검색과 날씨 도구 중 하나를 최대 1회 실행한다.

#### 챗봇 액션

- `OPEN_PLANNER`: `actions[].conditions`에 확인된 지역 ID, 여행 기간, 인원을 담는다. 프론트는 플래너 입력 폼의 초기값으로 사용하고, 빠진 조건은 사용자에게 입력받는다.
- `ADD_ATTRACTION_TO_PLAN`: `actions[].attractionId`에 실제 검색된 관광지 ID를 담는다. 프론트는 사용자가 계획과 날짜를 선택해 확인하면 기존 일정 추가 API를 호출한다.

#### 플래너 조건 수집

PLANNER 응답의 `conditions`에는 여러 메시지에서 수집한 지역 ID, 시작일, 종료일, 인원, 예산, 이동수단, 취향이 누적된다. 지역·시작일·종료일·인원이 모두 있으면 `ready=true`를 반환한다. 조건이 부족하면 `missingFields`와 `questions`가 채워진다. 요청에 취향이 없으면 `savedPreferences`에 회원의 저장된 취향을 제공한다.

일반 메시지로는 여행 조건을 수집한다.

#### 승인 전 일정 수정

같은 PLANNER 대화의 만료되지 않은 신규 `PENDING` 제안을 수정하려면 `{"suggestionId":701,"message":"첫날 관광지를 실내 명소로 바꿔줘."}`를 전송한다. 응답의 `data.sourceSuggestionId`는 원본 ID이며, `data.suggestion`에는 새 제안 ID, `PENDING` 상태와 `proposedPlan`이 포함된다. 원본과 수정안은 각각 승인하거나 거절할 수 있다. 이번 수정 범위는 관광지와 방문 순서이며, 지역·기간·인원·예산·이동수단은 원본 값을 사용한다.

#### 처리 정책

- CHATBOT 유형은 관광지, 날씨, 여행 정보 질의응답을 처리한다.
- PLANNER 유형은 여행 일정 조건 수집 및 일정 제안을 처리한다.
- 서버가 실제 조회한 관광지 정보만 추천 결과에 포함한다.
- 일반 챗봇은 실제 여행 일정을 직접 변경하지 않는다.
- 응답에 포함된 actions는 화면 이동 등을 위한 구조화된 정보이며 자동 실행 명령이 아니다.
- AI 호출 실패 시 기존 여행 계획을 변경하지 않는다.

초기 구현은 기존 OpenAPI와 동일하게 동기 HTTP 응답을 사용한다.

프론트엔드는 비동기 HTTP 요청으로 로딩 상태를 표시한다.

---

## 11. AI 여행 일정 생성 및 변경 제안 API

### 11.1 AI-006 AI 여행 일정 생성

```http
POST /api/v1/ai/plan-suggestions
```

#### Request

```json
{
  "conversationId": 502,
  "planId": null,
  "regionId": 26,
  "startDate": "2026-12-20",
  "endDate": "2026-12-22",
  "travelerCount": 2,
  "budget": 300000,
  "transportType": "PUBLIC_TRANSPORT",
  "preferences": [
    "CAFE",
    "NATURE"
  ],
  "message": "카페와 자연 관광지 위주로 여행 일정을 만들어줘."
}
```

새 제안은 `planId`를 생략하거나 null로 보낸다. 로그인 회원의 PLANNER 대화 조건을 재사용할 수 있고, 요청에서 보낸 값이 우선한다. 합쳐진 조건에는 지역·시작일·종료일·인원이 있어야 한다. 초기 생성 범위는 1~7일, 하루 1~3곳이다. 방문 시각과 날씨는 후속 기능에서 다룬다.

#### Response Data

```json
{
  "suggestionId": 701,
  "planId": null,
  "triggerType": "USER",
  "status": "PENDING",
  "baseVersion": null,
  "reason": "사용자의 여행 조건을 반영한 일정입니다.",
  "proposedPlan": {
    "title": "부산 2박 3일 여행",
    "startDate": "2026-12-20",
    "endDate": "2026-12-22",
    "budget": 300000,
    "days": [
      {
        "travelDate": "2026-12-20",
        "items": [
          {
            "attractionId": 101,
            "name": "관광지 이름",
            "visitOrder": 1
          }
        ]
      }
    ]
  }
}
```

AI가 생성한 제안은 사용자가 승인하기 전까지 실제 여행 계획에 반영하지 않는다.

### 11.2 AI-007 변경 제안 목록 조회

```http
GET /api/v1/ai/plan-suggestions?planId=201&status=PENDING&triggerType=SCHEDULER&suggestionType=WEATHER_CHANGE
```

#### Query Parameter

| 필드 | 자료형 | 필수 | 설명 |
|---|---|---|---|
| planId | Long | N | 여행 계획 ID |
| status | String | N | 제안 상태 |
| triggerType | String | N | 생성 주체 USER 또는 SCHEDULER |
| suggestionType | String | N | CREATE, MODIFY, WEATHER_CHANGE, ROUTE_CHANGE |
| sort | String | N | createdAt,desc(기본) 또는 createdAt,asc |
| page | Integer | N | 페이지 |
| size | Integer | N | 조회 개수 |

#### Response Data

```json
{
  "content": [
    {
      "suggestionId": 702,
      "planId": 201,
      "triggerType": "SCHEDULER",
      "suggestionType": "WEATHER_CHANGE",
      "status": "PENDING",
      "reason": "방문 예정 시간의 강수확률이 80%로 증가했습니다.",
      "createdAt": "2026-12-18T10:00:00+09:00",
      "expiresAt": "2026-12-20T12:00:00+09:00"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "hasNext": false
}
```

### 11.3 AI-008 변경 제안 상세 조회

```http
GET /api/v1/ai/plan-suggestions/{suggestionId}
```

본인의 제안만 조회할 수 있다. 없거나 다른 회원의 제안이면 404를 반환한다. `applicable`은 승인 대기 중이며 만료되지 않은 제안에만 참이다. 기존 계획에 연결된 제안은 계획이 삭제되지 않았고 버전이 일치해야 한다.

#### Response Data

```json
{
  "suggestionId": 701,
  "planId": null,
  "suggestionType": "CREATE",
  "triggerType": "USER",
  "status": "PENDING",
  "baseVersion": null,
  "applicable": true,
  "proposedPlan": {
    "title": "부산 여행",
    "regionId": 26,
    "days": [{"travelDate": "2026-12-20", "items": [{"attractionId": 101, "visitOrder": 1}]}]
  },
  "sources": [{"type": "ATTRACTION_DATABASE", "resourceId": 101, "title": "관광지 이름"}],
  "createdAt": "2026-12-18T01:00:00Z",
  "expiresAt": null
}
```

#### 제안 상태

| 값 | 설명 |
|---|---|
| PENDING | 승인 대기 |
| APPROVED | 승인 완료 |
| REJECTED | 거절 |
| EXPIRED | 만료 또는 적용 불가 |

#### 변경 유형

| 값 | 설명 |
|---|---|
| ADD | 일정 추가 |
| REMOVE | 일정 제거 |
| REPLACE | 관광지 교체 |
| REORDER | 방문 순서 변경 |
| RESCHEDULE | 방문 시간 변경 |

changes는 프론트엔드 비교 화면에 필요한 구조화된 변경 정보이다.

날씨 제안의 `data.changes`에는 제안 당시의 교체 전후 관광지 ID 및 이름, 일정 ID, 여행 날짜, 방문 순서가 들어간다. 저장된 경우 `startTime`과 두 관광지 사이의 직선거리 `replacementDistanceMeters`도 제공한다.

`data.weatherEvidence`에는 예보 시각과 최신 강수확률이 들어간다. 같은 방문 일정의 이전 관측값이 있을 때만 `previousPrecipitationProbability`를 제공한다. 이 배열은 기존 `sources`의 `WEATHER_FORECAST` 항목에서 가져온다. 기존 응답 필드는 유지하며, 신규 일정 제안의 두 배열은 비어 있다.

### 11.4 AI-009 변경 제안 승인

```http
POST /api/v1/ai/plan-suggestions/{suggestionId}/approve
```

#### Request

기존 계획 변경 승인:

```json
{
  "expectedVersion": 8
}
```

신규 계획 생성 승인의 경우 요청 본문을 생략하거나 expectedVersion을 null로 전달한다. CREATE를 승인하면 비공개 DRAFT 계획을 생성한다. WEATHER_CHANGE를 승인할 때는 expectedVersion이 필수이며, 저장된 단일 REPLACE 변경을 적용한다. 기존 일정의 ID·날짜·시간·순서와 연결된 경비 기록을 유지한다.

#### Response Data

```json
{
  "suggestionId": 702,
  "planId": 201,
  "status": "APPROVED",
  "planVersion": 9,
  "approvedAt": "2026-12-18T10:05:00+09:00"
}
```

#### 처리 정책

1. 제안 소유권을 검증한다.
2. 제안이 PENDING 상태인지 확인한다.
3. 제안 만료 여부를 확인한다.
4. 기존 여행 계획을 잠근다.
5. 현재 계획 버전과 제안의 baseVersion을 비교한다.
6. 요청 expectedVersion을 비교한다.
7. 방문 완료 일정의 변경 여부를 검증한다.
8. 관광지 및 일정 데이터의 유효성을 검증한다.
9. 실제 여행 계획을 생성하거나 수정한다.
10. 여행 계획 버전을 갱신한다.
11. 제안 상태를 APPROVED로 변경한다.
12. 전체 변경을 동일 트랜잭션으로 처리한다.

클라이언트는 승인 요청에 수정된 전체 AI 일정 데이터를 전달하지 않는다.

서버에 저장된 제안 데이터를 기준으로 승인 처리하며, 응답의 planVersion은 일정까지 등록한 최종 버전이다.

#### 예외

| HTTP | Error Code |
|---|---|
| 400 | VALIDATION_FAILED |
| 404 | AI_SUGGESTION_NOT_FOUND, PLAN_NOT_FOUND |
| 409 | AI_SUGGESTION_NOT_PENDING, PLAN_VERSION_CONFLICT, AI_SUGGESTION_PLAN_STATE_CONFLICT, AI_SUGGESTION_ITEM_STATE_CONFLICT |
| 410 | AI_SUGGESTION_EXPIRED |
| 422 | AI_SUGGESTION_INVALID |

### 11.5 AI-010 변경 제안 거절

```http
POST /api/v1/ai/plan-suggestions/{suggestionId}/reject
```

요청 본문과 버전 없이 처리한다. 제안이 승인 대기 중이고 만료되지 않았는지 확인한다.

#### Response Data

```json
{
  "suggestionId": 702,
  "status": "REJECTED",
  "rejectedAt": "2026-12-18T10:05:00+09:00"
}
```

동일 위험 구간과 동일 여행 계획 버전에 대해서는 변경 제안을 반복 생성하지 않는다.

### 11.6 날씨 모니터링 내부 처리

날씨 모니터링은 Spring Scheduler에서 내부적으로 실행한다.

일반 사용자에게 Scheduler 실행 API를 공개하지 않는다.

```mermaid
sequenceDiagram
    participant S as Scheduler
    participant R as Redis
    participant W as Weather API
    participant A as AI Planner
    participant D as MySQL
    participant C as Vue Client

    S->>D: 모니터링 대상 일정 조회
    S->>W: 최신 날씨 예보 조회
    S->>R: 이전 예보 및 위험 상태 조회
    S->>S: 강수확률 70% 이상 검토
    S->>A: 대체 일정 생성 요청
    A->>D: 변경 제안 및 알림 저장
    S->>R: 이전 예보 및 위험 상태 갱신
    C->>D: API를 통한 알림 및 제안 조회
    C->>A: 사용자 승인 요청
    A->>D: 버전 검증 및 실제 일정 반영
```

위 다이어그램의 Client와 MySQL 간 표기는 Spring Boot API를 경유하는 논리적 데이터 조회를 의미한다.

---

## 12. GPS 방문 인증 API

### 12.1 VST-001 GPS 방문 인증

| 항목 | 내용 |
|---|---|
| Method | POST |
| Endpoint | /visits |
| 권한 | USER |
| 우선순위 | P0 |
| Request DTO | VisitCreateRequest |
| Response DTO | VisitCreateResponse |
| 성공 상태 | 201 |
| 인증 반경 | 200m 이하 |
| GPS 정확도 | 100m 이하 |

#### Request

```json
{
  "attractionId": 101,
  "planItemId": 401,
  "latitude": 35.15872,
  "longitude": 129.16038,
  "accuracy": 25.4,
  "measuredAt": "2026-12-20T12:00:00+09:00",
  "requestKey": "550e8400-e29b-41d4-a716-446655440000"
}
```

#### 요청 필드

| 필드 | 자료형 | 필수 | 설명 |
|---|---|---|---|
| attractionId | Long | Y | 방문 대상 관광지 |
| planItemId | Long | N | 연결된 여행 일정 |
| latitude | Double | Y | 현재 위도 |
| longitude | Double | Y | 현재 경도 |
| accuracy | Double | Y | GPS 정확도(m) |
| measuredAt | OffsetDateTime | Y | 위치 측정 시각 |
| requestKey | String | Y | 중복 요청 방지 ID |

#### 최초 방문 성공 Response

```json
{
  "success": true,
  "message": "방문 인증 및 보상 지급이 완료되었습니다.",
  "data": {
    "visitId": 801,
    "attractionId": 101,
    "planItemId": 401,
    "distanceMeters": 84.3,
    "accuracy": 25.4,
    "visitedAt": "2026-12-20T12:00:03+09:00",
    "firstVisit": true,
    "rewardGranted": true,
    "reward": {
      "rewardHistoryId": 901,
      "memberObjectId": 1001,
      "objectId": 11,
      "name": "해운대 오브젝트",
      "imageUrl": "/objects/haeundae.png",
      "width": 2,
      "height": 2
    },
    "planVersion": 10,
    "recordWritable": true
  }
}
```

#### 재방문 성공 Response

```json
{
  "success": true,
  "message": "방문 인증이 완료되었습니다.",
  "data": {
    "visitId": 802,
    "attractionId": 101,
    "planItemId": null,
    "distanceMeters": 45.2,
    "accuracy": 18.3,
    "visitedAt": "2026-12-21T14:00:00+09:00",
    "firstVisit": false,
    "rewardGranted": false,
    "reward": null,
    "planVersion": null,
    "recordWritable": true
  }
}
```

최초 방문이라도 지급 가능한 보상 규칙이 존재하지 않으면 rewardGranted는 false가 될 수 있다.

연결된 일정이 있으면 인증 성공 응답의 `progress`와 여행 계획 상세의 `progress`에서 `visitedCount`, `totalCount`, `percentage`를 제공한다. `totalCount`는 방문 예정·완료 일정의 합이며 생략한 일정은 제외한다. 비율은 정수로 반올림하고 대상이 없으면 0을 반환한다. 일정 연결이 없는 인증 응답의 `progress`는 null이다. 재전송에는 저장된 최초 응답을 반환하므로 현재 진행률은 계획 상세에서 다시 조회한다.

#### GPS 검증 정책

| 검증 항목 | 기준 |
|---|---|
| 위도 | -90 이상 90 이하 |
| 경도 | -180 이상 180 이하 |
| GPS 정확도 | 0 초과 100m 이하 |
| 관광지 거리 | 200m 이하 |
| 위치 측정 시각 | 서버 시각 기준 최근 60초, 미래 시각 거절 |
| 요청 식별값 | 동일 회원 내 유일 |
| 여행 일정 | 회원 소유 및 관광지 일치 |

관광지와의 거리는 서버에서 Haversine 공식을 이용하여 계산한다.

클라이언트가 전달한 거리 및 인증 성공 여부는 신뢰하지 않는다.

GPS 측정값은 위조될 가능성이 있으므로 브라우저 GPS만으로 완전한 부정 인증 방지를 보장하지 않는다.

#### 멱등성 정책

- 프론트엔드는 방문 인증 요청마다 UUID를 생성한다.
- 네트워크 오류로 재시도하는 경우 동일 requestKey를 사용한다.
- 동일 회원 및 동일 requestKey 요청은 기존 인증 결과를 반환한다.
- 정상적인 재시도는 200과 저장된 기존 응답을 반환한다. 이전 스키마에서 저장되어 해당 키의 해시와 응답이 없는 요청은 새 키를 사용해야 한다.
- 동일 requestKey에 다른 요청 내용이 전달되면 409를 반환한다.
- 새로운 방문은 새로운 requestKey를 사용한다.

#### 트랜잭션 처리

```text
BEGIN
    요청 중복 여부 확인
    회원 및 관광지 검증
    GPS 검증
    최초 방문 여부 확인
    방문 기록 저장
    최초 방문 보상 지급
    여행 일정 방문 상태 변경
    여행 계획 버전 갱신
COMMIT
```

#### 예외 처리

| HTTP | Error Code | 조건 |
|---|---|---|
| 400 | INVALID_COORDINATE | 잘못된 좌표 |
| 400 | VALIDATION_FAILED | 필수값 누락 |
| 403 | ACCESS_DENIED | 타인 일정 접근 |
| 404 | RESOURCE_NOT_FOUND | 관광지 없음 |
| 409 | IDEMPOTENCY_KEY_CONFLICT | 동일 Key의 다른 요청 |
| 422 | GPS_ACCURACY_LOW | 정확도 100m 초과 |
| 422 | VISIT_OUT_OF_RANGE | 거리 200m 초과 |
| 422 | INVALID_VISIT_TIME | 위치 측정 시각 오류 |
| 422 | PLAN_ITEM_MISMATCH | 일정과 관광지 불일치 |

---

### 12.2 방문 기록 목록 및 상세

- `GET /api/v1/visits`는 본인 방문 기록을 `content`, `page`, `size`, `totalElements`, `totalPages`, `hasNext`로 반환한다.
- 목록은 `regionId`(해당 지역 및 바로 아래 지역), `attractionId`, `startDate`, `endDate`로 검색할 수 있다. 날짜는 선택 입력이며 한국 시간 기준 양끝 날짜를 포함한다.
- 정렬은 `visitedAt,desc`(기본) 또는 `visitedAt,asc`다. 페이지는 0부터 시작하며 기본 크기는 20, 최대 100이다.
- `GET /api/v1/visits/{visitId}`는 목록 항목 한 건과 같은 형식으로 관광지명·지역·방문 시각·거리·GPS 정확도·연결된 일정·최초 방문 여부·지급 보상을 반환한다. 보상이 없으면 `reward`는 null이다. 타인의 기록과 없는 기록은 404를 반환한다.
- 최초 방문 여부는 필터에 걸린 목록 순서가 아닌, 해당 회원이 그 관광지에서 최초로 저장한 방문을 기준으로 계산한다.

## 13. 보상 및 인벤토리 API

### 13.1 RWD-001 보상 이력 조회

```http
GET /api/v1/rewards/history
```

본인 보상 이력만 조회한다. `page`는 0부터 시작하고 `size`는 기본 20, 최대 100이다. 기본 정렬은 `grantedAt,desc`이고 `grantedAt,asc`도 지원한다. 응답의 `data`는 `content`, `page`, `size`, `totalElements`, `totalPages`, `hasNext`를 포함한다.

#### Response Item

```json
{
  "rewardHistoryId": 901,
  "attractionId": 101,
  "attractionName": "해운대",
  "visitId": 801,
  "memberObjectId": 1001,
  "objectId": 11,
  "objectName": "해운대 오브젝트",
  "imageUrl": "/objects/haeundae.png",
  "grantedAt": "2026-12-20T12:00:03+09:00"
}
```

### 13.2 RWD-002 관광지 보상 미리보기

```http
GET /api/v1/attractions/{attractionId}/reward
```

#### Response Data

```json
{
  "attractionId": 101,
  "firstVisit": false,
  "rewardAvailable": false,
  "reward": {
    "objectId": 11,
    "name": "해운대 오브젝트",
    "imageUrl": "/objects/haeundae.png"
  }
}
```

활성 보상 규칙 또는 오브젝트가 없으면 `reward`는 `null`이다. 이미 방문했다면 보상 후보는 표시할 수 있지만 `rewardAvailable`은 `false`다.

미리보기 결과는 실제 지급을 보장하지 않는다.

보상 지급은 GPS 방문 인증 트랜잭션에서 최종 결정한다.

### 13.3 INV-001 인벤토리 조회

```http
GET /api/v1/inventory/objects?placed=false&page=0&size=20
```

로그인한 회원의 개별 보유 오브젝트를 페이지로 조회한다. `placed`를 생략하면 전체, `true`는 배치됨, `false`는 미배치만 조회한다. `category`로 종류를 검색할 수 있다. 정렬은 `acquiredAt,desc`(기본) 또는 `acquiredAt,asc`를 사용한다. 페이지는 0부터 시작하며 기본 크기는 20, 최대 100이다.

#### Response Item

```json
{
  "memberObjectId": 1001,
  "objectId": 11,
  "name": "해운대 오브젝트",
  "imageUrl": "/objects/haeundae.png",
  "category": "BUILDING",
  "rotatable": true,
  "width": 2,
  "height": 2,
  "placed": false,
  "acquiredAt": "2026-12-20T12:00:03+09:00"
}
```

동일 종류의 오브젝트라도 개별 memberObjectId로 관리한다.

### 13.4 INV-002 오브젝트 상세 및 추억 조회

```http
GET /api/v1/inventory/objects/{memberObjectId}
```

#### Response Data

```json
{
  "memberObjectId": 1001,
  "objectId": 11,
  "name": "해운대 오브젝트",
  "imageUrl": "/objects/haeundae.png",
  "visit": {
    "visitId": 801,
    "attractionId": 101,
    "attractionName": "해운대",
    "visitedAt": "2026-12-20T12:00:03+09:00"
  },
  "record": {
    "recordId": 1101,
    "title": "해운대 여행",
    "content": "겨울 바다를 보며 산책했다.",
    "photos": [
      {
        "photoId": 1201,
        "imageUrl": "/records/1101/photo.jpg"
      }
    ]
  }
}
```

여행 일기가 존재하지 않는 경우 record는 NULL로 반환한다.

여행섬 배치 저장 과정에서 placementId가 변경될 수 있으므로 추억 조회는 memberObjectId를 기준으로 수행한다.

다른 회원의 보유 오브젝트와 조회할 수 없는 ID는 404를 반환한다. 보상 방문이 없으면 `visit`은 null이며 삭제된 일기는 제외한다.

### 13.5 오브젝트 도감 조회

`GET /api/v1/objects`는 로그인 회원에게 활성 오브젝트 종류별 획득 여부와 활성 보상 조건(`acquisitionConditions`)을 제공한다. 응답은 `content`, `collectedCount`, `totalCount`, `percentage`를 포함한다. 같은 종류를 여러 개 획득해도 수집률에는 한 번만 집계한다. 수집 대상이 없으면 수집률은 0이다.

---

## 14. 여행섬 API

### 14.1 ISL-001 내 여행섬 조회

```http
GET /api/v1/islands/me
```

#### Response Data

```json
{
  "islandId": 201,
  "name": "나의 여행섬",
  "width": 10,
  "height": 10,
  "visibility": "PRIVATE",
  "version": 3,
  "placements": [
    {
      "placementId": 1301,
      "memberObjectId": 1001,
      "objectId": 11,
      "name": "해운대 오브젝트",
      "imageUrl": "/objects/haeundae.png",
      "width": 2,
      "height": 2,
      "gridX": 3,
      "gridY": 4,
      "rotation": 0
    }
  ]
}
```

회원가입 시 여행섬이 생성되므로 GET 요청에서 여행섬을 신규 생성하지 않는다.

여행섬이 존재하지 않는 기존 회원은 `404 ISLAND_NOT_FOUND`를 받으며, 생성은 마이그레이션 또는 별도 복구 절차에서 처리한다. 아직 배치한 오브젝트가 없으면 `placements`는 빈 배열이다. 응답에 섬의 `theme`와 `description`도 포함한다.

### 14.2 ISL-002 여행섬 정보 수정

```http
PATCH /api/v1/islands/me
```

```json
{
  "name": "나의 부산 여행섬",
  "visibility": "PUBLIC",
  "expectedVersion": 3
}
```

#### Response Data

```json
{
  "islandId": 201,
  "name": "나의 부산 여행섬",
  "visibility": "PUBLIC",
  "version": 4
}
```

이름과 공개 범위 중 하나 이상을 보낸다. 현재 버전이 일치해야 하며 값이 바뀌면 버전이 1 증가한다. 같은 값을 보낸 경우 버전은 유지한다.

### 14.3 ISL-003 전체 배치 일괄 저장

```http
PUT /api/v1/islands/me/placements
```

#### Request

```json
{
  "expectedVersion": 4,
  "placements": [
    {
      "memberObjectId": 1001,
      "gridX": 3,
      "gridY": 4,
      "rotation": 0
    },
    {
      "memberObjectId": 1002,
      "gridX": 6,
      "gridY": 2,
      "rotation": 90
    }
  ]
}
```

#### 요청 필드

| 필드 | 자료형 | 필수 | 설명 |
|---|---|---|---|
| expectedVersion | Integer | Y | 수정 기준 버전 |
| placements | Array | Y | 최종 전체 배치 |
| memberObjectId | Long | Y | 개별 보유 오브젝트 |
| gridX | Integer | Y | 논리 X좌표 |
| gridY | Integer | Y | 논리 Y좌표 |
| rotation | Integer | Y | 회전 방향 |

#### Response Data

```json
{
  "islandId": 201,
  "version": 5,
  "placementCount": 2,
  "updatedAt": "2026-12-20T15:00:00+09:00"
}
```

#### 서버 검증

1. 여행섬 소유권 검증
2. expectedVersion 검증
3. 모든 memberObjectId 소유권 검증
4. 동일 오브젝트 중복 배치 검증
5. 회전값 검증
6. 회전된 오브젝트 점유 크기 계산
7. 여행섬 영역 검증
8. 오브젝트 간 충돌 검증
9. 전체 배치 저장
10. 여행섬 버전 증가

#### 회전값 기본안

```text
0, 90, 180, 270
```

#### 영역 검증

```text
gridX >= 0
gridY >= 0
gridX + rotatedWidth <= islandWidth
gridY + rotatedHeight <= islandHeight
```

회전이 허용되지 않는 오브젝트는 0도만 배치할 수 있다. 90도와 270도 회전 시 점유 영역의 가로·세로를 교환한다. 오브젝트 점유 크기는 서버가 DB에서 조회한다.

클라이언트가 전달한 오브젝트 크기를 신뢰하지 않는다.

#### 빈 배치 저장

```json
{
  "expectedVersion": 5,
  "placements": []
}
```

전체 오브젝트를 여행섬에서 제거한다.

회원이 획득한 오브젝트 자체는 삭제하지 않는다.

#### 예외 처리

| HTTP | Error Code |
|---|---|
| 400 | VALIDATION_FAILED |
| 403 | OBJECT_NOT_OWNED |
| 409 | VERSION_CONFLICT |
| 422 | OBJECT_COLLISION |
| 422 | OBJECT_OUT_OF_BOUNDS |
| 422 | DUPLICATE_PLACEMENT |
| 422 | INVALID_ROTATION |

#### 버전 충돌 응답

```json
{
  "success": false,
  "code": "VERSION_CONFLICT",
  "message": "여행섬 정보가 변경되었습니다. 최신 정보를 확인해주세요.",
  "data": null,
  "timestamp": "2026-12-20T06:00:00Z",
  "path": "/api/v1/islands/me/placements"
}
```

프론트엔드는 충돌 발생 시 최신 여행섬을 다시 조회하고 사용자에게 저장 여부를 안내한다.

### 14.4 ISL-004 공개 여행섬 조회

```http
GET /api/v1/islands/{islandId}
```

### 14.5 ISL-005 회원 공개 여행섬 조회

```http
GET /api/v1/members/{memberId}/island
```

두 기존 API를 유지한다.

공개 여행섬만 비소유자가 조회할 수 있다.

여행섬이 공개되어 있더라도 연결된 비공개 여행 일기 및 상세 GPS 정보는 노출하지 않는다.

공개 조회 응답에 `likes.likeCount`와 `likes.liked`를 포함한다. 비로그인 조회의 `liked`는 false이다.

### 14.6 공개 여행섬 좋아요 등록 및 취소

`POST /api/v1/islands/{islandId}/likes`로 등록하고 `DELETE /api/v1/islands/{islandId}/likes`로 취소한다. 로그인 회원은 다른 회원의 공개 섬에만 요청할 수 있다. 성공하면 최신 `likeCount`와 `liked`를 반환한다. 같은 요청을 반복해도 중복 등록되지 않는다.

---

## 15. 여행 기록 API

### 15.1 REC-001 여행 일기 작성

```http
POST /api/v1/visits/{visitId}/records
```

#### Request

```json
{
  "title": "해운대에서 보낸 하루",
  "content": "겨울 바다를 보며 산책했다.",
  "visibility": "PRIVATE"
}
```

#### Response Data

```json
{
  "recordId": 1101,
  "visitId": 801,
  "title": "해운대에서 보낸 하루",
  "visibility": "PRIVATE",
  "createdAt": "2026-12-20T20:00:00+09:00"
}
```

#### 처리 정책

- 방문 기록 존재 여부 검증
- 방문 기록 소유권 검증
- 기존 일기 존재 여부 확인
- 방문 기록당 하나의 일기만 생성한다. 삭제된 일기도 방문당 유일성 검사에 포함한다.
- 공개 범위를 생략하면 PRIVATE로 설정한다.
- DB UNIQUE 제약조건 적용

#### 예외

| HTTP | Error Code |
|---|---|
| 403 | ACCESS_DENIED |
| 404 | RESOURCE_NOT_FOUND |
| 409 | RECORD_ALREADY_EXISTS |

### 15.2 REC-002 여행 일기 목록

```http
GET /api/v1/records?page=0&size=20
```

### 15.3 REC-003 여행 일기 상세

```http
GET /api/v1/records/{recordId}
```

공개 일기는 비회원도 조회할 수 있으며 비공개 일기는 소유자만 조회할 수 있다. 비공개 일기에 접근할 권한이 없으면 404를 반환한다.

### 15.4 REC-004 여행 일기 수정

```http
PATCH /api/v1/records/{recordId}
```

```json
{
  "title": "수정된 여행 일기",
  "content": "여행 기록 수정",
  "visibility": "PRIVATE"
}
```

### 15.5 REC-005 여행 일기 삭제

```http
DELETE /api/v1/records/{recordId}
```

여행 일기 삭제 시 방문 기록, 보상 이력, 보유 오브젝트는 유지한다.

### 15.6 REC-006 여행 사진 등록

```http
POST /api/v1/records/{recordId}/photos
```

HTTP(S) 이미지 URL 또는 `/uploads/records/photo.jpg` 같은 서비스 내부 경로를 `imageUrl`에 전달한다. 사진은 일기당 최대 10장 등록할 수 있다. `displayOrder`는 선택이며 기본값은 0이다.

`DELETE /api/v1/records/{recordId}/photos/{photoId}`는 해당 일기의 사진 메타데이터를 삭제한다. 일기 삭제 시에도 연결된 사진 메타데이터를 함께 삭제한다.

---

## 16. 알림 API

### 16.1 NTF-001 알림 목록 조회

```http
GET /api/v1/notifications?page=0&size=20
```

#### Response Data

```json
{
  "content": [
    {
      "notificationId": 1401,
      "type": "AI_PLAN_SUGGESTION",
      "title": "여행 일정 변경 제안",
      "content": "방문 예정 관광지의 강수확률이 80%로 변경되었습니다.",
      "targetType": "AI_PLAN_SUGGESTION",
      "targetId": 702,
      "read": false,
      "createdAt": "2026-12-18T10:00:00+09:00"
    }
  ],
  "page": 0,
  "size": 20,
  "totalElements": 1,
  "totalPages": 1,
  "hasNext": false,
  "unreadCount": 1
}
```

#### 알림 유형

| 유형 | 설명 |
|---|---|
| AI_PLAN_SUGGESTION | AI 일정 변경 제안 |
| REWARD_GRANTED | 방문 보상 획득 |
| COMMUNITY_COMMENT | 게시글 댓글 |
| COMMUNITY_ANSWER | Q&A 답변 |
| SYSTEM | 시스템 알림 |

### 16.2 NTF-002 알림 읽음 처리

```http
PATCH /api/v1/notifications/{notificationId}/read
```

성공 응답: 204 No Content. 이미 읽은 알림은 다시 요청해도 성공하며, 본인 소유가 아니거나 없는 알림은 404를 반환한다.

### 16.3 NTF-003 전체 알림 읽음 처리

```http
PATCH /api/v1/notifications/read-all
```

성공 응답: 204 No Content

### 16.4 알림 갱신 방식

초기 구현은 REST API 기반 Polling을 사용한다.

프론트엔드는 로그인 상태에서 일정 주기로 알림을 조회한다.

30~60초 조회 주기를 기본안으로 하며, 화면 비활성화 시 불필요한 요청을 제한한다.

SSE 또는 WebSocket은 후속 고도화 대상으로 분류한다.

---

## 17. 외부 날씨 API

### 17.1 EXT-001 날씨 조회

```http
GET /api/v1/external/weather?latitude=35.16&longitude=129.16&date=2026-12-20
```

#### Response Data

```json
{
  "latitude": 35.16,
  "longitude": 129.16,
  "date": "2026-12-20",
  "provider": "OPEN_WEATHER_MAP",
  "fetchedAt": "2026-12-18T10:00:00+09:00",
  "forecasts": [
    {
      "forecastAt": "2026-12-20T12:00:00+09:00",
      "temperature": 12.5,
      "precipitationProbability": 80,
      "weatherCode": "RAIN"
    }
  ]
}
```

#### 처리 정책

- 외부 API 응답을 공통 DTO로 정규화한다.
- 강수확률은 0~100 범위로 반환한다.
- Redis 캐시를 우선 조회한다.
- 캐시 미존재 시 외부 API를 호출한다.
- 예보 조회 실패 시 임의의 날씨 정보를 반환하지 않는다.
- 외부 API Key는 서버에서만 관리한다.

날씨 조회 API와 내부 Scheduler는 공통 WeatherService를 활용한다.

---

## 18. 커뮤니티 및 Q&A API 보완

기존 게시글 및 댓글 API를 유지한다.

Q&A는 게시글 유형을 이용하여 구분하는 방식을 기본안으로 한다.

게시글 상세 응답은 `data.post`, `data.imageUrls`, `data.likes`를 포함한다. `planId`와 `islandId`는 본인의 공개 리소스만 연결할 수 있으며, 연결된 리소스가 비공개로 바뀌면 조회 응답에서 해당 ID는 null이다. 게시글 수정에서 `imageUrls`를 보내면 첨부 전체를 교체한다.

좋아요는 `PUT /api/v1/posts/{postId}/likes/me`로 등록하고 같은 경로에 `DELETE`를 보내 취소한다. 두 요청 모두 `200`과 `likeCount`, `liked`를 반환한다.

### 18.1 Q&A 질문 등록

```http
POST /api/v1/posts
```

```json
{
  "boardType": "QNA",
  "title": "부산 여행 질문",
  "content": "부산에서 대중교통으로 갈 수 있는 관광지가 궁금합니다."
}
```

### 18.2 Q&A 질문 목록

```http
GET /api/v1/posts?boardType=QNA&page=0&size=20
```

### 18.3 Q&A 답변 등록

```http
POST /api/v1/posts/{postId}/comments
```

```json
{
  "content": "지하철을 이용하면 여러 관광지를 방문할 수 있습니다."
}
```

### 18.4 기존 CRUD 활용

| 기능 | 기존 API |
|---|---|
| 질문 작성 | COM-001 |
| 질문 목록 | COM-002 |
| 질문 상세 | COM-003 |
| 질문 수정 | COM-004 |
| 질문 삭제 | COM-005 |
| 답변 작성 | COM-006 |
| 답변 목록 | COM-007 |
| 답변 수정 | COM-008 |
| 답변 삭제 | COM-009 |

Q&A 필수 기능에 해당하는 API는 P0로 상향한다.

게시판 유형은 OpenAPI와 DB에 맞춰 `boardType`으로 받는다.

Q&A 질문 작성자는 `PATCH /api/v1/posts/{postId}/accepted-answer`에 `commentId`를 보내 해당 질문의 최상위 답변을 채택할 수 있다. 다른 답변을 채택하면 이전 채택을 해제한다.

---

## 19. 공통 오류 코드

### 19.1 인증 및 회원

| Error Code | HTTP | 설명 |
|---|---:|---|
| INVALID_REQUEST | 400 | 잘못된 요청 |
| VALIDATION_FAILED | 400 | 입력값 검증 실패 |
| PASSWORD_MISMATCH | 400 | 비밀번호 불일치 |
| TERMS_NOT_AGREED | 400 | 필수 약관 미동의 |
| INVALID_CREDENTIALS | 401 | 로그인 실패 |
| INVALID_TOKEN | 401 | 유효하지 않은 토큰 |
| TOKEN_EXPIRED | 401 | 토큰 만료 |
| REFRESH_TOKEN_REVOKED | 401 | 폐기된 Refresh Token |
| INVALID_RESET_TOKEN | 401 | 재설정 토큰 오류 |
| ACCESS_DENIED | 403 | 접근 권한 없음 |
| RESOURCE_NOT_FOUND | 404 | 리소스 없음 |
| DUPLICATE_LOGIN_ID | 409 | 로그인 ID 중복 |
| DUPLICATE_EMAIL | 409 | 이메일 중복 |

### 19.2 여행 계획 및 AI

| Error Code | HTTP | 설명 |
|---|---:|---|
| INVALID_TRAVEL_DATE | 400 | 여행 날짜 오류 |
| VERSION_CONFLICT | 409 | 버전 불일치 |
| SUGGESTION_EXPIRED | 409 | 제안 만료 |
| SUGGESTION_ALREADY_PROCESSED | 409 | 처리된 제안 |
| INVALID_PLAN_STATUS | 422 | 허용되지 않는 상태 변경 |
| VISITED_ITEM_MODIFICATION | 422 | 방문 완료 일정 변경 |
| AI_RESPONSE_INVALID | 422 | AI 제안 데이터 검증 실패 |

### 19.3 GPS 및 여행 기록

| Error Code | HTTP | 설명 |
|---|---:|---|
| INVALID_COORDINATE | 400 | 좌표 범위 오류 |
| IDEMPOTENCY_KEY_CONFLICT | 409 | 요청 식별값 충돌 |
| GPS_ACCURACY_LOW | 422 | GPS 정확도 기준 미충족 |
| VISIT_OUT_OF_RANGE | 422 | 관광지 인증 반경 초과 |
| INVALID_VISIT_TIME | 422 | 위치 측정 시각 오류 |
| PLAN_ITEM_MISMATCH | 422 | 여행 일정과 관광지 불일치 |
| RECORD_ALREADY_EXISTS | 409 | 방문 기록에 일기 존재 |

### 19.4 여행섬

| Error Code | HTTP | 설명 |
|---|---:|---|
| OBJECT_NOT_OWNED | 403 | 보유하지 않은 오브젝트 |
| OBJECT_COLLISION | 422 | 오브젝트 충돌 |
| OBJECT_OUT_OF_BOUNDS | 422 | 여행섬 영역 초과 |
| DUPLICATE_PLACEMENT | 422 | 동일 오브젝트 중복 배치 |
| INVALID_ROTATION | 422 | 허용되지 않는 회전값 |

### 19.5 파일 및 외부 서비스

| Error Code | HTTP | 설명 |
|---|---:|---|
| FILE_TOO_LARGE | 413 | 파일 크기 초과 |
| UNSUPPORTED_FILE_TYPE | 415 | 지원하지 않는 파일 형식 |
| RATE_LIMIT_EXCEEDED | 429 | 요청 횟수 초과 |
| INTERNAL_SERVER_ERROR | 500 | 내부 서버 오류 |
| EXTERNAL_API_ERROR | 502 | 외부 API 오류 |
| SERVICE_UNAVAILABLE | 503 | 서비스 이용 불가 |
| EXTERNAL_API_TIMEOUT | 504 | 외부 API 시간 초과 |

기존 ERROR_CODES.md에 동일한 의미의 오류 코드가 존재하는 경우 기존 이름을 우선 사용하고 중복 코드를 생성하지 않는다.

---

## 20. DTO 패키지 구성

```text
com.ssafy.myrealssafy
├── global
│   ├── response
│   │   ├── ApiResponse.java
│   │   ├── ErrorResponse.java
│   │   └── PageResponse.java
│   └── exception
│       ├── ErrorCode.java
│       ├── BusinessException.java
│       └── GlobalExceptionHandler.java
│
├── auth
│   └── dto
│       ├── request
│       │   ├── SignupRequest.java
│       │   ├── LoginRequest.java
│       │   ├── PasswordResetRequest.java
│       │   └── PasswordResetConfirmRequest.java
│       └── response
│           ├── SignupResponse.java
│           └── TokenResponse.java
│
├── attraction
│   └── dto
│       ├── request
│       │   └── AttractionSearchRequest.java
│       └── response
│           ├── AttractionSummaryResponse.java
│           └── AttractionDetailResponse.java
│
├── plan
│   └── dto
│       ├── request
│       │   ├── PlanCreateRequest.java
│       │   ├── PlanUpdateRequest.java
│       │   ├── PlanItemRequest.java
│       │   └── PlanOrderUpdateRequest.java
│       └── response
│           ├── PlanDetailResponse.java
│           └── PlanVersionResponse.java
│
├── ai
│   └── dto
│       ├── request
│       │   ├── ConversationCreateRequest.java
│       │   ├── AiMessageRequest.java
│       │   ├── PlanSuggestionRequest.java
│       │   └── SuggestionApproveRequest.java
│       └── response
│           ├── ConversationResponse.java
│           ├── AiMessageResponse.java
│           ├── PlanSuggestionResponse.java
│           └── WeatherEvidenceResponse.java
│
├── visit
│   └── dto
│       ├── request
│       │   └── VisitCreateRequest.java
│       └── response
│           └── VisitCreateResponse.java
│
├── island
│   └── dto
│       ├── request
│       │   ├── IslandUpdateRequest.java
│       │   ├── IslandPlacementRequest.java
│       │   └── IslandPlacementSaveRequest.java
│       └── response
│           ├── IslandDetailResponse.java
│           └── IslandPlacementSaveResponse.java
│
├── inventory
│   └── dto
│       └── response
│           ├── InventoryObjectResponse.java
│           └── ObjectMemoryResponse.java
│
└── record
    └── dto
        ├── request
        │   └── RecordWriteRequest.java
        └── response
            └── RecordDetailResponse.java
```

DTO 클래스명은 기존 OpenAPI Schema 이름과 대조하여 통일한다.

DB 매핑 DTO와 외부 API Request 및 Response DTO를 분리한다.

---

## 21. 프론트엔드 API 연동 구조

```text
front/src
├── api
│   ├── client.js
│   ├── authApi.js
│   ├── memberApi.js
│   ├── attractionApi.js
│   ├── planApi.js
│   ├── aiApi.js
│   ├── visitApi.js
│   ├── rewardApi.js
│   ├── inventoryApi.js
│   ├── islandApi.js
│   ├── recordApi.js
│   ├── communityApi.js
│   └── notificationApi.js
│
├── stores
│   ├── authStore.js
│   ├── planStore.js
│   ├── islandStore.js
│   └── notificationStore.js
│
└── utils
    ├── errorHandler.js
    └── geolocation.js
```

### 21.1 Axios 공통 설정

```javascript
import axios from 'axios'

const api = axios.create({
  baseURL: import.meta.env.VITE_API_BASE_URL,
  timeout: 10000,
  withCredentials: true
})

export default api
```

환경변수 예시:

```env
VITE_API_BASE_URL=http://localhost:8080/api/v1
```

AI 동기 요청은 일반 API와 별도의 Timeout을 적용한다.

### 21.2 여행섬 API 연동 예시

```javascript
import api from './client'

export const getMyIsland = () =>
  api.get('/islands/me')

export const saveIslandPlacements = (payload) =>
  api.put('/islands/me/placements', payload)
```

### 21.3 프론트엔드 오류 처리

| Error Code | UI 처리 |
|---|---|
| TOKEN_EXPIRED | 토큰 재발급 시도 |
| INVALID_TOKEN | 인증 초기화 및 로그인 이동 |
| ACCESS_DENIED | 권한 안내 |
| VERSION_CONFLICT | 최신 데이터 재조회 |
| GPS_ACCURACY_LOW | 위치 재측정 안내 |
| VISIT_OUT_OF_RANGE | 관광지 접근 안내 |
| OBJECT_COLLISION | 충돌 위치 표시 |
| OBJECT_OUT_OF_BOUNDS | 배치 범위 안내 |
| SUGGESTION_EXPIRED | 변경 제안 만료 안내 |
| SERVICE_UNAVAILABLE | 잠시 후 재시도 안내 |

토큰 재발급 요청 자체가 실패한 경우 무한 재발급을 수행하지 않는다.

---

## 22. API 보안 정책

- JWT Access Token 서명 및 만료 검증
- Refresh Token HttpOnly Cookie 적용
- Redis Refresh Token 해시 저장
- Refresh Token Rotation 적용
- 회원 및 리소스 소유권 검증
- 관리자 API 권한 분리
- Request DTO 입력값 검증
- SQL Injection 방지
- 비밀번호 및 토큰 로그 출력 금지
- 외부 API Key 서버 측 관리
- 파일 형식 및 크기 검증
- 로그인 및 비밀번호 재설정 요청 횟수 제한
- AI 요청 횟수 제한
- Cookie 기반 인증 API의 CSRF 방어
- 운영 환경 HTTPS 적용
- CORS 허용 Origin 명시

---

## 23. API 통합 테스트 시나리오

| ID | 테스트 항목 | 기대 결과 |
|---|---|---|
| API-TC-001 | 회원가입 성공 | 회원 및 10 × 10 여행섬 생성 |
| API-TC-002 | 여행섬 생성 실패 | 회원가입 전체 롤백 |
| API-TC-003 | 중복 ID 회원가입 | 409 반환 |
| API-TC-004 | 로그인 성공 | Access Token 및 Refresh Cookie |
| API-TC-005 | Refresh Token 재발급 | 기존 토큰 폐기 |
| API-TC-006 | 로그아웃 | Redis 세션 삭제 |
| API-TC-007 | 비밀번호 재설정 토큰 재사용 | 인증 실패 |
| API-TC-008 | 실내 관광지 검색 | INDOOR 관광지 반환 |
| API-TC-009 | 일정 수정 버전 충돌 | 409 반환 |
| API-TC-010 | 비회원 챗봇 요청 | 401 반환 |
| API-TC-011 | 타인 AI 대화 조회 | 접근 거부 |
| API-TC-012 | AI 일정 제안 생성 | PENDING 상태 |
| API-TC-013 | 날씨 강수확률 69% | 변경 제안 미생성 |
| API-TC-014 | 날씨 강수확률 70% | 변경 검토 |
| API-TC-015 | 동일 위험 지속 | 중복 제안 미생성 |
| API-TC-016 | AI 제안 승인 전 | 기존 일정 유지 |
| API-TC-017 | AI 제안 승인 | 실제 일정 반영 |
| API-TC-018 | 오래된 AI 제안 승인 | 409 반환 |
| API-TC-019 | 방문 완료 일정 변경 | 422 반환 |
| API-TC-020 | GPS 거리 200m | 거리 조건 충족 |
| API-TC-021 | GPS 거리 200m 초과 | 인증 실패 |
| API-TC-022 | GPS 정확도 100m | 정확도 조건 충족 |
| API-TC-023 | GPS 정확도 100m 초과 | 인증 실패 |
| API-TC-024 | 최초 방문 | 설정된 보상 지급 |
| API-TC-025 | 재방문 | 방문 기록만 저장 |
| API-TC-026 | 동일 요청 Key 재전송 | 기존 결과 반환 |
| API-TC-027 | 타인 오브젝트 배치 | 403 반환 |
| API-TC-028 | 오브젝트 충돌 | 422 반환 |
| API-TC-029 | 여행섬 영역 초과 | 422 반환 |
| API-TC-030 | 여행섬 버전 충돌 | 409 반환 |
| API-TC-031 | 빈 배치 저장 | 모든 배치 제거 |
| API-TC-032 | 방문 인증 기반 일기 작성 | 201 반환 |
| API-TC-033 | 동일 방문 일기 중복 | 409 반환 |
| API-TC-034 | 비공개 여행섬 접근 | 접근 거부 |
| API-TC-035 | AI 알림 조회 | 변경 제안 연결 정보 반환 |
| API-TC-036 | 회원 탈퇴 | 회원 정책 및 세션 폐기 적용 |

---

## 24. OpenAPI 및 Apidog 반영 체크리스트

### 공통

- [ ] OpenAPI 문서 버전 1.1 반영
- [ ] Base URL /api/v1 유지
- [ ] 기존 operationId 유지
- [ ] 신규 operationId 중복 검증
- [ ] Request Schema 필수값 정의
- [ ] Response Schema 구체화
- [ ] HTTP 상태 코드 정합성 확인
- [ ] 공통 Error Response 적용
- [ ] Security Scheme 확인

### 인증

- [ ] 회원가입 응답에 기본 여행섬 정보 추가
- [ ] 회원가입 관련 테이블에 islands 추가
- [ ] Refresh Token Cookie 계약 통일
- [ ] 로그인 ID 중복 확인 API 추가
- [ ] 이메일 중복 확인 API 추가
- [ ] 비밀번호 재설정 API 추가
- [ ] 비밀번호 변경 API 추가
- [ ] 회원 탈퇴 P0 반영

### AI 및 날씨

- [ ] conversationType 추가
- [ ] CHATBOT, PLANNER 유형 정의
- [ ] triggerType 추가
- [ ] weatherEvidence 추가
- [ ] AI 제안 상세 비교 응답 추가
- [ ] AI 제안 승인 버전 검증
- [ ] AI 변경 제안 알림 연결
- [ ] 강수확률 단위 통일

### GPS 및 여행섬

- [ ] accuracy 필드 확인
- [ ] measuredAt 필드 확인
- [ ] requestKey 필드 확인
- [ ] 최초 방문 보상 응답 정의
- [ ] 기본 여행섬 크기 10 × 10 반영
- [ ] expectedVersion 통일
- [ ] memberObjectId 기반 배치 저장
- [ ] 여행섬 충돌 오류 코드 추가
- [ ] 방문 기록별 여행 일기 제약 반영

### 검증

- [ ] OpenAPI 문법 검증
- [ ] Schema 참조 검증
- [ ] Path Parameter 검증
- [ ] Apidog Import
- [ ] Swagger UI 표시 확인
- [ ] 프론트엔드 Mock API 테스트
- [ ] 백엔드 Controller 테스트
- [ ] 실제 API 통합 테스트

---

## 25. 기존 문서 정합성 수정 목록

| 기존 문서 항목 | 통일할 API 경로 |
|---|---|
| 회원 찜 목록 | GET /bookmarks |
| 관광지 찜 등록 | POST /attractions/{attractionId}/bookmark |
| 관광지 찜 해제 | DELETE /attractions/{attractionId}/bookmark |
| 보상 이력 | GET /rewards/history |
| 보유 오브젝트 목록 | GET /inventory/objects |
| 오브젝트 추억 | GET /inventory/objects/{memberObjectId} |
| 일정 순서 변경 | PUT /plans/{planId}/items/order |
| AI 변경 제안 목록 | GET /ai/plan-suggestions |
| AI 대화 및 메시지 조회 | GET /ai/conversations/{conversationId} |
| 여행 일기 작성 | POST /visits/{visitId}/records |
| 회원 공개 여행섬 | GET /members/{memberId}/island |
| 게시글 좋아요 | PUT /posts/{postId}/likes/me |
| 게시글 좋아요 취소 | DELETE /posts/{postId}/likes/me |

추가 정합성 확인 항목:

- 관광지 유형 필드명은 typeId를 우선 적용한다.
- Refresh Token은 JSON Body가 아닌 HttpOnly Cookie로 전달한다.
- 커뮤니티 관련 테이블명은 최종 ERD의 post_attachments와 일치시킨다.
- 기능 명세서의 요구사항 ID와 API ID를 구분한다.
- 기존 API의 우선순위를 확정 요구사항에 맞춰 조정한다.
- AI 변경 제안 목록, 알림 목록, 주변 관광지 조회 등 핵심 사용자 흐름에 필요한 API는 P0로 검토한다.
- API 목록과 OpenAPI의 실제 Endpoint 개수를 일치시킨다.

---

## 26. 미확정 설계 항목

| 항목 | 기본안 |
|---|---|
| Access Token 유효기간 | 30분 |
| Refresh Token 유효기간 | 7일 |
| 비밀번호 재설정 토큰 TTL | 10분 |
| GPS 측정 시각 허용 범위 | 최근 60초, 미래 시각 거절 |
| 페이지 시작 번호 | 0 |
| 최대 페이지 크기 | 100 |
| AI 요청 Timeout | 60초 제안 |
| 알림 조회 주기 | 30~60초 |
| 오브젝트 회전값 | 0, 90, 180, 270 |
| 이미지 저장소 | 별도 결정 |
| 이미지 업로드 방식 | URL 등록 또는 Multipart 중 결정 |
| 회원 탈퇴 데이터 보존 | [개인정보 제거·여행 데이터 비공개 보존·게시글 작성자 표시 정책](../functional-spec.md#func-mem-009-회원-탈퇴) |
| Access Token 즉시 폐기 | 별도 결정 |
| 신규 AI 제안의 plan_id NULL 허용 | ERD 확인 |
| 여행 계획 상태 코드 | 기존 DDL과 통일 |
| AI 제안 만료 시각 | 방문 예정 시각 및 제안 유형 기준으로 결정 |
| RAG 문서 관리 API | RAG 구현 범위 확정 후 추가 |

위 항목은 확정 비즈니스 정책과 구분하여 관리한다.

---

## 27. 최종 설계 요약

| 항목 | 결과 |
|---|---|
| 기존 API | 102개 |
| 신규 API 후보 | 12개 |
| 추가 적용 시 API | 114개 |
| Base URL | /api/v1 유지 |
| 인증 | JWT + Redis |
| 챗봇 | 기존 AI API 활용 |
| 날씨 모니터링 | 내부 Scheduler |
| AI 일정 변경 | 사용자 승인 후 반영 |
| GPS 인증 | 반경 200m, 정확도 100m 이하 |
| 최초 방문 보상 | 서버 트랜잭션 처리 |
| 여행섬 | 10 × 10, 전체 배치 저장 |
| 동시성 제어 | version 및 멱등성 Key |
| 여행 기록 | 방문 기록 기반 |
| API 문서화 | OpenAPI, Swagger, Apidog |

본 문서는 기존 API 명세서의 변경 계약을 정의한다.

실제 OpenAPI 파일 수정 시 기존 Schema, API ID, 권한, HTTP 상태 코드 및 DB 제약조건을 대조하여 최종 계약을 확정한다.
