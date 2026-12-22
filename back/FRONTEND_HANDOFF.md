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

새 로컬 DB에는 `back/database/migrations`의 `008`부터 `011`까지 순서대로 적용해 주세요.
