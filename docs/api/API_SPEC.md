# TRIPBIT API 명세 및 연동 상세

[메인 README](../../README.md) · [오류 코드](ERROR_CODES.md) · [OpenAPI](openapi.yaml)

## 공통 응답 형식

```json
{
  "success": true,
  "message": "조회 완료",
  "data": {}
}
```

위 응답은 구조 설명용 예시입니다. 데이터 필드는 각 DTO를 따르며, 오류에서는 success=false와 오류 code·message를 반환합니다.

- 운영 기준 주소: `https://tripbit.duckdns.org/api/v1`
- 로컬 기준 주소: `http://localhost:8081/api/v1`
- JSON 필드는 camelCase, 인증 요청은 `Authorization: Bearer ...`를 사용한다.
- 쿠키가 필요한 요청에는 `credentials: include`를 지정한다. FormData 업로드 시 Content-Type은 브라우저가 설정하도록 한다.
- 오류 분기는 message 문자열 대신 code를 기준으로 한다. 일정 버전 충돌은 최신 상세를 조회한 뒤 재시도한다.
- [OpenAPI 원본](openapi.yaml)은 빌드 입력으로 유지한다. 초기 계약의 일부 경로·설명은 현재 구현보다 오래되었으므로 아래 실제 매핑과 컨트롤러 DTO를 함께 확인한다.

## 현재 컨트롤러의 API 목록

경로 변수는 중괄호로 표시한다. 이 표는 경로 목록이며 모든 API가 공개라는 뜻은 아니다. 관리자 경로는 ADMIN, 개인 데이터는 로그인·소유권 검증이 적용된다.

