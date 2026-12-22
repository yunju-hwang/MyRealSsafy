# 프론트 연동 안내

로컬 API 주소는 `http://localhost:8081/api/v1`입니다. 로그인 이후 호출은 기존 `auth.request`로 Bearer 토큰을 보내면 됩니다.

## 지역 축제

`GET /festivals?regionId={regionId}&startDate=2026-12-22&endDate=2027-01-21&page=0&size=20`

`regionId`에는 `GET /regions`에서 받은 실제 `regionId`를 넣어 주세요. 서버는 조회 기간과 겹치는 행사 전체를 `startDate`, `endDate`, `contentId` 오름차순으로 정렬한 뒤 페이지를 나눕니다. `data.content`와 `data.hasNext`를 사용하면 됩니다. 조회 기간은 시작일을 포함해 최대 90일입니다.

## 회원가입과 로그인

- 아이디는 4~50자이고 영문 또는 숫자로 시작합니다. 이후에는 영문, 숫자, `_`, `-`를 허용합니다.
- 비밀번호는 8자 이상이고 UTF-8 기준 최대 72바이트입니다. `passwordConfirm`은 가입 시 `password`와 일치해야 합니다.
- 이메일은 유효한 이메일 형식이며 최대 255자입니다. 로그인 요청 본문은 `{ "loginId": "...", "password": "..." }`입니다.
- `POST /auth/signup/email-verification`에 `{ "email": "user@example.com" }`를 보내면 `202` 이후 코드 입력칸을 열어 주세요. 코드는 32자리 소문자 16진수이며 10분 동안 유효하고 한 번만 사용할 수 있습니다. 같은 이메일로 60초 안에 재발송하면 `429`입니다.
- `POST /auth/signup`에 기존 필드와 `emailVerificationCode`를 함께 보내 주세요. 인증 코드가 틀리거나 만료되면 `INVALID_EMAIL_VERIFICATION_CODE`가 반환됩니다. 이메일 인증은 새 일반 계정 가입에 적용됩니다.

백엔드의 메일 발송은 `AUTH_RESET_MAIL_API_KEY`, `AUTH_RESET_MAIL_FROM`과 Redis를 사용합니다.

## 여행 일정 공유

- 소유자가 `POST /plans/{planId}/shares`에 `{ "role": "EDITOR" }` 또는 `{ "role": "VIEWER" }`를 보내면 `shareId`와 `shareUrl`을 받아요. URL은 복사하거나 카카오톡 메시지에 그대로 넣을 수 있어요.
- 링크의 `/planner#invite=...`에서 `invite` 값을 읽고, 로그인 후 `POST /plans/shares/accept`에 `{ "token": "..." }`을 보내 주세요. 반환된 `planId`로 `GET /plans/{planId}`를 조회합니다. 토큰은 초대 수락 전까지 유지하고 수락 후 주소창에서 제거해 주세요.
- 수락한 일정은 `GET /plans`에 포함됩니다. 상세의 `isOwner`는 공유 관리·삭제 권한에, `canEdit`은 일정 수정 권한에 사용해 주세요. 편집자는 일정 기본 정보와 방문지 추가·삭제·순서 변경을 할 수 있습니다. 공유 링크 관리와 공개 설정은 소유자가 담당합니다.
- 공동 편집에서도 기존 `expectedVersion`을 전달해 주세요. `409 PLAN_VERSION_CONFLICT`면 최신 상세를 다시 조회합니다. 초대 링크는 7일 이내에 수락할 수 있고, 소유자가 `DELETE /plans/{planId}/shares/{shareId}`로 회수하면 그 링크로 얻은 접근 권한도 제거돼요.
- 다른 기기에서도 공유 링크를 열려면 백엔드의 `FRONTEND_URL`이 그 기기에서 접속할 수 있는 프론트 주소여야 합니다.

## 지역 도착 수집과 알림

- `POST /visits/region-arrivals/availability`와 `POST /visits/region-arrivals`는 `latitude`, `longitude`, `accuracy`(미터), `measuredAt`(GPS 측정 시각, ISO 8601)을 받습니다.
- 로그인한 화면에서 위치 권한이 허용되고 좌표를 얻었을 때 `/availability`를 호출해 주세요. `data.available`이 `true`면 해당 지역에서 수집할 수 있고, `data.notificationCreated`가 `true`면 그 지역의 수집 가능 알림이 처음 저장됐어요. 기존 `GET /notifications`를 갱신하면 인앱 알림에 나타납니다. 동일 계정과 지역의 알림은 한 번만 생성됩니다.
- 수집 버튼은 `/region-arrivals`를 호출합니다. 첫 지급은 `201`과 `rewardGranted: true`, 이미 받은 경우는 `200`과 `rewardGranted: false`가 반환됩니다. 첫 지급 뒤 `GET /inventory/objects`를 갱신해 주세요.
- 지역 도착은 시·도 내 좌표를 기준으로 판단하며 정확도 100m 상한을 적용하지 않습니다. 개별 관광지 방문 인증인 `POST /visits`는 기존 관광지 거리·정확도 규칙을 사용합니다.

