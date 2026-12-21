# My Real SSAFY 프론트엔드

여행지를 탐색하고, 취향에 맞는 일정을 만든 뒤 여행 공간과 기록으로 이어지는 Vue 프로토타입입니다. 프론트는 `front/`에서 실행하고, Spring Boot와 데이터 저장소 설정은 백엔드 팀이 관리합니다.

## 로컬 실행

프로젝트 루트에서 실행합니다. 현재 잠금 파일의 테스트 의존성까지 맞추려면 Node.js 22.22.2 이상인 22.x 또는 Node.js 24.15 이상인 24.x를 사용하세요.

```powershell
cd front
npm ci
npm run dev -- --host localhost --port 5173 --strictPort
```

브라우저에서 http://localhost:5173 을 엽니다. 관광지 탐색에는 Spring Boot와 TourAPI 데이터가 수집된 MySQL이 필요합니다. 회원가입, 로그인, 마이페이지 저장을 확인할 때는 Redis도 필요합니다.

```powershell
npm run test:unit -- --run
npm run build
```

배포 결과물은 `front/dist/`에 생성됩니다. 호스팅 서버에서 Vue Router 경로를 직접 열거나 새로고침할 때 `index.html`을 제공하도록 설정하세요. 팀 저장소에는 `node_modules/`, `dist/`, 개인 환경 파일을 올리지 않습니다.

## 환경 설정

개발 서버의 기본 API 주소는 `http://localhost:8080/api/v1`입니다. 배포 빌드는 프론트와 같은 주소의 `/api/v1`을 기본으로 사용하므로 호스팅에서 해당 경로를 Spring Boot로 전달해야 합니다. 별도 팀 서버를 사용하려면 `front/.env.local`에 아래 공개 설정값을 입력한 후 개발 서버를 다시 실행하거나 배포용으로 다시 빌드합니다.

```dotenv
VITE_API_BASE_URL=http://localhost:8080/api/v1
# 공식 정책 URL이 정해지면 등록합니다.
# VITE_TERMS_URL=https://example.com/terms
# VITE_PRIVACY_URL=https://example.com/privacy
```

- `VITE_*` 값은 브라우저에 전달됩니다. 비밀번호, JWT 키, 메일 키는 여기에 넣지 않습니다.
- 서버의 기본 `FRONTEND_URL`은 `http://localhost:5173`입니다. 별도 포트나 호스트를 사용하면 백엔드 담당자와 허용 주소를 맞추세요.
- 검증 흐름은 **회원가입 → 로그인 → 마이페이지 조회 → 새로고침 후 세션 복구 → 로그아웃**입니다. 로그인 응답의 Access Token은 메모리에 보관하고, Refresh Token은 서버가 설정한 HttpOnly 쿠키로 브라우저가 관리합니다.
- 운영 가입 전에 팀에서 확정한 이용약관 및 개인정보 처리방침 링크를 등록해야 합니다. 비밀번호 재설정은 백엔드 메일 환경을 설정한 후 실제 링크로 검증합니다.

## 구현 범위

| 기능 | 데이터 및 연동 상태 |
| --- | --- |
| 로그인·회원가입·로그아웃·재발급·비밀번호 재설정 | `/api/v1/auth` 호출 구현 |
| 마이페이지·프로필·비밀번호 변경·탈퇴·여행 취향 | `/api/v1/members` 호출 구현 |
| 관광지 탐색·지도 | 백엔드 지역·유형 필터, 관광지 검색·상세, 12개 단위 페이지 이동 및 검색 결과 좌표 개략도 |
| 여행 플래너·일정 관리 | AI 일정 제안·승인, 서버 일정 목록·상세 조회 연동. 기존 브라우저 일정은 내 여행에서 열 수 있습니다. |
| 여행 공간·기록·커뮤니티 | 브라우저 시연용 데이터. GPS 버튼은 시연용 기준점 기준 200m 이내 및 위치 정확도 100m 이하를 브라우저에서 판정합니다. 개발 서버에 예시 위치 체험 버튼이 있습니다. 실제 인증과 보상 발급은 서버 연동 대기 |
| 관리자 | 개발 서버의 `/admin` 미리보기. 이 브라우저의 페이지 조회 집계이며 방문자 수나 서비스 전체 통계가 아님. 예시 모드는 따로 제공 |
| 여행 챗봇 | 키워드 기반 시연용 응답 |

개발 서버 전용 확인 경로는 마이페이지 `/account?preview=1`과 관리자 `/admin`입니다. 로그인 후 마이페이지는 오른쪽 위 닉네임 메뉴에서 엽니다. 개발 환경에서 `ADMIN` 계정으로 로그인하면 같은 메뉴에 관리자 대시보드가 표시됩니다. 배포 빌드의 `/admin`은 페이지 없음 화면을 표시하며, 실제 운영 관리자 기능은 서버에서 역할과 권한을 검증하는 API가 준비된 후 연결합니다.

## 코드 위치

- `src/App.vue`, `src/router/`, `src/shell.css`는 공통 레이아웃과 화면 이동입니다.
- `src/api.js`, `src/stores/auth.js`, `src/AuthView.vue`, `src/AccountView.vue`는 인증과 회원 연동입니다.
- `src/planner/`는 취향 분석, 일정 생성, 시연용 저장을 담당합니다.
- `src/demoPlaces.js`, `src/communityData.js`, `src/analytics.js`는 시연 화면의 데이터입니다. 실제 API 연동 시 이 데이터 공급부부터 교체하면 됩니다.

OpenAPI 계약은 [프로젝트 명세](../docs/api/openapi.yaml), 오류 응답은 [오류 코드](../docs/api/ERROR_CODES.md)를 참고하세요.