| 메서드 | 경로 | 컨트롤러 |
|---|---|---|
| GET | `/api/v1/admin/attractions` | AdminAttractionController |
| POST | `/api/v1/admin/attractions` | AdminAttractionController |
| POST | `/api/v1/admin/attractions/sync` | AdminAttractionController |
| PATCH | `/api/v1/admin/attractions/{attractionId}` | AdminAttractionController |
| PATCH | `/api/v1/admin/attractions/{attractionId}/active` | AdminAttractionController |
| GET | `/api/v1/admin/comments` | AdminModerationController |
| DELETE | `/api/v1/admin/comments/{commentId}` | AdminModerationController |
| GET | `/api/v1/admin/hot-places` | AdminModerationController |
| PATCH | `/api/v1/admin/hot-places/{hotPlaceId}/hidden` | AdminModerationController |
| GET | `/api/v1/admin/members` | AdminModerationController |
| GET | `/api/v1/admin/members/{memberId}` | AdminModerationController |
| PATCH | `/api/v1/admin/members/{memberId}/status` | AdminModerationController |
| POST | `/api/v1/admin/notices` | NoticeController |
| DELETE | `/api/v1/admin/notices/{noticeId}` | NoticeController |
| PATCH | `/api/v1/admin/notices/{noticeId}` | NoticeController |
| GET | `/api/v1/admin/objects` | AdminRewardController |
| POST | `/api/v1/admin/objects` | AdminRewardController |
| PATCH | `/api/v1/admin/objects/{objectId}` | AdminRewardController |
| GET | `/api/v1/admin/posts` | AdminModerationController |
| PATCH | `/api/v1/admin/posts/{postId}/status` | AdminModerationController |
| GET | `/api/v1/admin/reward-histories` | AdminVisitHistoryController |
| GET | `/api/v1/admin/reward-rules` | AdminRewardController |
| POST | `/api/v1/admin/reward-rules` | AdminRewardController |
| PATCH | `/api/v1/admin/reward-rules/{rewardId}` | AdminRewardController |
| GET | `/api/v1/admin/visits` | AdminVisitHistoryController |
| GET | `/api/v1/ai/conversations` | AiConversationController |
| POST | `/api/v1/ai/conversations` | AiConversationController |
| DELETE | `/api/v1/ai/conversations/{conversationId}` | AiConversationController |
| GET | `/api/v1/ai/conversations/{conversationId}` | AiConversationController |
| POST | `/api/v1/ai/conversations/{conversationId}/messages` | AiConversationController |
| GET | `/api/v1/ai/documents` | RagDocumentController |
| POST | `/api/v1/ai/documents` | RagDocumentController |
| DELETE | `/api/v1/ai/documents/{documentId}` | RagDocumentController |
| GET | `/api/v1/ai/plan-suggestions` | AiPlanSuggestionController |
| POST | `/api/v1/ai/plan-suggestions` | AiPlanSuggestionController |
| GET | `/api/v1/ai/plan-suggestions/{suggestionId}` | AiPlanSuggestionController |
| POST | `/api/v1/ai/plan-suggestions/{suggestionId}/approve` | AiPlanSuggestionController |
| POST | `/api/v1/ai/plan-suggestions/{suggestionId}/reject` | AiPlanSuggestionController |
| GET | `/api/v1/attraction-types` | AttractionCatalogController |
| GET | `/api/v1/attractions` | AttractionCatalogController |
| GET | `/api/v1/attractions/nearby` | AttractionCatalogController |
| GET | `/api/v1/attractions/recommendations` | AttractionCatalogController |
| GET | `/api/v1/attractions/{attractionId}` | AttractionCatalogController |
| DELETE | `/api/v1/attractions/{attractionId}/bookmark` | BookmarkController |
| POST | `/api/v1/attractions/{attractionId}/bookmark` | BookmarkController |
| GET | `/api/v1/attractions/{attractionId}/reward` | RewardPreviewController |
| GET | `/api/v1/auth/check-email` | SignupController |
| GET | `/api/v1/auth/check-id` | SignupController |
| POST | `/api/v1/auth/login` | LoginController |
| POST | `/api/v1/auth/logout` | LoginController |
| POST | `/api/v1/auth/password/reset` | PasswordResetController |
| POST | `/api/v1/auth/password/reset-request` | PasswordResetController |
| POST | `/api/v1/auth/refresh` | LoginController |
| POST | `/api/v1/auth/signup` | SignupController |
| POST | `/api/v1/auth/signup/email-verification` | SignupController |
| GET | `/api/v1/auth/social/connections` | SocialLoginController |
| POST | `/api/v1/auth/social/link` | SocialLoginController |
| DELETE | `/api/v1/auth/social/withdrawal` | SocialLoginController |
| GET | `/api/v1/auth/social/{provider}/authorize` | SocialLoginController |
| GET | `/api/v1/auth/social/{provider}/callback` | SocialLoginController |
| POST | `/api/v1/auth/social/{provider}/link/authorize` | SocialLoginController |
| POST | `/api/v1/auth/social/{provider}/withdrawal/authorize` | SocialLoginController |
| GET | `/api/v1/bookmarks` | BookmarkController |
| DELETE | `/api/v1/comments/{commentId}` | CommunityController |
| PATCH | `/api/v1/comments/{commentId}` | CommunityController |
| GET | `/api/v1/external/weather` | WeatherForecastController |
| GET | `/api/v1/festivals` | FestivalController |
| GET | `/api/v1/hot-places` | HotPlaceController |
| POST | `/api/v1/hot-places` | HotPlaceController |
| DELETE | `/api/v1/hot-places/{hotPlaceId}` | HotPlaceController |
| GET | `/api/v1/hot-places/{hotPlaceId}` | HotPlaceController |
| PATCH | `/api/v1/hot-places/{hotPlaceId}` | HotPlaceController |
| GET | `/api/v1/inventory/objects` | InventoryController |
| GET | `/api/v1/inventory/objects/{memberObjectId}` | InventoryController |
| GET | `/api/v1/islands/me` | IslandController |
| PATCH | `/api/v1/islands/me` | IslandController |
| PUT | `/api/v1/islands/me/placements` | IslandController |
| GET | `/api/v1/islands/{islandId}` | IslandController |
| DELETE | `/api/v1/islands/{islandId}/likes` | IslandController |
| POST | `/api/v1/islands/{islandId}/likes` | IslandController |
| POST | `/api/v1/media/images` | MediaController |
| POST | `/api/v1/media/images/from-url` | MediaController |
| GET | `/api/v1/media/private/{owner}/{file}` | MediaController |
| GET | `/api/v1/media/public/{owner}/{file}` | MediaController |
| DELETE | `/api/v1/members/me` | LoginController |
| GET | `/api/v1/members/me` | MemberProfileController |
| PATCH | `/api/v1/members/me` | MemberProfileController |
| PATCH | `/api/v1/members/me/password` | LoginController |
| GET | `/api/v1/members/me/preferences` | MemberPreferenceController |
| PUT | `/api/v1/members/me/preferences` | MemberPreferenceController |
| GET | `/api/v1/members/{memberId}/island` | IslandController |
| GET | `/api/v1/notices` | NoticeController |
| GET | `/api/v1/notices/{noticeId}` | NoticeController |
| GET | `/api/v1/notifications` | NotificationController |
| PATCH | `/api/v1/notifications/read-all` | NotificationController |
| PATCH | `/api/v1/notifications/{notificationId}/read` | NotificationController |
| GET | `/api/v1/objects` | InventoryController |
| GET | `/api/v1/plans` | TravelPlanController |
| POST | `/api/v1/plans` | TravelPlanController |
| POST | `/api/v1/plans/shares/accept` | PlanShareController |
| DELETE | `/api/v1/plans/{planId}` | TravelPlanController |
| GET | `/api/v1/plans/{planId}` | TravelPlanController |
| PATCH | `/api/v1/plans/{planId}` | TravelPlanController |
| POST | `/api/v1/plans/{planId}/copy` | TravelPlanController |
| POST | `/api/v1/plans/{planId}/days/{dayId}/items` | TravelPlanController |
| GET | `/api/v1/plans/{planId}/expenses` | TravelExpenseController |
| POST | `/api/v1/plans/{planId}/expenses` | TravelExpenseController |
| DELETE | `/api/v1/plans/{planId}/expenses/{expenseId}` | TravelExpenseController |
| PATCH | `/api/v1/plans/{planId}/expenses/{expenseId}` | TravelExpenseController |
| PUT | `/api/v1/plans/{planId}/items/order` | TravelPlanController |
| DELETE | `/api/v1/plans/{planId}/items/{itemId}` | TravelPlanController |
| GET | `/api/v1/plans/{planId}/route` | TravelPlanController |
| POST | `/api/v1/plans/{planId}/route-optimization` | TravelPlanController |
| POST | `/api/v1/plans/{planId}/shares` | PlanShareController |
| DELETE | `/api/v1/plans/{planId}/shares/{shareId}` | PlanShareController |
| PATCH | `/api/v1/plans/{planId}/status` | TravelPlanController |
| PATCH | `/api/v1/plans/{planId}/visibility` | TravelPlanController |
| GET | `/api/v1/posts` | CommunityController |
| POST | `/api/v1/posts` | CommunityController |
| DELETE | `/api/v1/posts/{postId}` | CommunityController |
| GET | `/api/v1/posts/{postId}` | CommunityController |
| PATCH | `/api/v1/posts/{postId}` | CommunityController |
| PATCH | `/api/v1/posts/{postId}/accepted-answer` | CommunityController |
| GET | `/api/v1/posts/{postId}/comments` | CommunityController |
| POST | `/api/v1/posts/{postId}/comments` | CommunityController |
| DELETE | `/api/v1/posts/{postId}/likes/me` | CommunityController |
| PUT | `/api/v1/posts/{postId}/likes/me` | CommunityController |
| GET | `/api/v1/records` | TravelRecordController |
| POST | `/api/v1/records` | TravelRecordController |
| DELETE | `/api/v1/records/{recordId}` | TravelRecordController |
| GET | `/api/v1/records/{recordId}` | TravelRecordController |
| PATCH | `/api/v1/records/{recordId}` | TravelRecordController |
| POST | `/api/v1/records/{recordId}/photos` | TravelRecordController |
| DELETE | `/api/v1/records/{recordId}/photos/{photoId}` | TravelRecordController |
| GET | `/api/v1/regions` | AttractionCatalogController |
| GET | `/api/v1/rewards/history` | RewardHistoryController |
| GET | `/api/v1/tourism-news` | TourismNewsController |
| GET | `/api/v1/transport/buses` | BusController |
| GET | `/api/v1/transport/buses/terminals` | BusController |
| GET | `/api/v1/transport/ktx` | KtxController |
| POST | `/api/v1/transport/recommendations` | TransportRecommendationController |
| GET | `/api/v1/visits` | VisitController |
| POST | `/api/v1/visits` | VisitController |
| POST | `/api/v1/visits/region-arrivals` | RegionArrivalController |
| POST | `/api/v1/visits/region-arrivals/availability` | RegionArrivalController |
| GET | `/api/v1/visits/statistics` | VisitController |
| GET | `/api/v1/visits/{visitId}` | VisitController |
| POST | `/api/v1/visits/{visitId}/records` | TravelRecordController |
| POST | `/api/v1/visits/{visitId}/records/draft` | TravelRecordController |

## 주요 기능의 요청·응답 정책

### 지역 축제

`GET /festivals?regionId={regionId}&startDate=2026-12-22&endDate=2027-01-21&page=0&size=20`

`regionId`에는 `GET /regions`에서 받은 실제 `regionId`를 넣어 주세요. 서버는 조회 기간과 겹치는 행사 전체를 `startDate`, `endDate`, `contentId` 오름차순으로 정렬한 뒤 페이지를 나눕니다. `data.content`와 `data.hasNext`를 사용하면 됩니다. 조회 기간은 시작일을 포함해 최대 90일입니다.

### 회원가입과 로그인