## 관광지 상세와 커뮤니티 일정 지도

- `GET /attractions/{attractionId}`에 `eventStartDate`, `eventEndDate`(`YYYY-MM-DD`), `operatingHours`가 추가됐습니다. TourAPI에 정보가 없으면 `null`이 올 수 있으므로 제공된 필드를 우선 사용하고, 필요한 경우 기존 표시 방식을 유지해 주세요.
- `GET /plans/{planId}`는 공개 일정인 경우 비로그인 상태에서도 `200`을 반환하고, 비공개 일정을 게스트가 조회하면 `403`을 반환합니다. 커뮤니티 첨부 지도에서 비로그인 조기 종료를 제거하고, 게스트는 `api`, 로그인 사용자는 `auth.request`로 같은 경로를 호출하면 됩니다.

## 자유 여행 일기

- 로그인 후 `POST /records`에 `title`, `content`, 선택값 `visibility`(`PRIVATE` 기본값 또는 `PUBLIC`), 선택값 `visitId`를 보내 주세요. 방문과 연결하지 않으면 `visitId`를 생략합니다. 응답은 `201`이고 자유 일기의 `visitId`, `attractionId`, `attractionName`은 `null`입니다.
- 서버에 저장한 자유 일기는 `GET /records`, `GET /records/{recordId}`, `PATCH /records/{recordId}`, `DELETE /records/{recordId}`를 공통으로 사용합니다. 기존 `POST /visits/{visitId}/records`도 사용할 수 있습니다.

## 카카오·네이버 로그인

- `GET /auth/social/{provider}/authorize?termsAgreed=true`를 `credentials: 'include'`로 호출한 뒤 `data.authorizationUrl`로 브라우저를 이동시켜 주세요. 성공 콜백은 백엔드가 처리하고 `/login?social=success`로 돌려보냅니다. 기존 세션 복구 흐름을 사용해 주세요.
- 로컬 OAuth 콜백은 카카오 `http://localhost:8081/api/v1/auth/social/KAKAO/callback`, 네이버 `http://localhost:8081/api/v1/auth/social/NAVER/callback`입니다. 브라우저 로그인 시작에도 `localhost`를 일관되게 쓰고, 개발자센터의 콜백과 백엔드 `.env`의 URL을 문자 단위로 맞춰 주세요.
- 카카오의 `KOE004`는 카카오 로그인 활성화 설정을 확인하고, 네이버의 `207`은 개발자센터에 등록한 Callback URL을 확인해 주세요. 백엔드에서 확인할 수 있는 잘못된 로컬 설정은 `SOCIAL_PROVIDER_NOT_CONFIGURED`로 표시합니다.

### 기존 계정에 네이버 연결

- 계정 설정에서 `GET /auth/social/connections`를 로그인 상태로 호출하세요. `data.providers`에 `NAVER`가 있으면 연결 완료를 표시합니다.
- 네이버 연결 버튼은 현재 로그인 세션으로 `POST /auth/social/NAVER/link/authorize`를 호출하고, 응답의 `data.authorizationUrl`로 같은 브라우저 탭을 이동시킵니다. 일반 로그인용 `GET /auth/social/NAVER/authorize`와 경로가 다릅니다.
- 네이버 인증이 끝나면 백엔드가 `/account?social=link_confirm`으로 돌아오게 합니다. 계정 설정에서 기존 로그인 세션을 복원하고 연결 확인을 보여 주세요. 사용자가 확인하면 `POST /auth/social/link`를 같은 세션으로 호출합니다. `auth.request`의 `credentials: 'include'`가 있어야 5분짜리 HttpOnly 연결 쿠키가 전달됩니다. 본문은 필요 없습니다.
- 최종 `200`의 `data.providers`로 화면을 갱신하고 `social` 쿼리를 제거해 주세요. `/account?social=link_error&code=...`는 인증 실패 또는 취소를 안내하면 됩니다. `SOCIAL_LINK_CONFLICT`는 다른 회원에 이미 연결된 네이버 계정이거나 이 회원의 네이버 연결이 이미 있다는 뜻이고, `INVALID_SOCIAL_LINK_PROOF`는 같은 세션에서 연결을 다시 시작해야 한다는 뜻입니다.
- 네이버 연결 완료 후 일반 카카오 로그인과 일반 네이버 로그인 모두 같은 회원으로 로그인합니다. 연결 과정에서 계정 이메일은 변경하지 않습니다.

## AI 여행 플래너 예산·취향

- `POST /ai/plan-suggestions`에 전체 여행 `budget`(원), `travelerCount`, `transportType`, `preferences`(선택한 취향이나 저장 취향)를 보내 주세요. 기존 `regionId`, 날짜, `conversationId` 흐름은 동일합니다.
- `data.proposedPlan.budgetEstimate`에서 `meals`, `transport`, `lodging`, `activities`, `total`, `assumptions`를 받습니다. 여행 전체의 추정치로 표시하고, `days[].items[].estimatedCost`는 그 장소에 배정한 인원 전체 추정 활동비로 표시해 주세요.
- `422 AI_BUDGET_INSUFFICIENT`가 오면 현재 인원과 기간으로 추정 비용을 맞추기 어렵다고 알려주고 예산 입력 단계로 돌아갈 수 있게 해 주세요.

