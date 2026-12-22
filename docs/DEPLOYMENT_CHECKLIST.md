# 마이리얼싸피 운영 배포 체크리스트

운영 배포에서 필요한 서버 설정과 비밀번호 재설정 메일 검증을 기록한다. 로컬 실행은 `infra/compose.dev.yml` 기준이다.

## 1. 서비스 주소와 서버

- [ ] 운영 도메인과 배포 서버를 정하고 HTTPS를 연결한다.
- [ ] Vue 빌드를 제공하고 `/api/v1/*` 요청을 Spring Boot의 같은 경로로 전달한다.
- [ ] `/reset-password`를 직접 열거나 새로고침해도 Vue 화면이 열리도록 SPA 경로를 설정한다.
- [ ] 운영 MySQL과 Redis를 준비하고 Spring Boot에서 접근할 수 있게 한다. 초기 스키마 적용과 데이터 백업 절차를 확인한다.
- [ ] 프론트 주소와 API 주소를 분리한다면 실제 프론트 Origin을 백엔드에 설정하고, 브라우저에서 Refresh Token 쿠키가 전달되는지 검증한다.

## 2. 비밀번호 재설정 메일

- [ ] Resend에 팀이 관리하는 발신 도메인을 등록한다.
- [ ] Resend 화면이 안내하는 SPF·DKIM 등 DNS 레코드를 적용하고 도메인이 인증됐는지 확인한다.
- [ ] 인증된 도메인의 발신 주소와 운영용 Sending access API 키를 준비한다. 예시 발신 주소는 `no-reply@example.com`이다.
- [ ] Vue의 `/reset-password` 화면에서 URL의 `#token=` 값을 읽고, `resetToken`, `newPassword`, `passwordConfirm`을 `POST /api/v1/auth/password/reset`에 전달한다. 토큰을 읽은 뒤 주소 표시줄에서 fragment를 지운다.
- [ ] [Resend 발신 도메인 안내](https://resend.com/docs/dashboard/domains/introduction)와 [테스트 발신 주소 제한](https://resend.com/docs/knowledge-base/403-error-resend-dev-domain)을 확인한다. 로컬 테스트 발신 주소 `onboarding@resend.dev`는 Resend 계정 이메일로만 발송할 수 있다.

## 3. 운영 백엔드 환경변수

아래 주소는 예시다. 실제 값은 배포 플랫폼의 백엔드 환경변수나 비밀값 설정에 등록한다. 변수 이름은 [로컬 설정 예시](../back/.env.example)에서 확인할 수 있다.

| 변수 | 운영 값 |
|---|---|
| `FRONTEND_URL` | 프론트 Origin. 예시 `https://myrealssafy.example.com` |
| `AUTH_RESET_PAGE_URL` | 재설정 화면 주소. 예시 `https://myrealssafy.example.com/reset-password` |
| `AUTH_RESET_MAIL_FROM` | Resend에서 인증한 도메인의 발신 주소 |
| `AUTH_RESET_MAIL_API_KEY` | 운영용 Resend 발송 키 |
| `AUTH_COOKIE_SECURE` | HTTPS 운영에서 `true` |
| `AUTH_JWT_SECRET` | 서버 재시작 후에도 유지되는 운영용 서명 키 |
| `AUTH_REDIS_KEY_PREFIX` | 운영 전용 구분값. 예시 `myrealssafy:prod` |
| `DB_HOST`, `DB_PORT`, `DB_NAME`, `DB_USERNAME`, `DB_PASSWORD` | 운영 MySQL 연결 정보 |
| `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD` | 운영 Redis 연결 정보 |

- [ ] 실제 API 키, DB 비밀번호, JWT 서명 키가 Git 변경이나 프론트 빌드에 포함되지 않는지 확인한다.
- [ ] 설정을 적용한 뒤 백엔드를 실행하고 DB·Redis 연결을 확인한다.

## 4. 배포 후 실제 서비스 검증

- [ ] 검증용 계정으로 회원가입과 로그인을 하고, 브라우저에서 토큰 재발급과 로그아웃까지 확인한다.
- [ ] Resend 가입 이메일과 다른 주소를 등록한 검증용 계정으로 재설정 메일을 요청해 실제 수신한다.
- [ ] 메일의 링크가 운영 HTTPS 주소의 재설정 화면을 여는지 확인한다.
- [ ] 새 비밀번호 설정 후 이전 비밀번호로는 로그인에 실패하고, 새 비밀번호로는 로그인에 성공하는지 확인한다.
- [ ] 기존 로그인 세션이 종료되고, 이미 사용했거나 10분이 지난 재설정 링크가 거부되는지 확인한다.

## 5. TourAPI 관광지 데이터 수집

- [ ] [공공데이터포털 국문 관광정보 서비스](https://www.data.go.kr/data/15101578/openapi.do) 활용을 신청한다.
- [ ] 로컬에서는 `back/.env`에, 배포 환경에서는 수집 작업의 비밀값 설정에 `TOUR_API_KEY`로 **Decoding 인증키**를 등록한다.
- [ ] 로컬 MySQL에 기존 스키마를 적용한 상태에서 부산(26)의 관광지(12) 한 페이지를 가져온다. 프로젝트 루트에서 실행한다.

```bash
(
  set -a
  source back/.env
  set +a
  cd back
  ./gradlew importTourAttractions -PtourProvince=26 -PtourType=12 -PtourPage=1 -PtourSize=10
)
```

- [ ] 신규·갱신·실패 건수를 확인한다. 같은 페이지를 다시 실행하면 기존 콘텐츠 ID의 행이 갱신된다. 좌표나 필수값이 잘못된 행은 로그의 콘텐츠 ID를 확인한다.
- [ ] Swagger의 `GET /api/v1/regions`에서 부산의 내부 `regionId`를 조회하고, `GET /api/v1/attractions`에 그 `regionId`와 `typeId=12`를 입력한다. `26`은 수집용 법정동 코드다.

한 번 실행할 때 법정동 코드 목록 두 번과 관광지 한 페이지를 요청한다. `tourType`을 생략하면 모든 유형을 대상으로 하고, `tourPage`는 1부터 지정한다. `tourSize` 기본값은 10이고 최대값은 100이다. 다음 페이지를 수집하려면 같은 건수로 페이지 번호를 올린다. 건별 트랜잭션으로 저장하므로 일부 실패 시 성공한 행은 남고 명령은 실패로 종료된다.

수집기는 TourAPI의 지역 코드와 콘텐츠 유형을 내부 테이블에 매핑한다. 실내·실외 미분류 데이터는 `UNKNOWN`으로 등록되며 기존 실내·실외 분류와 활성 상태는 보존한다. 최초 이미지를 대표로 사용하고 이후 새 URL은 기존 대표 이미지를 덮어쓰지 않고 추가한다.

### 전국 수집

위 명령에서 Gradle 실행 줄을 아래처럼 바꾸면 전국의 모든 관광 유형을 시도별로 수집한다. 지역 코드 목록은 전국 목록 한 번, 시군구 목록은 시도별 한 번 요청한다. 기본 관광지 정보와 이미지 URL을 저장한다.

```bash
./gradlew importTourAttractions -PtourProvince=ALL -PtourSize=100
```

실행 전 공공데이터포털의 인증키 호출 잔여량을 확인한다. TourAPI 요청 실패 시 작업이 멈추고 이미 저장한 데이터는 남는다. 같은 명령으로 다시 실행하면 기존 콘텐츠 ID는 갱신된다. 특정 실패 페이지만 재시도하려면 로그에서 시도 코드와 페이지를 확인해 단일 페이지 명령에 입력한다.

### 중심 관광지 순위 수집

1. 기존 DB에 [006 마이그레이션](database/migrations/006-attraction-hub-rankings.sql)을 적용한다. 신규 DB는 기준 스키마에 테이블이 포함된다.
2. 기본 관광지 수집을 먼저 실행한다. [기초지자체 중심 관광지 API](https://www.data.go.kr/data/15128559/openapi.do)의 인증키는 `back/.env`의 `TOUR_HUB_API_KEY`로 설정한다.
3. `back/.env`의 설정을 프로세스 환경에 불러온 상태에서 `back` 폴더에서 아래 명령을 실행한다.

```powershell
.\gradlew.bat importTourHubRankings -PhubMonth=202611 -PhubProvince=ALL
```

기준 월을 생략하면 한국 시간 기준 지난달을 요청한다. `hubProvince`에는 `ALL` 또는 시도 코드(예: 서울 `11`, 부산 `26`, 세종 `36`)를 사용한다. 기본값은 부산 `26`이다. TourAPI의 법정동 코드를 기준으로 모든 페이지를 받은 시도의 데이터를 트랜잭션으로 갱신한다. 빈 응답을 받은 시군구의 기존 데이터는 유지된다. 같은 시군구에서 정규화된 이름과 좌표가 일치하는 관광지를 연결하며, 모호한 순위는 미연결 상태로 저장한다. 관광지 탐색과 챗봇은 최신 순위를 사용하고, AI 항로 설계소는 취향과 동선에 맞는 중심 관광지를 우선 고려한다.

### 지역 대표 명소 관리

[007 마이그레이션](database/migrations/007-attraction-regional-highlights.sql)은 `attraction_regional_highlights` 테이블과 대표 명소 54곳의 초기 순서를 등록한다. 신규 DB도 기준 스키마를 적용한 뒤 초기 목록을 넣을 때 007을 실행한다. 다시 실행해도 기존 지역·콘텐츠 ID의 설정은 보존된다.

- `region_code`는 상위 지역의 `regions.region_code`이고, `content_id`는 `attractions.content_id`이다.
- `display_order`가 작을수록 먼저 표시된다. 지역·콘텐츠 ID가 같은 행을 수정하면 API가 다음 조회부터 반영한다. 제외하고 싶을 때는 `is_active = FALSE`로 바꾼다.
- 다음 SQL은 부산 대표 명소 조회, 기존 항목 순서 변경, 새 항목 등록의 예다.

```sql
SELECT h.content_id, a.title, h.display_order, h.is_active
FROM attraction_regional_highlights h
LEFT JOIN attractions a ON a.content_id = h.content_id
WHERE h.region_code = '26'
ORDER BY h.display_order, h.content_id;

UPDATE attraction_regional_highlights
SET display_order = 2
WHERE region_code = '26' AND content_id = 126078;

INSERT INTO attraction_regional_highlights (region_code, content_id, display_order)
SELECT r.region_code, a.content_id, 7
FROM attractions a
JOIN regions d ON d.region_id = a.region_id
JOIN regions r ON r.region_id = COALESCE(d.parent_region_id, d.region_id)
WHERE r.region_code = '26' AND a.title = '송정해수욕장' AND a.is_active
ON DUPLICATE KEY UPDATE content_id = attraction_regional_highlights.content_id;
```

### 기존 DB에 여행 계획 대표 지역 적용

새 DB는 초기 스키마에 `travel_plans.region_id`가 포함된다. 기존 DB는 먼저 `SHOW COLUMNS FROM travel_plans LIKE 'region_id';`와 `SELECT COUNT(*) FROM travel_plans;`로 확인한다. 컬럼이 없고 계획이 0건이면 [대표 지역 추가 SQL](database/migrations/001-travel-plan-region.sql)을 해당 DB에 한 번 적용한다. 기존 계획이 있다면 각 계획에 매핑할 지역을 확인한 뒤 이관한다.


### 기존 DB에 AI 대화 유형 적용

`SHOW COLUMNS FROM ai_conversations LIKE 'conversation_type';`로 확인한다. 컬럼이 없으면 [AI 대화 유형 추가 SQL](database/migrations/002-ai-conversation-type.sql)을 한 번 적용한다. 기존 행이 있다면 모두 플래너 대화라는 v1.1 마이그레이션 전제와 일치하는지 확인한다.


### 기존 DB에 방문 인증 중복 방지 컬럼 적용

새 DB에는 초기 스키마의 `visit_records.request_hash`와 `response_snapshot`이 포함된다. 기존 DB에서는 아래 쿼리로 두 컬럼을 확인하고, 둘 다 없다면 [방문 인증 중복 방지 SQL](database/migrations/003-visit-request-idempotency.sql)을 한 번 적용한다. 하나만 있다면 누락된 컬럼을 확인한 뒤 보완한다.

```sql
SHOW COLUMNS FROM visit_records WHERE Field IN ('request_hash', 'response_snapshot');
```

2026-12-19 로컬 MySQL에서 두 컬럼 누락을 확인했다. 로그인과 방문 목록 조회는 성공했지만 방문 인증 요청은 `/error`에서 401을 반환했다. 마이그레이션 적용 후 8081에서 최초 방문과 재방문 저장(201), 동일 요청 재응답(200), 변경된 요청 키 재사용 거부(409), 인증 반경 초과 거부(422), 방문 상세 재조회를 확인했다.

최초 방문 보상 시연에는 활성 오브젝트와 해당 관광지 또는 관광지 유형의 활성 `FIRST_VISIT` 규칙이 필요하다. MySQL 통합 테스트는 테스트 전용 규칙을 트랜잭션 안에서 만들고 종료 시 롤백한다. 2026-12-19 로컬 MySQL에서 최초 방문 보상·인벤토리·알림 각 1건과 동일 요청 재시도 및 재방문 시 중복 지급 방지를 검증했다. `back/`에서 로컬 환경변수를 불러온 뒤 `RUN_MYSQL_TESTS=true ./gradlew test --tests '*VisitRewardMySqlIntegrationTests'`로 실행한다.


### AI 플래너 메시지 검증

`back/.env`에 `AI_CHAT_MODEL=openai`와 SSAFY의 `GMS_API_KEY`를 설정한 뒤 서버를 재시작한다. `openai`는 Spring AI의 호환 클라이언트를 선택하는 값이다. 호출 대상은 GMS OpenAI 호환 경로이며, 기본 `GMS_CHAT_MODEL`은 `gpt-4.1-mini`, 최대 응답은 256토큰이다. Swagger에서 로그인하고 PLANNER 대화를 생성한 후 메시지 요청을 보낸다. 필수 조건을 일부만 보내면 추가 질문이 나타나고, 나머지 조건을 이어서 보내면 `ready=true`인지 확인한다. 자동 테스트는 모델 응답을 대체한다.

## 소셜 로그인

- [ ] 카카오·네이버 개발자 콘솔에서 로그인과 이메일 제공을 설정하고 백엔드 콜백 URL을 등록한다.
- [ ] `SOCIAL_KAKAO_CLIENT_ID`, `SOCIAL_KAKAO_CLIENT_SECRET`, `SOCIAL_KAKAO_CALLBACK_URL` 및 네이버의 `SOCIAL_NAVER_*` 변수에 환경별 값을 설정한다. 로컬에서 백엔드 포트가 8081이면 예시 콜백의 포트도 8081로 맞춘다.
- [ ] 프론트와 백엔드의 쿠키 정책을 확인한다. 콜백 성공 후 프론트가 인증 쿠키를 포함해 `POST /api/v1/auth/refresh`를 호출하고 로그인 상태를 초기화하는지 확인한다.
- [ ] 신규 가입, 재로그인, 인증 취소, 기존 회원과 동일한 이메일로 가입 시도, 동의 없이 신규 가입 시도를 각각 검증한다.


## RAG 문서 검색

- [ ] 기존 DB에는 `docs/database/migrations/005-rag-documents.sql`을 적용한다. 새 DB는 초기 스키마에 포함돼 있다.
- [ ] `back/.env`에 `AI_EMBEDDING_MODEL=openai`, `GMS_API_KEY`, 필요 시 `AI_EMBEDDING_BASE_URL`과 `GMS_EMBEDDING_MODEL`을 설정한다. 임베딩 호출이 허용된 키인지 확인한다.
- [ ] 관리자 계정으로 TXT·MD 가이드를 등록하고, 회원의 CHATBOT 대화에서 일반 메시지로 근거 답변과 출처를 검증한다. 문서에 근거가 없는 질문이 일반 AI 답변으로 이어지는지 확인한다.
- [ ] 문서 삭제 후 새 검색에서 해당 문서가 제외되는지 확인한다. 모델을 변경하면 기존 문서는 새 모델로 다시 등록한다.

GMS 키를 갱신하기 전에는 MySQL과 테스트용 AI 모델을 연결해 문서 등록, 검색, 출처 저장과 삭제를 검증할 수 있다. 마이그레이션 적용 후 `back/`에서 로컬 환경변수를 불러오고 `RUN_RAG_MYSQL_TESTS=true ./gradlew test --tests '*RagMySqlIntegrationTests'`를 실행한다. 테스트는 트랜잭션으로 롤백하며 외부 AI API를 호출하지 않는다.


## 가입 이메일 인증

- [ ] 기존 인증 메일 발송 환경에서 가입 인증 코드가 수신되는지 확인한다.
- [ ] 같은 이메일과 인증 코드를 사용해 가입하고, 로그인 후 회원 정보의 `emailVerified`를 확인한다. 발급 API의 `202`는 발송 요청 접수를 의미한다.