- 아이디는 4~50자이고 영문 또는 숫자로 시작합니다. 이후에는 영문, 숫자, `_`, `-`를 허용합니다.
- 비밀번호는 8자 이상이고 UTF-8 기준 최대 72바이트입니다. `passwordConfirm`은 가입 시 `password`와 일치해야 합니다.
- 이메일은 유효한 이메일 형식이며 최대 255자입니다. 로그인 요청 본문은 `{ "loginId": "...", "password": "..." }`입니다.
- `POST /auth/signup/email-verification`에 `{ "email": "user@example.com" }`를 보내면 `202` 이후 코드 입력칸을 열어 주세요. 코드는 32자리 소문자 16진수이며 10분 동안 유효하고 한 번만 사용할 수 있습니다. 같은 이메일로 60초 안에 재발송하면 `429`입니다.
- `POST /auth/signup`에 기존 필드와 `emailVerificationCode`를 함께 보내 주세요. 인증 코드가 틀리거나 만료되면 `INVALID_EMAIL_VERIFICATION_CODE`가 반환됩니다. 이메일 인증은 새 일반 계정 가입에 적용됩니다.

- 메일 발송에 실패하면 `503 MAIL_DELIVERY_FAILED`가 반환됩니다. `message`를 보여주고 바로 다시 보낼 수 있게 해 주세요. 발송 완료까지 최대 10초 정도 걸릴 수 있으니 버튼을 로딩 상태로 두세요.

백엔드의 메일 발송은 Gmail(`MAIL_SMTP_USERNAME`, `MAIL_SMTP_PASSWORD`)을 우선 사용하고, 비어 있으면 Resend(`AUTH_RESET_MAIL_API_KEY`, `AUTH_RESET_MAIL_FROM`)를 사용합니다. 인증 코드는 Redis에 저장합니다.

### 여행 일정 공유

- 소유자가 `POST /plans/{planId}/shares`에 `{ "role": "EDITOR" }` 또는 `{ "role": "VIEWER" }`를 보내면 `shareId`와 `shareUrl`을 받아요. URL은 복사하거나 카카오톡 메시지에 그대로 넣을 수 있어요.
- 링크의 `/planner#invite=...`에서 `invite` 값을 읽고, 로그인 후 `POST /plans/shares/accept`에 `{ "token": "..." }`을 보내 주세요. 반환된 `planId`로 `GET /plans/{planId}`를 조회합니다. 토큰은 초대 수락 전까지 유지하고 수락 후 주소창에서 제거해 주세요.
- 수락한 일정은 `GET /plans`에 포함됩니다. 상세의 `isOwner`는 공유 관리·삭제 권한에, `canEdit`은 일정 수정 권한에 사용해 주세요. 편집자는 일정 기본 정보와 방문지 추가·삭제·순서 변경을 할 수 있습니다. 공유 링크 관리와 공개 설정은 소유자가 담당합니다.
- 공동 편집에서도 기존 `expectedVersion`을 전달해 주세요. `409 PLAN_VERSION_CONFLICT`면 최신 상세를 다시 조회합니다. 초대 링크는 7일 이내에 수락할 수 있고, 소유자가 `DELETE /plans/{planId}/shares/{shareId}`로 회수하면 그 링크로 얻은 접근 권한도 제거돼요.
- 다른 기기에서도 공유 링크를 열려면 백엔드의 `FRONTEND_URL`이 그 기기에서 접속할 수 있는 프론트 주소여야 합니다.

### 지역 도착 수집과 알림

- `POST /visits/region-arrivals/availability`와 `POST /visits/region-arrivals`는 `latitude`, `longitude`, `accuracy`(미터), `measuredAt`(GPS 측정 시각, ISO 8601)을 받습니다.
- 로그인한 화면에서 위치 권한이 허용되고 좌표를 얻었을 때 `/availability`를 호출해 주세요. `data.available`이 `true`면 해당 지역에서 수집할 수 있고, `data.notificationCreated`가 `true`면 그 지역의 수집 가능 알림이 처음 저장됐어요. 기존 `GET /notifications`를 갱신하면 인앱 알림에 나타납니다. 동일 계정과 지역의 알림은 한 번만 생성됩니다.
- 수집 버튼은 `/region-arrivals`를 호출합니다. 첫 지급은 `201`과 `rewardGranted: true`, 이미 받은 경우는 `200`과 `rewardGranted: false`가 반환됩니다. 첫 지급 뒤 `GET /inventory/objects`를 갱신해 주세요.
- 지역 도착은 시·도 내 좌표를 기준으로 판단하며 정확도 100m 상한을 적용하지 않습니다. 개별 관광지 방문 인증인 `POST /visits`는 기존 관광지 거리·정확도 규칙을 사용합니다.

### 관광지 상세와 커뮤니티 일정 지도

- `GET /attractions/{attractionId}`에 `eventStartDate`, `eventEndDate`(`YYYY-MM-DD`), `operatingHours`가 추가됐습니다. TourAPI에 정보가 없으면 `null`이 올 수 있으므로 제공된 필드를 우선 사용하고, 필요한 경우 기존 표시 방식을 유지해 주세요.
- `GET /plans/{planId}`는 공개 일정인 경우 비로그인 상태에서도 `200`을 반환하고, 비공개 일정을 게스트가 조회하면 `403`을 반환합니다. 커뮤니티 첨부 지도에서 비로그인 조기 종료를 제거하고, 게스트는 `api`, 로그인 사용자는 `auth.request`로 같은 경로를 호출하면 됩니다.

### 자유 여행 일기

- 로그인 후 `POST /records`에 `title`, `content`, 선택값 `visibility`(`PRIVATE` 기본값 또는 `PUBLIC`), 선택값 `visitId`를 보내 주세요. 방문과 연결하지 않으면 `visitId`를 생략합니다. 응답은 `201`이고 자유 일기의 `visitId`, `attractionId`, `attractionName`은 `null`입니다.
- 서버에 저장한 자유 일기는 `GET /records`, `GET /records/{recordId}`, `PATCH /records/{recordId}`, `DELETE /records/{recordId}`를 공통으로 사용합니다. 기존 `POST /visits/{visitId}/records`도 사용할 수 있습니다.

### 카카오·네이버 로그인

- `GET /auth/social/{provider}/authorize?termsAgreed=true`를 `credentials: 'include'`로 호출한 뒤 `data.authorizationUrl`로 브라우저를 이동시켜 주세요. 성공 콜백은 백엔드가 처리하고 `/login?social=success`로 돌려보냅니다. 기존 세션 복구 흐름을 사용해 주세요.
- 로컬 OAuth 콜백은 카카오 `http://localhost:8081/api/v1/auth/social/KAKAO/callback`, 네이버 `http://localhost:8081/api/v1/auth/social/NAVER/callback`입니다. 브라우저 로그인 시작에도 `localhost`를 일관되게 쓰고, 개발자센터의 콜백과 백엔드 `.env`의 URL을 문자 단위로 맞춰 주세요.
- 카카오의 `KOE004`는 카카오 로그인 활성화 설정을 확인하고, 네이버의 `207`은 개발자센터에 등록한 Callback URL을 확인해 주세요. 백엔드에서 확인할 수 있는 잘못된 로컬 설정은 `SOCIAL_PROVIDER_NOT_CONFIGURED`로 표시합니다.


### AI 여행 플래너 예산·취향