### 서울역↔부산역 KTX와 도착일 동선

- 로그인 후 `GET /transport/ktx?origin=SEOUL&destination=BUSAN&date=YYYY-MM-DD&time=11:00&mode=ARRIVE_BY`를 호출해 주세요. 역 값은 `SEOUL`, `BUSAN`, 날짜·시간은 한국 시간입니다. `DEPART_AFTER`는 지정 시간 이후 빠른 출발편, `ARRIVE_BY`는 지정 시간 안에 도착하는 편 중 늦게 도착하는 순으로 최대 10건을 반환합니다. 날짜는 열차 출발일입니다.
- `data[]`의 `trainNumber`, `grade`, `origin`, `destination`, `departureAt`, `arrivalAt`, `adultFare`로 결과를 표시합니다. `adultFare`는 성인 편도 운임이며 `null`이면 확인 불가입니다. 조회 결과가 비어 있으면 시간·날짜를 바꿔 다시 검색할 수 있게 해 주세요. 시간표는 예약 가능 좌석을 의미하지 않습니다.
- `POST /ai/plan-suggestions`의 기존 본문에 `"ktx": {"origin":"SEOUL","destination":"BUSAN","date":"YYYY-MM-DD","time":"11:00","mode":"ARRIVE_BY"}`를 추가하면 그 조건의 첫 번째 추천편을 적용합니다. `regionId`에는 도착지 시·도의 실제 ID, `startDate`에는 열차 도착일을 넣어 주세요. 적용한 열차는 `data.proposedPlan.train`에 들어 있습니다.
- 도착일 `days[0].items`에는 가능한 명소·식당·카페가 `kind` (`ATTRACTION`, `MEAL`, `CAFE`)와 `startTime`, `endTime`으로 내려옵니다. 시간이 부족하거나 가까운 후보가 없으면 일부 항목 또는 도착일 관광이 생략될 수 있습니다. 표시 시각은 도착 후 이동을 고려한 제안이며 영업시간이나 예약 가능 여부를 보증하지 않습니다.
- `budgetEstimate.intercityFare`는 인원수만큼의 편도 성인 운임입니다. `KTX_API_NOT_CONFIGURED`는 서버에 TAGO 열차정보 활용 승인 인증키 `TAGO_TRAIN_API_KEY`가 필요한 상태입니다. `KTX_NO_MATCHING_TRAIN`이면 검색 조건을, `KTX_DESTINATION_MISMATCH`면 도착역과 여행 지역을 확인하게 해 주세요.

## 로컬 사진 업로드와 Markdown 일기

- 로그인 후 `POST /media/images`에 `multipart/form-data`의 `file`(JPEG, PNG, GIF, 최대 5MB)과 `visibility`(`PRIVATE` 기본값 또는 `PUBLIC`)를 보내 주세요. 기존 JSON 요청 헬퍼가 본문을 직렬화한다면 파일 업로드는 `FormData`를 직접 전달하고 `Content-Type`은 브라우저가 설정하게 두세요.
- `201` 응답의 `data.url`이 파일 주소입니다. 공개 커뮤니티 글·공개 일기는 `PUBLIC`을 선택하고 사진 주소를 Markdown 이미지(`![설명](주소)`)로 삽입하거나, 일기 사진 목록에 붙일 때는 기존 `POST /records/{recordId}/photos`의 `imageUrl`로 전달해 주세요. 기존 파일 주소가 `/api/v1`로 시작하므로 API 주소에 `/api/v1`을 중복해서 붙이지 마세요.
- 비공개 일기는 `PRIVATE`을 사용해 주세요. 비공개 이미지는 Bearer 토큰을 붙여 `fetch`한 뒤 Blob URL로 표시하고, 화면을 닫을 때 `URL.revokeObjectURL`로 정리하세요. 일기의 공개 여부를 바꿔도 기존 파일 권한은 그대로 유지되므로, 공개 전환 시 공개로 업로드한 이미지로 교체해야 합니다.
- 일기를 저장·수정할 때 `content`에 Markdown 원문, `contentFormat: "MARKDOWN"`을 보내 주세요. `PLAIN_TEXT`는 줄바꿈을 유지한 텍스트로 표시하고, `MARKDOWN`만 제목·리스트·인용·체크리스트·이미지를 렌더링해 주세요. 렌더러의 원시 HTML은 끄고 링크·이미지 주소는 검증해 주세요. 게시글 이미지 표시에는 기존 게시글 본문의 Markdown 이미지 문법을 사용할 수 있습니다.
- 사진 파일은 백엔드 실행 디렉터리의 `.data/media`에 저장됩니다. 배포 환경에서는 `MEDIA_STORAGE_DIRECTORY`를 영구 저장 위치로 지정해야 합니다.

새 로컬 DB에는 `back/database/migrations`의 `008`부터 `012`까지 순서대로 적용해 주세요.
