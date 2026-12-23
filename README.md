# TRIPBIT

> 취향에 맞게 계획하고, 여행하며 수집하고, 나만의 추억으로 기록하다.

**공공 관광 데이터와 AI를 활용한 맞춤형 여행 계획·위치 기반 수집·여행 기록 플랫폼**

[서비스 바로가기](https://tripbit.duckdns.org) 

---

## 제출 산출물 바로가기

**[제출 문서 전체 목록](docs/submission/README.md)**

| 요구사항 정의서 | Use-Case Diagram | ER Diagram | WBS | 간트 차트 | 화면설계서 |
|---|---|---|---|---|---|
| [01 요구사항 Excel](docs/submission/01_REQUIREMENTS.xlsx) | [02 유스케이스](docs/submission/02_USE_CASE_DIAGRAM.md) | [03 ERD](docs/submission/03_ER_DIAGRAM.md) | [04 WBS](docs/submission/04_WBS.md) | [05 간트](docs/submission/05_GANTT_CHART.md) | [06 화면설계](docs/submission/06_SCREEN_DESIGN.md) |

요구사항 Google Sheets와 화면설계 Figma 링크는 각 문서에 빈칸으로 두었습니다. 화면설계서는 현재 코드 기준 초안이며 최종 캡처·디자인 자료를 추가할 수 있습니다.

## 목차

- [1. 프로젝트 소개](#introduction)
- [2. 프로젝트 기획 배경](#background)
- [3. 핵심 서비스 기능](#features)
- [4. 서비스 이용 흐름](#flow)
- [5. 기술 스택](#stack)
- [6. 시스템 아키텍처](#architecture)
- [7. 핵심 기술 설계](#design)
- [8. 데이터베이스 설계](#database)
- [9. API 설계 및 연동](#api)
- [10. 핵심 비즈니스 정책](#policies)
- [11. 프로젝트 디렉터리 구조](#directory)
- [12. 개발 환경 설정 및 실행 방법](#local)
- [13. Git 협업 규칙](#collaboration)
- [14. AWS 배포 및 운영](#deployment)
- [15. 테스트 전략과 시연](#validation)
- [16. 보안 및 데이터 관리](#security)
- [17. 개발 일정](#schedule)
- [18. 개발 진행 현황](#progress)
- [19. 팀원 및 역할](#team)
- [20. 프로젝트 관련 문서](#documents)
- [21. 기대 효과](#benefits)

---

<a id="introduction"></a>

## 1. 프로젝트 소개

### 1.1 프로젝트 개요

TRIPBIT은 국내 관광지 탐색, 교통편 선택, AI 여행 일정 생성, 예산 관리, 실제 방문과 여행 기록을 연결하는 반응형 웹 서비스입니다.

사용자는 지역과 여행 취향에 맞는 장소를 찾고, 출발지·도착지·시간·예산을 입력해 여행 계획을 제안받습니다. 선택한 교통편의 도착 시간에 맞춰 명소와 근처 맛집·카페를 살펴보고, 승인한 일정을 내 여행에 저장합니다. 여행 중에는 GPS로 방문과 지역 도착을 인증해 수집품을 얻고, 여행 후에는 사진과 Markdown 일기로 경험을 남깁니다.

### 1.2 프로젝트 기본 정보

| 항목 | 내용 |
|---|---|
| 프로젝트명 | **TRIPBIT** |
| 프로젝트 유형 | SSAFY 16기 Java Track 최종 관통 프로젝트 |
| 개발 기간 | 2026.11.30 ~ 2026.12.23 |
| 팀 구성 | 프론트엔드·백엔드 2인 협업 |
| 서비스 형태 | 반응형 웹 애플리케이션 |
| 배포 주소 | https://tripbit.duckdns.org |
| 형상 관리 | Git / GitLab |
| 주요 기술 | Vue 3, Spring Boot, Spring AI, MyBatis, MySQL, Redis |
| 운영 환경 | AWS EC2, Nginx, Docker Compose, systemd, HTTPS |
| 문서 기준 | 현재 구현과 배포 확인 결과. 외부 서비스별 검증 범위는 15·18절 참고 |

저장소 이름과 Java 패키지 등 기존 코드 식별자는 실행·협업 호환을 위해 유지하며, 서비스명은 TRIPBIT으로 사용합니다.

---

<a id="background"></a>

## 2. 프로젝트 기획 배경

### 2.1 기존 여행 서비스의 문제점

- 여행지, 이동편, 음식점, 숙소와 예산을 여러 서비스에서 따로 비교해야 합니다.
- AI가 추천한 장소가 실제 관광 데이터와 다르거나 이동 동선이 지나치게 길 수 있습니다.
- 날씨나 교통 조건이 바뀌면 기존 일정을 다시 정리해야 합니다.
- 함께 여행하는 사람과 일정·경비를 공유하고 수정하기 어렵습니다.
- 여행 후 사진, 일기와 방문 기록이 흩어져 경험을 다시 찾기 어렵습니다.

### 2.2 해결 방안

| 문제 | TRIPBIT의 접근 |
|---|---|
| 정보 탐색의 분산 | 공공 관광 데이터·지도·교통편을 같은 여행 흐름에서 조회 |
| 개인화 부족 | 여행 취향·예산·인원·교통수단을 반영한 일정 제안 |
| 관광 목적과 다른 인기 순위 | 중심 관광지 순위와 지역 대표 명소를 함께 활용 |
| 비효율적인 동선 | 도착 시간과 가까운 명소·맛집·카페를 고려 |
| 공동 계획의 어려움 | 일정 공유 링크와 열람·편집 권한 |
| 여행 경험의 분산 | GPS 방문 기록, 지역 수집품, 여행 일기와 커뮤니티 연결 |

### 2.3 서비스 목표

1. 실제 관광 데이터를 활용해 여행 계획 준비 시간을 줄입니다.
2. 교통편의 시간·운임과 사용자 조건을 함께 고려한 일정을 제공합니다.
3. 계획 저장·공유·수정부터 여행 기록까지 이어지는 흐름을 제공합니다.
4. 방문과 지역 수집품을 통해 여행 경험을 지속적으로 보관합니다.
5. 외부 데이터와 AI 결과의 한계를 안내하고 사용자 승인 후 일정을 반영합니다.

---

<a id="features"></a>

## 3. 핵심 서비스 기능

### 3.1 회원 및 인증 관리

- 이메일 인증을 통한 일반 회원가입, 로그인·로그아웃, 세션 복구.
- 회원 정보·여행 취향·프로필 이미지 변경과 비밀번호 재설정.
- 카카오·네이버 소셜 로그인과 기존 회원의 소셜 계정 연결.
- 로그인 상태에서 제공자 인증 후 연결 확인. 기존 이메일만으로 계정을 자동 병합하지 않습니다.

### 3.2 관광지 검색 및 탐색

- 지역·유형·키워드·실내외 조건으로 검색하고 상세·지도·이미지를 조회합니다.
- 기본 인기순, 한 페이지 24개를 사용합니다. 지역 대표 명소와 중심 관광지 순위를 별도 DB에서 관리합니다.
- 전국은 지역 편중을 줄이고, 지역 선택은 대표 명소를 우선하며, 검색은 이름 정확 일치를 우선합니다.
- 지역 축제를 기간으로 조회하고 날짜순으로 확인합니다. 축제 기간·운영 시간은 원본 제공 여부에 따라 비어 있을 수 있습니다.

### 3.3 여행 일정 및 경비 관리

- 여행 계획·날짜별 방문지·순서를 저장하고 지도에서 경로를 확인합니다.
- 본인이 저장한 일정의 예산과 지출을 관리합니다.
- 공유 링크로 초대하고 열람자·편집자 권한을 구분합니다. 공개 일정은 비회원도 열람할 수 있습니다.
- 공동 편집 시 버전 충돌을 검증하고 최신 일정을 다시 조회합니다.

### 3.4 AI 항로 설계소

- 출발지·목적지·날짜·인원·취향·예산·교통수단을 입력해 일정을 제안받습니다.
- 실제 조회된 교통편 중 사용자가 선택한 열차 등의 도착 시간과 운임을 반영합니다.
- 핵심 관광지와 가까운 맛집·카페를 함께 구성하고 예산 부족은 budgetNotice로 안내합니다.
- 제안 검토·수정 후 승인하면 내 여행에 저장합니다. 승인 전 제안과 저장된 일정은 분리합니다.
- 날씨 대체 제안은 외부 API와 모니터링 설정이 활성화된 경우 사용합니다.

### 3.5 AI 여행 챗봇과 참고문서

- 관광지·이동·여행 준비에 대해 질문하고 추천 장소 상세로 이동합니다.
- 등록·색인한 참고문서를 자동으로 검색해 답변에 활용합니다.
- 관련 문서가 없으면 일반 AI 응답으로 이어지며, 문서 근거를 임의로 만들지 않습니다.
- 모델 호출 키, 임베딩 권한과 참고문서 데이터는 운영 환경에 별도로 준비합니다.

### 3.6 GPS 방문 인증과 지역 수집품

- 관광지 방문 인증과 시·도 도착 인증을 별도 흐름으로 제공합니다.
- 관광지 방문은 거리·정확도·측정 시각을 검증하고, 최초 보상은 중복 지급하지 않습니다.
- 지역 수집품은 행정구역 기준의 도착 인증으로 인벤토리에 한 번 지급합니다.
- 획득 가능한 지역 수집품 확인과 알림을 제공하며, 여행섬 배치를 지급 조건으로 요구하지 않습니다.

### 3.7 수집품 보관함과 기존 여행 공간

- 보유 오브젝트와 획득 이력을 조회합니다.
- 기존 여행섬·배치 API는 호환 기능으로 유지합니다. 새 지역 수집품 획득 흐름과 구분합니다.
- 배치 기능에서는 개별 소유 ID, 격자 범위·충돌·버전을 검증합니다.

### 3.8 여행 기록 및 일기

- 방문 인증과 연결한 일기와 방문 없이 작성하는 자유 일기를 서버에 저장합니다.
- Markdown 본문, 로컬 사진 파일 업로드와 사진 목록을 지원합니다.
- 작성자 권한과 일기 공개 범위, 이미지 파일 공개 범위를 각각 검증합니다.

### 3.9 커뮤니티·핫플레이스·공지

- 여행 후기·Q&A·게시글·댓글·좋아요와 첨부 일정을 제공합니다.
- 핫플레이스 위치·사진을 등록하고 관광 소식과 공지사항을 조회합니다.
- 작성자 수정·삭제와 관리자 운영 권한을 구분합니다.

### 3.10 관리자 기능

- 회원 상태, 콘텐츠, 관광지, 공지, 오브젝트·보상 규칙과 AI 참고문서를 관리합니다.
- 운영 API는 서버에서 ADMIN 권한을 검사합니다.
- 로컬 개발용 미리보기 계정과 실제 배포 계정은 별개입니다.

---

<a id="flow"></a>

## 4. 서비스 이용 흐름

| 단계 | 사용자 경험 |
|---|---|
| 여행 전 | 관광지 탐색 → 출발지·목적지·예산·취향 입력 → 교통편 선택 → AI 제안 검토 → 내 여행 저장 |
| 여행 중 | 일정·경비 확인 → 위치 권한 동의 → 지역 도착 또는 관광지 방문 인증 → 수집품·알림 확인 |
| 여행 후 | 여행 일기·사진 저장 → 공개 범위 설정 → 커뮤니티와 일정 공유 |

### 여행 전

1. 로그인하고 여행 취향을 설정합니다.
2. 관광지와 교통편을 조회합니다.
3. AI 제안을 검토하고 원하는 교통편·방문지를 선택합니다.
4. 승인한 일정을 내 여행에 저장하고 동행자에게 공유합니다.

### 여행 중

1. 내 여행에서 일정·이동·경비를 확인합니다.
2. 위치 권한을 허용하고 관광지 방문 또는 지역 도착을 인증합니다.
3. 수집품과 알림을 확인하고 필요하면 일정을 수정합니다.

### 여행 후

1. 방문 기록 또는 자유 일기를 작성하고 사진을 올립니다.
2. 공개 범위를 정해 후기·일정을 커뮤니티에 공유합니다.
3. 보관함과 여행 기록에서 이전 여행을 다시 확인합니다.

---

<a id="stack"></a>

## 5. 기술 스택

| 구분 | 실제 구성 |
|---|---|
| 프론트엔드 | Vue 3, Vite, Vue Router, Pinia, Fetch 기반 API 모듈 |
| 백엔드 | Java 17, Spring Boot, Spring MVC·Security·AI, MyBatis, Gradle |
| 영구 데이터 | MySQL 8.4 |
| 인증·단기 상태 | Redis 7.4 |
| 배포 | AWS EC2 1대, Nginx, 백엔드 systemd 서비스, MySQL·Redis Docker Compose |
| 외부 서비스 | TourAPI, 중심 관광지 API, TAGO, Kakao Maps·로컬 검색, 카카오·네이버 OAuth, GMS, 메일·날씨 제공자 |

### 5.1 Frontend

Vue 3와 Vite로 SPA를 구성하고, Vue Router로 화면 경로를 관리합니다. Pinia는 로그인·화면 상태를 관리하며 Fetch 기반 공통 API 모듈로 서버와 통신합니다. Kakao Maps와 브라우저 Geolocation을 사용합니다.

### 5.2 Backend

Java 17, Spring Boot, Spring MVC·Security·Validation·AI, MyBatis와 Gradle을 사용합니다. JUnit·Mockito로 서비스 로직과 HTTP·권한 흐름을 검증합니다.

### 5.3 Database

MySQL 8.4는 회원·관광지·여행·기록 데이터를 저장하고, Redis 7.4는 인증 세션과 유효기간이 있는 상태를 관리합니다.

### 5.4 AI 및 외부 API

GMS의 OpenAI 호환 API, 한국관광공사 TourAPI·중심 관광지 API, TAGO 교통정보, 카카오 지도·장소 검색, 카카오·네이버 로그인, 메일·날씨 제공자를 연동합니다. 기능별 승인과 키 설정이 필요합니다.

### 5.5 Infrastructure & Collaboration

GitHub로 소스를 관리하고 Docker Compose로 MySQL·Redis를 실행합니다. EC2의 Nginx가 정적 파일과 API 프록시를 제공하며 systemd가 백엔드를 관리합니다. HTTPS는 Certbot 인증서를 사용합니다.

---

<a id="architecture"></a>

## 6. 시스템 아키텍처

### 6.1 전체 시스템 구조

![TRIPBIT 시스템 아키텍처](docs/images/tripbit-system-architecture.png)

구성 상세와 편집 가능한 Mermaid 다이어그램은 [아키텍처 문서](docs/ARCHITECTURE.md)를 참고하세요.

백엔드는 기능별 패키지의 Controller → Service → Mapper 계층으로 구성한다. 외부 API 연동과 인증·오류 응답 등 공통 처리를 분리한다. AI 제안과 실제 저장 계획은 분리해 사용자 승인 후 반영한다. 경로 최적화의 직선거리 기반 추정은 실제 도로 교통시간과 구분한다.

### 6.2 백엔드 아키텍처

인증·회원·관광지·일정·AI·방문·보상·기록·커뮤니티·관리 기능을 패키지로 나누는 Modular Monolith 구조입니다. Controller는 HTTP 요청과 응답, Service는 정책과 트랜잭션, Mapper는 SQL 접근을 담당합니다. 외부 API 클라이언트는 도메인 처리와 분리합니다.

### 6.3 프론트엔드 아키텍처

TRIPBIT의 데스크톱·앱 창 형태 UI 위에서 각 기능 화면을 제공합니다. 공통 셸, 라우터, 인증 스토어와 API 모듈을 공유하고 기능별 Vue 화면으로 나눕니다. 운영 환경에서는 같은 도메인의 /api/v1로 통신합니다.

---

<a id="design"></a>

## 7. 핵심 기술 설계

AI 제안과 저장 계획의 분리, 관광지 정렬, GPS 방문·지역 도착 인증, 최초 지급, JWT·Redis 세션, 소셜 계정 연결과 공동 편집의 정합성을 설계했습니다.

상세 내용: [기술 설계](docs/ARCHITECTURE.md)

---

<a id="database"></a>

## 8. 데이터베이스 설계

MySQL 8.4에 회원·관광지·일정·기록·커뮤니티·수집품 데이터를 저장합니다. 관광지 순위와 지역 대표 명소는 별도 테이블로 관리하며, Redis에는 로그인 세션과 만료 상태를 보관합니다.

ERD 다이어그램: **[TRIPBIT ERDCloud](https://www.erdcloud.com/d/E7kjWHZt7FMqMMwXk)**

테이블·컬럼·제약조건 원본은 [초기 스키마](docs/database/schema.sql), ERDCloud 가져오기용 DDL은 [tripbit-erdcloud.sql](docs/database/tripbit-erdcloud.sql)을 참고하세요. 가져오기용 DDL에는 42개 테이블·327개 컬럼·67개 외래키가 포함되며 데이터 INSERT는 없습니다. 실제 DB 초기화에는 원본 스키마를 사용합니다.

---

<a id="api"></a>

## 9. API 설계 및 연동

API 기준 경로는 `/api/v1`입니다. JSON·Bearer 인증을 사용하고, 쿠키가 필요한 요청에는 `credentials: include`를 적용합니다. 개인 데이터는 소유권을, 관리 API는 ADMIN 권한을 검사합니다.

상세 내용: [API 명세 및 연동 상세](docs/api/API_SPEC.md)

오류 분기는 message 문자열 대신 code로 처리합니다. [오류 코드](docs/api/ERROR_CODES.md)와 [OpenAPI](docs/api/openapi.yaml)를 함께 참고하세요.

---

<a id="policies"></a>

## 10. 핵심 비즈니스 정책

AI 일정은 사용자 승인 후 반영합니다. 소셜 계정은 이메일만으로 합치지 않고 기존 로그인과 제공자 인증을 확인합니다. 관광지 최초 보상·지역 수집품은 중복 지급하지 않으며 자유 일기는 방문 인증 없이 작성할 수 있습니다.

상세 내용: [기능 명세서의 최종 정책](docs/functional-spec.md)

---

<a id="directory"></a>

## 11. 프로젝트 디렉터리 구조

```text
MyRealSsafy/
├── README.md                    # 프로젝트 소개·주요 기능·빠른 시작·문서 안내
├── back/
│   ├── src/main/java/           # 도메인별 API·서비스·외부 연동
│   ├── src/main/resources/      # 설정·MyBatis SQL·지역 경계 자료
│   ├── src/test/                # 단위·HTTP·DB 연동 테스트
│   ├── database/migrations/     # 추가 DB 보완 SQL
│   ├── .env.example             # 서버 환경변수 템플릿
│   └── build.gradle
├── front/
│   ├── src/                     # Vue 화면·공통 셸·스토어·API
│   ├── public/                  # 정적 이미지·음원
│   └── package.json
├── docs/
│   ├── submission/              # 번호순 제출 문서 6종·제출 목록
│   ├── functional-spec.md         # 기능 명세
│   ├── ARCHITECTURE.md            # 기술·보안 설계
│   ├── DEVELOPMENT.md             # 개발·수집
│   ├── DEPLOYMENT.md              # 배포·운영
│   ├── TESTING.md                 # 테스트·시연
│   ├── CREDITS.md                 # 데이터·음원 출처
│   ├── api/                      # API 명세·오류 코드·OpenAPI
│   │   └── openapi.yaml         # API 계약·Swagger 빌드 입력
│   ├── database/                # 초기 스키마·마이그레이션
│   └── ai-reference/            # 서비스에 등록하는 참고문서 예시
└── infra/compose.dev.yml         # MySQL·Redis 개발 실행 환경
```

개인 .env, DB 덤프, SSH 키, node_modules와 빌드 산출물은 저장소·제출 대상에서 제외합니다.

---

<a id="local"></a>

## 12. 개발 환경 설정 및 실행 방법

### 프로젝트 다운로드

```bash
git clone https://github.com/yunju-hwang/MyRealSsafy.git
cd MyRealSsafy
```

### 12.1 준비

Java 17, Node.js 24.12 이상인 24.x 또는 프로젝트 engines에 맞는 버전, Docker Compose v2를 준비한다. back/.env.example을 back/.env로 복사하고 DB 비밀번호·루트 비밀번호·JWT 비밀키에 서로 다른 값을 넣는다. 실제 키·계정정보·DB 덤프·인증서 개인 키는 제출 파일이나 Git에 넣지 않는다.

### 12.2 MySQL·Redis

프로젝트 루트에서 실행한다.

```bash
docker compose --env-file back/.env -f infra/compose.dev.yml up -d mysql redis
docker compose --env-file back/.env -f infra/compose.dev.yml ps
docker compose --env-file back/.env -f infra/compose.dev.yml exec redis redis-cli ping
```

MySQL 로그의 ready for connections와 Redis PONG을 확인한다. 두 DB 포트는 서버의 127.0.0.1에만 바인딩된다. 최초 초기화 후에는 .env 비밀번호만 바꿔도 기존 DB 계정 비밀번호가 변경되지는 않는다.

### 12.3 백엔드

Windows PowerShell의 back 폴더에서 실행한다.

```powershell
cd back
.\gradlew.bat bootRun
```

Linux/macOS는 같은 폴더에서 ./gradlew bootRun을 사용한다. back 디렉터리에서 실행하면 Spring 설정이 해당 .env를 읽는다. 기본 포트는 8081이다.

```bash
curl http://127.0.0.1:8081/actuator/health
```

### 12.4 프론트엔드

별도 터미널의 front 폴더에서 실행한다.

```bash
npm ci
npm run dev
```

개발 API 기본값은 http://localhost:8081/api/v1이다. VITE_API_BASE_URL로 덮어쓸 수 있으며, 운영 빌드는 /api/v1을 사용한다. VITE_KAKAO_MAP_APP_KEY는 지도용 JavaScript 키다. VITE_* 값은 브라우저에 공개되므로 서버 비밀값을 넣지 않는다.

### 12.5 관광 데이터 수집

back/.env에 TOUR_API_KEY, TOUR_HUB_API_KEY를 입력한다. 수집 명령은 Spring Boot 메인 서버와 다른 Java 실행 진입점이므로 필요한 환경값을 셸 환경으로도 전달한 상태에서 실행한다. API 호출 한도와 실패 로그를 확인한다.

```bash
cd back
./gradlew importTourAttractions -PtourProvince=ALL -PtourSize=100
./gradlew importTourHubRankings -PhubProvince=ALL
```

Windows에서는 ./gradlew 대신 .\gradlew.bat를 사용한다. hubMonth를 생략하면 한국 시간 기준 지난달을 사용한다. 지역 코드는 공공데이터 수집용 코드와 API 내부 regionId를 혼동하지 않는다. 관광지 수집 후 미분류 시설 보완 작업은 다음 명령으로 실행할 수 있다.

```bash
docker compose --env-file back/.env -f infra/compose.dev.yml up classify-attractions
```

인기 정렬을 위한 attraction_hub_rankings와 attraction_regional_highlights는 관광지와 함께 보존한다. DB를 이전할 때에는 regions, attraction_types, attractions, attraction_images도 함께 이동해 ID 관계를 유지한다. 데이터가 있는 대상 DB에는 덤프를 무조건 재실행하지 않는다.

### 서비스 접속

| 서비스 | 주소 |
|---|---|
| 로컬 Frontend | http://localhost:5173 |
| 로컬 Backend | http://localhost:8081 |
| 로컬 상태 확인 | http://localhost:8081/actuator/health |
| 로컬 Swagger UI | http://localhost:8081/swagger-ui/index.html |
| 운영 서비스 | https://tripbit.duckdns.org |
| 운영 상태 확인 | https://tripbit.duckdns.org/actuator/health |

상세 설정과 데이터 수집: [개발 환경 문서](docs/DEVELOPMENT.md)

---

<a id="collaboration"></a>

## 13. Git 협업 규칙

### 13.1 브랜치와 변경 단위

main은 통합 기준으로 사용하고 기능 작업은 별도 브랜치에서 진행합니다. 변경한 기능, 관련 API·화면, 검증 결과를 함께 남깁니다. 다른 팀원이 작업 중인 화면·파일은 합의한 범위에서 수정합니다.

### 13.2 커밋과 검토

커밋은 기능·수정·문서 등 목적별로 나눕니다. API를 변경하면 호출부와 권한·오류 처리까지 함께 확인합니다. 배포 전에는 반영한 커밋과 서버의 JAR·정적 파일 버전을 맞춥니다.

### 13.3 공유 금지 데이터

.env, API Secret, DB 비밀번호·덤프, 인증서 개인 키와 회원 개인정보는 커밋하지 않습니다. 로컬 미리보기 로그인과 실제 서버 인증을 구분하고, 테스트 결과를 운영 검증 결과와 혼동하지 않습니다.

---

<a id="deployment"></a>

## 14. AWS 배포 및 운영

EC2 한 대에서 Nginx가 HTTPS와 Vue 정적 파일을 제공하고, `/api/` 요청을 Spring Boot 8081로 전달합니다. 백엔드는 systemd 서비스, MySQL·Redis는 Docker Compose로 실행합니다.

상세 내용: [AWS 배포 가이드](docs/DEPLOYMENT.md)

---

<a id="validation"></a>

## 15. 테스트 전략과 시연

계정 연결 변경 범위에서 백엔드 16개·프론트 7개 테스트와 양쪽 빌드를 확인했습니다. 이 결과는 전체 서비스나 실제 외부 제공자의 통합 성공을 의미하지 않으며 AI·메일·OAuth·GPS는 운영 환경에서 별도 검증합니다.

상세 내용: [테스트 명세 및 시연 순서](docs/TESTING.md)

---

<a id="security"></a>

## 16. 보안 및 데이터 관리

HTTPS·HttpOnly/Secure 쿠키, 서버의 역할·소유권 검사, OAuth state와 일회성 증표 검증을 사용합니다. 비공개 이미지 접근을 구분하고, DB·Redis를 외부에 직접 노출하지 않습니다. 실제 `.env`·키·DB 덤프·개인정보는 Git과 제출 파일에서 제외합니다.

상세 내용: [보안·데이터 관리 설계](docs/ARCHITECTURE.md)

---

<a id="schedule"></a>

## 17. 개발 일정

| 기간 | 주요 작업 |
|---|---|
| 11.30 ~ 12.04 | 기획·요구사항·화면·DB·API 설계 |
| 12.07 ~ 12.17 | 주요 기능 개발과 API 연동 |
| 12.18 ~ 12.22 | 통합 검증·수정·배포·발표 준비 |
| 12.23 | 최종 제출 및 발표 |

상세 내용: [WBS](docs/submission/04_WBS.md) · [간트 차트](docs/submission/05_GANTT_CHART.md)

---

<a id="progress"></a>

## 18. 개발 진행 현황

### 18.1 구현·배포 확인 현황

| 항목 | 현재 상태 |
|---|---|
| 관광지·순위·대표 명소 | 데이터 이전과 배포 사이트 관광지 조회 확인 |
| EC2·Nginx·도메인·HTTPS | 외부 HTTPS 화면과 health UP 확인 |
| 자동 실행 | systemd active·enabled 확인 |
| 카카오·네이버 연결 확장 | 백엔드·프론트 변경, 관련 자동 테스트와 빌드 통과 |
| AI·메일·OAuth 실연동 | 운영 키와 제공자 설정 후 각 시나리오로 확인 필요 |
| 관리자 계정 | 실제 회원을 확인한 후 ADMIN 권한으로 별도 확인 필요 |
| 뉴스 자동 적재 등 확장 항목 | 구현·데이터 상태를 추가 확인하고 미검증은 완료로 표시하지 않음 |

전체 범위: [요구사항 명세서](docs/submission/01_REQUIREMENTS.md) · 검증 절차: [테스트 문서](docs/TESTING.md)

---

<a id="team"></a>

## 19. 팀원 및 역할

| 담당 | 주요 역할 |
|---|---|
| 프론트엔드 | TRIPBIT 화면·공통 셸, 지도·입력 흐름, API 호출, 로딩·빈 결과·오류·권한 표시 |
| 백엔드 | 인증·회원·관광 데이터·일정·AI·GPS·수집품·커뮤니티·관리 API, DB·외부 API·서버 배포 |
| 공동 | 요구사항 합의, API 계약 조율, 통합 테스트, 시연·발표와 제출 |

개인 이름·학번 등 제출 양식의 인적 사항은 팀에서 확정한 정보로 기입합니다.

---

<a id="documents"></a>

## 20. 프로젝트 관련 문서

### 필수 제출 산출물

평가 항목별 원본과 외부 링크는 **[제출 문서 목록](docs/submission/README.md)**에 모았습니다.

| 문서 | 내용 |
|---|---|
| [01 요구사항 정의서 Excel](docs/submission/01_REQUIREMENTS.xlsx) · [명세 원본](docs/submission/01_REQUIREMENTS.md) | 프로젝트 개요·요구사항 443개·현황 집계 |
| [02 Use-Case Diagram](docs/submission/02_USE_CASE_DIAGRAM.md) | 행위자·전체 요약·영역별 다이어그램·예외 흐름 |
| [03 ER Diagram](docs/submission/03_ER_DIAGRAM.md) | ERDCloud·DB 원본 SQL 연결 |
| [04 WBS](docs/submission/04_WBS.md) | 작업·담당 역할·기간·선행·완료 기준 |
| [05 간트 차트](docs/submission/05_GANTT_CHART.md) | WBS 일정 시각화 |
| [06 화면설계서](docs/submission/06_SCREEN_DESIGN.md) | 화면 ID·경로·구성·상태·전환 흐름, 최종 자료 링크 빈칸 |

### 개발 참고 문서

| 문서 | 내용 |
|---|---|
| [기능 명세서](docs/functional-spec.md) | 기능별 입력·처리·출력·최종 정책 |
| [아키텍처·기술 설계](docs/ARCHITECTURE.md) | 구조도·AI·GPS·인증·공유·보안 |
| [API 명세](docs/api/API_SPEC.md) | API 경로·요청·응답·연동 |
| [오류 코드](docs/api/ERROR_CODES.md) | 오류 식별자와 처리 참고 |
| [개발 환경](docs/DEVELOPMENT.md) | 로컬 실행·환경변수·데이터 수집 |
| [배포·운영](docs/DEPLOYMENT.md) | EC2·Nginx·HTTPS·재배포 |
| [테스트·시연](docs/TESTING.md) | 검증 명령·시나리오·한계 |
| [출처](docs/CREDITS.md) | 외부 데이터·음원 라이선스 기록 |

실행에 사용하는 원본 자료는 [OpenAPI](docs/api/openapi.yaml), [DB 초기 스키마](docs/database/schema.sql), [기본 마이그레이션](docs/database/migrations), [추가 마이그레이션](back/database/migrations), [Compose](infra/compose.dev.yml)에 보존합니다. [AI 참고문서 예시](docs/ai-reference)는 서비스에 등록하는 여행 자료입니다.

---

<a id="benefits"></a>

## 21. 기대 효과

TRIPBIT은 여행 계획을 세우는 단계부터 실제 방문과 기록까지 연결합니다. 사용자는 실제 관광 데이터와 교통편을 바탕으로 일정을 검토하고, 예산·동행자와 함께 계획을 관리하며, 여행 후에는 수집품과 일기로 경험을 다시 확인할 수 있습니다.

개발 측면에서는 공공데이터 활용, 생성형 AI·외부 API 연동, 위치 기반 인증, 데이터 정합성, 인증·인가, 프론트·백엔드 통합과 AWS 운영을 하나의 프로젝트에서 다룹니다.

**TRIPBIT — Plan your trip, collect your memories.**