- `POST /ai/plan-suggestions`에 전체 여행 `budget`(원), `travelerCount`, `transportType`, `preferences`(선택한 취향이나 저장 취향)를 보내 주세요. 기존 `regionId`, 날짜, `conversationId` 흐름은 동일합니다.
- `data.proposedPlan.budgetEstimate`에서 `meals`, `transport`, `lodging`, `activities`, `total`, `assumptions`를 받습니다. 여행 전체의 추정치로 표시하고, `days[].items[].estimatedCost`는 그 장소에 배정한 인원 전체 추정 활동비로 표시해 주세요.
- 예산이 부족해도 `201`로 일정이 생성됩니다. `proposedPlan.budgetNotice`가 null이 아니면 결과 화면에 경고로 보여주세요. 같은 문구가 `reason`에도 들어갑니다. `422 AI_BUDGET_INSUFFICIENT`는 더 이상 오지 않습니다.

#### 비로그인 날씨 조회

- `GET /external/weather?latitude=35.16&longitude=129.16&date=YYYY-MM-DD`는 로그인 없이 호출할 수 있습니다. 토큰이 있으면 그대로 보내도 되지만, 만료된 토큰을 보내면 `401`이므로 비로그인 화면에서는 `api`를 사용해 주세요.
- 국내 좌표만 받습니다(위도 33~39, 경도 124~132). `date`는 오늘부터 5일 뒤까지이고 생략하면 오늘입니다.
- 비로그인 조회는 IP마다 1분에 30회까지이며 넘으면 `429 RATE_LIMIT_EXCEEDED`입니다. 같은 지역은 30분 동안 같은 예보가 오므로 반복 호출하지 않아도 됩니다.

#### 제주 여행과 항공편

- 제주로 가거나 제주에서 출발하면 항공편을 자동으로 고릅니다. 렌터카·자가용 여행도 마찬가지입니다. 출발지(`origin`, `originStation` 또는 대화에서 말한 지역)가 필요하며, 없으면 `transportInfo.status`가 `ORIGIN_REQUIRED`이고 항공료가 예산에 들어가지 않습니다.
- `data.proposedPlan.flight`, `returnFlight`에 `airline`, `flightNumber`, `origin`, `destination`, `departureAt`, `arrivalAt`, `adultFare`(1인 편도)가 있습니다. 공항 값은 `GIMPO`, `GIMHAE`, `JEJU` 같은 코드이니 화면에서 이름으로 바꿔 주세요. 안내 문구는 `transportInfo.message`, `returnInfo.message`입니다.
- 요금은 시간표에 등록된 운임이라 실제 판매가와 다를 수 있습니다. "예매할 때 달라질 수 있어요"를 표시해 주세요.
- 첫날은 도착 30분 뒤부터, 마지막 날은 출발 1시간 30분 전에 공항에 도착하도록 일정을 만듭니다.
- 항공료 때문에 예산이 부족해도 가장 저렴한 항공편으로 일정을 만들고, 부족한 금액은 `proposedPlan.budgetNotice`로 알려줍니다.
- `transportOptions[]`에 `mode: "FLIGHT"`가 추가됐습니다. 다른 항공편을 고르면 그 항목의 `flight`를 `POST /ai/plan-suggestions`의 `flight`에 그대로 넣어 다시 생성해 주세요. `ktx`, `bus`, `flight`는 하나만 보낼 수 있습니다.
- 오류: `400 FLIGHT_DESTINATION_MISMATCH`(도착 공항·출발일과 여행 지역·시작일이 다름), `422 FLIGHT_SELECTION_UNAVAILABLE`(시간표가 바뀜, 재조회 필요).
- 텍스트로 조건을 받을 때 여행지가 제주면 자가용이어도 출발지를 묻습니다.
- 육지에서 제주로 가는 일정에는 `ferryOptions[]`(최대 6개)가 있습니다. `port`(출발 항구), `ship`(배 이름), `departureAt`, `accessMinutes`(출발지에서 항구까지 자동차 추정 시간)만 제공하는 참고 정보입니다. 원본 자료의 도착 시각과 요금이 부정확해 제공하지 않으며, 일정에 적용할 수 없습니다. "도착 시각·요금·운항 여부는 선사에서 확인해 주세요"를 표시해 주세요.

#### 버스 자동 추천과 날씨 변경 제안

- 대중교통 일정에서 KTX가 없거나 예산을 넘으면 고속·시외버스를, 버스도 없으면 ITX·무궁화호를 자동으로 고릅니다. 절약 취향이면 14시 전에 도착하는 버스와 KTX를 비교합니다. 버스는 `data.proposedPlan.bus`, 돌아오는 버스는 `returnBus`입니다.
- `bus.reference`가 `true`면 배차가 아직 공개되지 않아 최근 시간표로 예상한 편입니다. **"예상 시간표"로 꼭 표시해 주세요.** 안내 문구는 `transportInfo.message`에 있습니다.
- `transportOptions[]`는 가는 편을 비교할 다른 열차·버스로 최대 6개입니다. `title`, `originName`, `destinationName`, `departureAt`, `arrivalAt`, `totalMinutes`(집에서 여행지까지), `adultFare`, `tags`(`RECOMMENDED`, `CHEAPEST`, `FASTEST`), `reference`가 있습니다. 사용자가 다른 편을 고르면 그 항목의 `ktx` 또는 `bus`를 `POST /ai/plan-suggestions`에 그대로 넣어 다시 생성해 주세요. 둘 다 `null`이면 선택할 수 없습니다.
- 날씨 변경 제안은 매시 정각에 확인합니다. 3일 안에 시작하거나 진행 중인 일정에서 야외 장소의 방문 시각 강수확률이 70% 이상이면 근처 실내 장소를 제안하고 알림을 만듭니다. 이제 **초안 일정에도** 제안이 오고 적용할 수 있습니다. 조회와 승인 API는 그대로입니다(`GET /ai/plan-suggestions?planId=...&suggestionType=WEATHER_CHANGE`).

#### 텍스트로 조건 받기와 예산 맞춤

- `POST /ai/conversations/{id}/messages`가 여행 지역, 날짜, 인원, 예산, 이동 수단, 출발지를 모두 받을 때까지 질문합니다. `ready`가 `true`일 때만 일정 생성 버튼을 활성화해 주세요.
- `missingFields`에 `budget`, `transportType`, `origin`이 추가됐습니다. 예산이 없으면 "예산 미정"이라고 답할 수 있고, 자가용·렌터카 여행은 출발지를 묻지 않습니다.
- `conditions`에 `origin`(예: `수원시`), `roundTrip`, `departureTime`, `budgetUndecided`가 추가됐습니다. `content`에는 지금까지 이해한 조건이 함께 나오므로 그대로 보여주면 사용자가 틀린 조건을 고칠 수 있습니다.
- `POST /ai/plan-suggestions`에 `conversationId`를 보내면 대화에서 받은 조건을 사용합니다. 본문에 넣은 값이 대화보다 우선이므로, **화면 기본값(예: 예산 30만 원, 2명)을 함께 보내면 대화에서 말한 값이 덮어써집니다.** 텍스트로 만들 때는 `conversationId`만 보내거나 `conditions`의 값을 화면에 먼저 반영한 뒤 보내 주세요.
- `conditions.nights`는 "3박 4일"의 3입니다. 사용자가 날짜를 말하기 전에는 `startDate`가 `null`이고, 시작일을 받으면 서버가 종료일을 계산합니다.
- 일정 생성이 실패하면 조건 화면으로 돌아가더라도 오류 `message`가 눈에 띄게 보이도록 해 주세요. 생성에는 보통 5~10초가 걸립니다.
- 출발지는 `origin`이나 `originStation`이 없으면 대화의 `origin`을 사용합니다.
- 예산이 있으면 저렴한 숙소·식당으로 바꾸고, 그래도 넘으면 카페·유료 관광지·저녁 식당·점심 식당 순으로 뺍니다. 찜하거나 요청한 곳은 남깁니다. 식당을 뺀 끼니는 간편식(1인 6,000원)으로 계산합니다. 끝까지 맞출 수 없으면 `budgetDetail.total`이 예산을 넘을 수 있고, `remaining`이 음수(초과 금액), `budgetNotice`가 안내 문구입니다.
- 시내버스·지하철 요금은 걷는 구간을 빼고 실제로 타는 횟수만큼 날짜별로 계산합니다(1인 1회 1,600원). 배편 요금은 포함하지 않습니다.

#### 이동 시간, 음식 가격, 항목별 예산, 행사

요청 형식은 그대로이고 `data.proposedPlan`에 값이 추가됩니다. 이전 제안에서는 모두 `null`일 수 있습니다.

- **이동 시간:** `days[].items[].travel`은 앞 장소에서 오는 이동입니다. `from`(출발 장소), `method`(`WALK`, `TRANSIT`, `CAR`), `minutes`, `distanceMeters`를 항목 사이에 표시해 주세요. 하루의 첫 장소는 `null`이고, 도착일에는 역이나 터미널에서 오는 이동이 들어갑니다. 마지막 날 역으로 가는 이동은 `days[].returnTravel`입니다. 거리로 계산한 값이므로 "약 20분"처럼 표시해 주세요.
- **음식 가격:** `price.source`에 따라 문구를 구분해 주세요.
  - `GOOD_PRICE`: 착한가격업소에 등록된 실제 가격(2026년 9월 말 기준). `price.menus[]`의 `name`, `price`를 메뉴판처럼 보여줄 수 있습니다.
  - `AVERAGE`: 그 메뉴의 전국 평균 가격(한국소비자원 참가격 2026년 9월).
  - `ESTIMATED`: 상호와 종류로 추정한 가격.
  - 식당 항목의 `signatureMenu`는 대표 메뉴 이름이며 `null`일 수 있습니다.
  - `MEAL`, `CAFE`의 `estimatedCost`는 전체 인원 금액입니다. 식사도 이제 0이 아닙니다.
- **항목별 예산:** `budgetDetail`에 `total`, `perPerson`, `budget`, `remaining`(음수면 초과), `categories`(`교통`, `숙박`, `식비`, `관광`별 합계), `lines[]`가 있습니다. `lines[]`는 `category`, `title`, `date`, `amount`(전체 인원), `source`이며 합계가 `total`과 같습니다. `source`에는 위 값 외에 `TAGO`(시간표 요금), `TOUR_API`(객실 요금)가 있습니다. 기존 `budgetEstimate`도 같은 금액입니다.
- **경비 자동 등록:** 제안을 승인하면 `lines[]`가 여행 경비의 예상 금액으로 저장됩니다. 승인 후 `GET /plans/{planId}/expenses`를 다시 조회해 주세요.
- **행사:** `events[]`는 여행 기간에 그 지역에서 열리는 행사로 최대 10개입니다. `title`, `startDate`, `endDate`, `operatingHours`, `address`, `imageUrl`을 보여주세요. `visitDate`가 있으면 일정에 들어간 행사이고, `null`이면 소개용입니다. 일정에서는 `kind`가 `EVENT`입니다. 요금 정보가 없어 0원으로 계산하므로 "요금 확인 필요"를 표시해 주세요.
- 하루 `items`는 이제 최대 7개입니다.

#### 왕복, 하루 시간표, 맛집 추천 순위

`POST /ai/plan-suggestions`에 아래 값을 추가할 수 있습니다. 모두 선택 사항입니다.

| 필드 | 뜻 | 생략하면 |
|---|---|---|
| `roundTrip` | 왕복 여부. 편도면 `false` | `true` |
| `returnTime` | 마지막 날 돌아갈 준비가 되는 시각 | `17:00` |
| `dayStartTime`, `dayEndTime` | 하루 일정 시작·종료 시각 (간격 3시간 이상) | `10:00`, `21:00` |

- 가는 편이 있을 때(직접 고르거나 자동 추천) 돌아오는 편도 고릅니다. 열차는 `data.proposedPlan.returnTrain`, 버스는 `returnBus`이고 `returnInfo.message`를 안내로 보여주세요. 못 찾으면 둘 다 `null`이고, 가는 편과 같은 요금으로 계산합니다.
- `budgetEstimate.intercityFare`는 왕복이면 전체 인원의 왕복 요금입니다. `roundTrip`으로 "왕복"과 "편도" 문구를 구분해 주세요.
- 예산에 맞는 KTX가 없으면 ITX나 무궁화호가 `train`에 들어올 수 있습니다. `train.grade`를 그대로 표시해 주세요.
- 이제 모든 날짜의 `days[].items`에 `startTime`, `endTime`이 들어갑니다. 첫날은 도착 시각부터, 마지막 날은 출발 30분 전에 역에 도착하도록 맞춥니다. 시간이 모자란 장소는 빠지며, 첫날이나 마지막 날의 `items`는 빈 배열일 수 있습니다.
- `days[].foodRecommendations[]`는 식당·카페 추천 순위입니다. `slot`은 `LUNCH`, `CAFE`, `DINNER`, `near`는 기준 관광지입니다. `places[]`를 `rank` 순서대로 최대 5개 보여주세요. 이전 제안은 `null`일 수 있습니다.
  - `name`, `menu`(예: `국밥·탕`, `면`), `distanceMeters`, `price`(추정), `address`, `phone`, `placeUrl`(카카오맵), `reason`이 있고 일부는 `null`이나 빈 문자열일 수 있습니다.
  - `selected`가 `true`면 일정에 들어간 곳입니다. `attractionId`가 `null`이면 카카오에만 있는 곳이라 일정에 추가할 수 없으니 링크만 보여주세요.
  - 순위는 찜, 예산, 메뉴 다양성, 카카오 노출 순서, 거리로 매깁니다. 별점이나 리뷰 순위가 아니므로 "추천 순위"로 표시해 주세요.
- 오류: `400 INVALID_DAY_HOURS`(하루 시간이 너무 짧음), `422 AI_NO_TIME_TO_VISIT`(도착과 출발 사이에 관광할 시간이 없음).

#### KTX 자동 추천, 식사·카페·숙소, 찜 반영

- `transportType`이 `PUBLIC_TRANSPORT`(또는 `대중교통`)이고 `ktx`와 `bus`를 보내지 않으면 서버가 KTX를 자동으로 골라 `data.proposedPlan.train`에 넣습니다. 이를 위해 `POST /ai/plan-suggestions`에 출발지를 추가해 주세요.
  - `"origin": {"latitude": 37.4979, "longitude": 127.0276}` 또는 `"originStation": "SEOUL"` 중 하나. 둘 다 있으면 `origin`을 사용합니다.
  - `"departureTime": "08:00"`은 출발지에서 나설 수 있는 시각이며 생략하면 08:00입니다.
- `data.proposedPlan.transportInfo`의 `status`와 `message`를 표시해 주세요. `APPLIED`(적용), `ORIGIN_REQUIRED`(출발지 필요), `NOT_NEEDED`(가까운 거리), `NO_MATCH`(맞는 편 없음), `OVER_BUDGET`(예산 초과), `UNAVAILABLE`(시간표 조회 실패)입니다. 어떤 상태여도 일정은 만들어집니다. 직접 고른 교통편이 있거나 대중교통이 아니면 `null`입니다.
- `days[].items`에 식당과 카페가 함께 들어갑니다. `kind`는 `ATTRACTION`, `MEAL`, `CAFE`, `EVENT`이고 하루 최대 7개입니다.
- 식당·카페의 `price`는 `perPerson`(1인 금액), `level`(`LOW`, `MID`, `HIGH`), `source`입니다. `source`가 `GOOD_PRICE`가 아니면 "추정"을 꼭 표시해 주세요.
- `reason`은 "찜한 장소예요." 같은 추천 이유이며 `null`일 수 있습니다.
- `data.proposedPlan.lodgings`는 숙소 후보입니다. `checkIn`과 `nights`가 같은 숙소끼리 묶어 최대 3곳을 보여주세요. `pricePerNight`와 `totalPrice`는 전체 인원 요금이고, `priceSource`가 `TOUR_API`면 비수기 주중 최저가, `ESTIMATED`면 추정치입니다. `overBudget`이 `true`면 예산보다 비싼 곳입니다. 당일 여행이면 빈 배열이고, 이전 제안은 `null`일 수 있습니다.
- 숙소는 후보만 제공하며 제안을 승인해도 일정에 저장되지 않습니다. 식당과 카페는 방문지로 함께 저장됩니다.
- 같은 지역에서 찜한 관광지·식당·카페·숙소를 먼저 추천합니다. 추가로 보낼 값은 없습니다. 동선에서 너무 먼 찜은 빠질 수 있습니다.
- 자연어 수정에서 "다른 식당으로 바꿔줘", "숙소 바꿔줘"처럼 요청하면 이전에 추천한 곳을 제외하고 다시 고릅니다.

#### 날씨를 반영한 일정

- `POST /ai/plan-suggestions`와 자연어 수정 응답의 `data.proposedPlan.days[].weather`에 날짜별 예보가 들어갑니다. 요청 형식은 그대로입니다. 이전에 만든 제안은 `weather`가 없거나 `null`일 수 있습니다.
- `status`가 `FORECASTED`면 `weatherCondition`(OpenWeather 영문 값, 예: `Rain`, `Clouds`), `minTemperature`, `maxTemperature`(℃), `precipitationProbability`(%), `rainy`를 표시해 주세요. 09~21시 기준이며 `rainy`는 강수확률 70% 이상입니다.
- `NOT_YET_AVAILABLE`은 예보 범위(오늘부터 5일 뒤)를 벗어난 날짜, `UNAVAILABLE`은 예보 조회 실패입니다. 두 경우에도 일정은 정상적으로 만들어집니다.
- `message`가 있으면 그날 일정 위에 그대로 보여주세요. 비 예보가 있는 날은 실내 장소를 우선하며, 사용자가 이름을 직접 요청한 장소와 가까운 실내 후보가 없는 장소는 유지됩니다.
- 값은 제안을 만든 시점의 예보입니다. 최신 예보는 기존 날씨 조회 API를 사용해 주세요.

#### KTX와 도착일 동선

- 로그인 후 `GET /transport/ktx?origin=SEOUL&destination=BUSAN&date=YYYY-MM-DD&time=11:00&mode=ARRIVE_BY`를 호출해 주세요. 역 값은 `SEOUL`, `BUSAN`, `DONGDAEGU`, `GANGNEUNG` 등 서버 `KtxTimetable.Station`의 주요 역이고, 날짜·시간은 한국 시간입니다. `DEPART_AFTER`는 지정 시간 이후 빠른 출발편, `ARRIVE_BY`는 지정 시간 안에 도착하는 편 중 늦게 도착하는 순으로 최대 10건을 반환합니다. 날짜는 열차 출발일입니다.
- `data[]`의 `trainNumber`, `grade`, `origin`, `destination`, `departureAt`, `arrivalAt`, `adultFare`로 결과를 표시합니다. `adultFare`는 성인 편도 운임이며 `null`이면 확인 불가입니다. 조회 결과가 비어 있으면 시간·날짜를 바꿔 다시 검색할 수 있게 해 주세요. 시간표는 예약 가능 좌석을 의미하지 않습니다.
- `POST /ai/plan-suggestions`의 기존 본문에 `"ktx": {"origin":"SEOUL","destination":"BUSAN","date":"YYYY-MM-DD","time":"11:00","mode":"ARRIVE_BY","trainNumber":"선택한 열차 번호","departureAt":"조회 응답의 출발 시각"}`를 넣어 주세요. `trainNumber`는 앞의 0을 포함해 조회 응답의 문자열 그대로 전달합니다. 서버가 다시 조회해 해당 열차의 도착 시각과 운임을 사용합니다. `regionId`에는 도착지 시·도의 실제 ID, `startDate`에는 열차 도착일을 넣어 주세요. 적용한 열차는 `data.proposedPlan.train`에 들어 있습니다.
- 선택한 열차가 재조회 결과에 없으면 `422 KTX_SELECTION_UNAVAILABLE`이므로 다시 조회해 선택하게 해 주세요. 선택값을 생략한 기존 요청은 첫 번째 추천편을 사용합니다.
- 도착일 `days[0].items`에는 대표 명소와 찜한 장소를 우선한 명소·식당·카페가 `kind` (`ATTRACTION`, `MEAL`, `CAFE`)와 `startTime`, `endTime`으로 내려옵니다. 시간이 부족하거나 가까운 후보가 없으면 일부 항목 또는 도착일 관광이 생략될 수 있습니다. 표시 시각은 도착 후 이동을 고려한 제안이며 영업시간이나 예약 가능 여부를 보증하지 않습니다.
- `budgetEstimate.intercityFare`는 인원수만큼의 편도 성인 운임입니다. `KTX_API_NOT_CONFIGURED`는 서버에 TAGO 열차정보 활용 승인 인증키 `TAGO_TRAIN_API_KEY`가 필요한 상태입니다. `KTX_NO_MATCHING_TRAIN`이면 검색 조건을, `KTX_DESTINATION_MISMATCH`면 도착역과 여행 지역을 확인하게 해 주세요.

#### 고속·시외버스 시간표

- 로그인 후 `GET /transport/buses/terminals?type=EXPRESS&keyword=서울&page=0&size=20`으로 터미널을 검색합니다. `type`은 `EXPRESS`(고속), `INTERCITY`(시외)입니다. 시외버스는 선택적으로 `cityCode`를 붙일 수 있습니다. `data.content`의 `terminalId`, `name`을 선택지에 사용해 주세요.
- `GET /transport/buses?type=EXPRESS&originId=출발터미널ID&destinationId=도착터미널ID&date=YYYY-MM-DD&time=09:00&mode=DEPART_AFTER`로 운행편을 조회합니다. `time`과 `mode`는 함께 생략하거나 함께 보냅니다. 모드는 `DEPART_AFTER`, `ARRIVE_BY`이며 `data[]`에 `originName`, `destinationName`, `grade`, `departureAt`, `arrivalAt`, `adultFare`가 들어갑니다. 도착 시각과 요금이 제공되지 않으면 `null`을 표시합니다.
- 버스 배차는 며칠 앞까지만 공개되므로 먼 날짜는 빈 배열이 올 수 있습니다. 버스 키(`TAGO_EXPRESS_BUS_API_KEY`, `TAGO_INTERCITY_BUS_API_KEY`)를 비워 두면 서버가 `TAGO_TRAIN_API_KEY`를 함께 사용합니다. 키가 없으면 `503 BUS_API_NOT_CONFIGURED`, 활용승인 전이면 `503 BUS_API_NOT_APPROVED`, 호출 한도 초과면 `503 BUS_API_LIMIT_EXCEEDED`입니다.

#### 취향별 교통편 추천

- 로그인 후 `POST /transport/recommendations`에 출발지와 여행지 좌표를 보내 주세요. 열차(KTX·ITX·무궁화호), 고속버스, 시외버스, 시내버스를 함께 비교합니다.

```json
{
  "origin": {"latitude": 37.4979, "longitude": 127.0276},
  "destination": {"latitude": 35.1587, "longitude": 129.1604},
  "date": "YYYY-MM-DD", "time": "08:00", "mode": "DEPART_AFTER",
  "travelerCount": 2, "style": "CHEAPEST", "preferences": ["짠돌이"]
}
```

- `mode`는 `DEPART_AFTER`(이 시각 이후 출발지에서 출발), `ARRIVE_BY`(이 시각까지 여행지에 도착)입니다. `travelerCount`, `style`, `preferences`는 생략할 수 있습니다.
- `style`은 `CHEAPEST`(짠돌이), `BALANCED`(균형), `FASTEST`(효율)입니다. 생략하면 `preferences` 문구, 회원이 저장한 여행 취향, `BALANCED` 순으로 정하고 `data.styleSource`로 근거를 알려 줍니다.
- `data.options[]`는 추천 순서이며 최대 8개입니다. `tags`의 `RECOMMENDED`, `CHEAPEST`, `FASTEST`를 배지로 표시해 주세요. `leaveAt`~`reachAt`과 `totalMinutes`는 출발지부터 여행지까지, `departureAt`~`arrivalAt`은 열차·버스 시각입니다. `farePerPerson`은 `ticketFare`와 역·터미널 이동비 `transferFare`의 합이고 `null`이면 요금 미제공입니다. `data.summary`는 추천 이유 문장입니다.
- `access`, `egress`는 역·터미널까지의 추정 이동입니다. 1순위 추천편에는 직통 시내버스가 있으면 `cityBus`(노선 번호, 승하차 정류소)가 들어갑니다. 25km 미만의 이동에는 시내버스와 도보만 비교합니다.
- `data.sources[]`는 교통수단별 조회 상태입니다. `NOT_CONFIGURED`(키·승인 필요), `UNAVAILABLE`(일시 오류), `NO_SERVICE`, `OUT_OF_RANGE`여도 나머지 수단의 결과는 그대로 옵니다.
- `reference: true`인 버스는 배차가 아직 공개되지 않은 날짜라 내일 배차를 옮겨 보여주는 참고 정보입니다. 이 표시를 화면에 꼭 넣어 주세요. `planSelection`이 `null`이라 일정에 적용할 수 없습니다.
- 사용자가 고른 편은 `planSelection.ktx` 또는 `planSelection.bus`를 `POST /ai/plan-suggestions` 본문의 `ktx` 또는 `bus`에 그대로 넣어 주세요. `planSelection.regionCode`와 같은 `regionCode`의 지역을 `regionId`로, `planSelection.startDate`를 `startDate`로 보내야 합니다. 버스는 `data.proposedPlan.bus`에 저장되고, 도착 터미널부터 첫날 동선과 예산을 계산합니다.
- 버스 적용 오류는 `422 BUS_SELECTION_UNAVAILABLE`(재조회 필요), `400 BUS_DESTINATION_MISMATCH`(지역·시작일 불일치), `422 BUS_FARE_UNAVAILABLE`(예산이 있는데 요금 미제공)입니다. `ktx`와 `bus`를 함께 보내면 `400 INVALID_TRANSPORT_SELECTION`입니다.
- 시내버스는 `TAGO_CITY_BUS_API_KEY`(비우면 열차 키)로 조회하며 공공데이터포털의 버스정류소정보와 버스노선정보 승인이 모두 필요합니다. TAGO 미제공 지역과 환승 경로는 결과에 나오지 않습니다.

### 이미지 붙여넣기와 프로필 사진

이미지를 넣는 방법은 세 가지이고, 모두 `201` 응답의 `data.url`을 저장하면 됩니다.

| 사용자 동작 | 호출 |
|---|---|
| 내 컴퓨터에서 파일 선택·끌어놓기 | `POST /media/images` (FormData) |
| 이미지 자체를 복사해 붙여넣기 (캡처, 웹의 "이미지 복사") | `paste` 이벤트의 `clipboardData.files`에서 파일을 꺼내 `POST /media/images` |
| 이미지 주소를 붙여넣기 | `POST /media/images/from-url` (JSON) |

- `from-url` 본문은 `{"url": "https://...", "visibility": "PUBLIC"}`입니다. `data:image/...;base64,` 주소도 받습니다. `visibility`를 생략하면 `PRIVATE`입니다.
- 붙여넣기에 파일과 글자가 함께 들어 있으면 파일을 먼저 사용해 주세요.
- 프로필과 커뮤니티는 `PUBLIC`으로 올려야 합니다. 비공개 이미지를 넣으면 `400 VALIDATION_FAILED`입니다. 공개 일기는 `PUBLIC`, 비공개 일기는 `PRIVATE`입니다.
- 프로필은 받은 `data.url`을 `PATCH /members/me`의 `profileImageUrl`로 보내 주세요. 본인이 `PUBLIC`으로 올린 이미지나 외부 `http(s)` 주소만 저장됩니다. `null`을 보내면 사진을 지웁니다.
- `data.url`은 `/api/v1/media/...`로 시작하는 상대 주소입니다. `<img>`에 넣을 때 백엔드 주소(로컬은 `http://localhost:8081`)를 앞에 붙여 주세요. 저장할 때는 받은 값을 그대로 보냅니다. `profileImageUrl` 입력칸이 `type="url"`이면 상대 주소가 브라우저 검증에 걸리므로 바꿔 주세요.
- 오류 코드: `400 INVALID_IMAGE`(이미지가 아님), `400 INVALID_IMAGE_URL`(주소 형식 오류), `413 IMAGE_TOO_LARGE`(5MB 초과), `422 IMAGE_DOWNLOAD_FAILED`(사이트가 막았거나 응답 없음), `503 IMAGE_DOWNLOAD_BUSY`(잠시 후 재시도). `message`를 그대로 보여주면 됩니다.

### 로컬 사진 업로드와 Markdown 일기

- 로그인 후 `POST /media/images`에 `multipart/form-data`의 `file`(JPEG, PNG, GIF, WebP, 최대 5MB)과 `visibility`(`PRIVATE` 기본값 또는 `PUBLIC`)를 보내 주세요. 기존 JSON 요청 헬퍼가 본문을 직렬화한다면 파일 업로드는 `FormData`를 직접 전달하고 `Content-Type`은 브라우저가 설정하게 두세요.
- `201` 응답의 `data.url`이 파일 주소입니다. 공개 커뮤니티 글·공개 일기는 `PUBLIC`을 선택하고 사진 주소를 Markdown 이미지(`![설명](../../주소)`)로 삽입하거나, 일기 사진 목록에 붙일 때는 기존 `POST /records/{recordId}/photos`의 `imageUrl`로 전달해 주세요. 기존 파일 주소가 `/api/v1`로 시작하므로 API 주소에 `/api/v1`을 중복해서 붙이지 마세요.
- 비공개 일기는 `PRIVATE`을 사용해 주세요. 비공개 이미지는 Bearer 토큰을 붙여 `fetch`한 뒤 Blob URL로 표시하고, 화면을 닫을 때 `URL.revokeObjectURL`로 정리하세요. 일기의 공개 여부를 바꿔도 기존 파일 권한은 그대로 유지되므로, 공개 전환 시 공개로 업로드한 이미지로 교체해야 합니다.
- 일기를 저장·수정할 때 `content`에 Markdown 원문, `contentFormat: "MARKDOWN"`을 보내 주세요. `PLAIN_TEXT`는 줄바꿈을 유지한 텍스트로 표시하고, `MARKDOWN`만 제목·리스트·인용·체크리스트·이미지를 렌더링해 주세요. 렌더러의 원시 HTML은 끄고 링크·이미지 주소는 검증해 주세요. 게시글 이미지 표시에는 기존 게시글 본문의 Markdown 이미지 문법을 사용할 수 있습니다.
- 사진 파일은 백엔드 실행 디렉터리의 `.data/media`에 저장됩니다. 배포 환경에서는 `MEDIA_STORAGE_DIRECTORY`를 영구 저장 위치로 지정해야 합니다.

기존 DB의 보완 SQL은 현재 스키마와 비교해 필요한 항목만 적용한다. 신규 DB는 초기 스키마를 먼저 사용한다.

## 카카오·네이버 계정 연결

기존 회원으로 로그인한 상태에서 카카오 또는 네이버를 인증한 뒤 명시적으로 연결을 확인한다. 이메일이 같다는 이유만으로 회원을 합치지 않는다. DB 스키마 변경은 없다.

### 프론트 연동

기준 주소: `https://tripbit.duckdns.org/api/v1`

1. `GET /auth/social/connections`로 `data.providers`를 조회해 연결 상태를 표시한다.
2. `POST /auth/social/KAKAO/link/authorize` 또는 `POST /auth/social/NAVER/link/authorize`를 호출한다. 본문은 없고, 기존 로그인 access token의 `Authorization: Bearer ...`와 `credentials: include`가 필요하다.
3. 응답의 `data.authorizationUrl`로 현재 브라우저를 이동시킨다. 서버가 설정하는 HttpOnly 인증 쿠키를 유지한다.
4. 인증 성공 시 `/account?provider=KAKAO&social=link_confirm` 또는 NAVER로 돌아온다. `provider`는 화면 표시용이며 실제 연결 제공자는 서버가 검증한 증표에 저장된다. 기존 네이버 콜백처럼 provider가 없는 URL도 프론트에서 네이버로 처리한다.
5. 연결 대상 제공자 이름과 확인·취소 버튼을 표시한다. 이 시점에는 DB에 연결되지 않았다.
6. 사용자가 확인하면 `POST /auth/social/link`를 같은 로그인 세션의 Bearer token과 쿠키로 호출한다. 본문은 없다. HttpOnly인 `socialLinkProof`는 JS로 읽거나 요청 본문에 복사하지 않는다.
7. 성공 응답의 `data.providers`로 상태를 갱신하고 URL의 `social`, `provider`, `code`를 제거한다. 연결 후에는 기존 로그인 방법과 연결한 소셜 로그인으로 같은 회원에 접근한다.

인증 취소·실패 시 `/account?provider=KAKAO&social=link_error&code=...` 형태로 돌아온다. 콜백 경로는 기존 로그인과 동일하므로 제공자 콘솔에 새로운 연결 전용 콜백을 등록할 필요는 없다.

### 오류와 제한

- `401`: 로그인 후 다시 시작한다. 로그인 토큰은 콜백을 거친 뒤에도 기존 세션이어야 한다.
- `INVALID_SOCIAL_LINK_PROOF`: 증표 만료·사용 완료·다른 회원 또는 세션이다. 연결 버튼부터 다시 시작한다.
- `SOCIAL_LINK_CONFLICT`: 해당 소셜 계정이 다른 회원에게 연결되어 있거나, 현재 회원에 같은 제공자의 다른 계정이 연결되어 있다. 자동 병합·교체하지 않는다.
- `SOCIAL_AUTH_CANCELLED`: 제공자 인증을 취소했거나 인증 코드가 없다.
- `SOCIAL_EMAIL_CONFLICT`: 일반 소셜 로그인에서 발생하는 기존 오류다. 기존 회원으로 로그인한 뒤 계정 설정에서 연결한다.

인증 state와 연결 증표는 각각 5분 동안 유효하며 한 번만 소비한다. 연결 증표는 시작한 회원 ID·세션 ID에 묶인다. 이미 같은 소셜 계정이 현재 회원에 연결되어 있다면 다시 연결해도 중복 저장하지 않는다.

### 검증 범위

`SocialLoginTests`는 두 제공자의 state·증표 바인딩, 재사용 차단, 계정 충돌, 기존 이메일 자동 연결 방지와 배포 전 네이버 증표 호환을 검증한다. `SocialLinkControllerTests`는 실제 Spring Security 필터를 적용해 인증 필수 조건, Bearer 요청, 쿠키 속성과 콜백을 검증한다. 프론트 `SocialLinkAndCommunityMedia.spec.js`는 두 제공자의 연결 시작·확인·오류 처리를 검증한다.

자동 테스트는 제공자의 실제 OAuth 요청과 DB 저장을 대체한다. 실제 계정 로그인·연결은 배포 후 브라우저에서 확인해야 한다.
