# My Real SSAFY | 마이리얼싸피

> 여행을 계획하는 순간부터 여행의 추억을 기록하는 순간까지, 나만의 여행을 완성하다.

**AI 능동형 여행 플래너와 위치 기반 여행섬 꾸미기 서비스**

---

## 1. 프로젝트 소개

### 1.1 프로젝트 개요

마이리얼싸피(My Real SSAFY)는 공공 관광 데이터와 생성형 AI를 활용하여 사용자 맞춤형 여행 일정을 제공하고, 실제 여행 경험을 나만의 여행섬에 기록할 수 있는 여행 플랫폼입니다.

기존 여행 서비스가 관광지 검색과 일정 관리에 집중했다면, 마이리얼싸피는 여행 전·중·후의 모든 경험을 하나의 서비스로 연결하는 것을 목표로 합니다.

AI를 활용하여 사용자의 여행 취향, 예산, 일정 등을 고려한 맞춤형 여행 계획을 생성하고, 여행 중 날씨와 같은 외부 환경의 변화에 따라 대체 일정을 능동적으로 제안합니다.

또한 GPS 기반 방문 인증을 통해 관광지별 오브젝트를 획득하고, 이를 나만의 여행섬에 배치함으로써 실제 여행 경험을 시각적으로 기록할 수 있습니다.

### 1.2 프로젝트 기본 정보

| 항목 | 내용 |
|---|---|
| 프로젝트명 | 마이리얼싸피 (My Real SSAFY) |
| 프로젝트 유형 | SSAFY 16기 1학기 최종 관통 프로젝트 |
| 개발 기간 | 2026.11.30 ~ 2026.12.23 |
| 서비스 형태 | 반응형 웹 애플리케이션 |
| 주요 기술 | Spring Boot, Vue.js, MySQL, Redis, Spring AI |
| 형상 관리 | SSAFY GitLab |
| API 관리 | Apidog, OpenAPI, Swagger UI |
| 데이터베이스 설계 | ERDCloud |
| 개발 상태 | 설계 및 개발 진행 중 |

---

## 2. 프로젝트 기획 배경

### 2.1 기존 여행 서비스의 문제점

- 여행 계획을 수립하기 위해 여러 플랫폼에서 관광지, 날씨, 이동 경로 등의 정보를 개별적으로 검색해야 합니다.
- 여행 중 날씨 변화나 예상하지 못한 상황이 발생하면 사용자가 직접 일정을 수정해야 합니다.
- 생성형 AI가 추천하는 관광지 및 여행 정보의 정확성을 검증하기 어렵습니다.
- 여행 이후 사진과 방문 기록이 여러 플랫폼에 분산되어 체계적으로 관리하기 어렵습니다.
- 단순한 방문 기록을 넘어 여행 경험을 지속적으로 축적하고 시각화할 수 있는 서비스가 부족합니다.

### 2.2 해결 방안

| 기존 문제 | 해결 방안 |
|---|---|
| 분산된 여행 정보 | 공공 관광 데이터 기반 통합 관광지 검색 |
| 복잡한 여행 일정 수립 | AI 기반 사용자 맞춤형 여행 일정 생성 |
| 여행 중 예상하지 못한 상황 | AI 능동형 일정 변경 제안 |
| AI 추천 정보의 신뢰성 부족 | 외부 API 및 데이터베이스 기반 Tool Calling |
| 단순한 여행 기록 | GPS 방문 인증 기반 여행 일기 |
| 여행 기록의 낮은 지속성 | 관광지별 오브젝트 수집 및 여행섬 꾸미기 |

### 2.3 서비스 목표

1. 사용자 맞춤형 여행 계획 수립 과정의 편의성을 향상합니다.
2. 실제 관광 데이터에 근거한 신뢰성 있는 AI 여행 정보를 제공합니다.
3. 여행 중 발생하는 외부 환경 변화에 유연하게 대응할 수 있도록 지원합니다.
4. 실제 방문 경험을 기반으로 여행 기록을 축적합니다.
5. 게임화 요소를 통해 여행 기록의 재미와 지속성을 높입니다.

---

## 3. 핵심 서비스 기능

### 3.1 회원 및 인증 관리

- 회원가입, 로그인, 로그아웃
- 회원 정보 조회 및 수정
- 회원 탈퇴
- 비밀번호 찾기 및 재설정
- 사용자 여행 취향 설정
- JWT 기반 인증 및 인가
- Redis 기반 Refresh Token 관리
- 회원가입 시 개인 여행섬 자동 생성

### 3.2 관광지 검색 및 탐색

- 공공 관광 데이터 기반 관광지 정보 제공
- 지역별 관광지 검색
- 관광지 유형별 검색
- 관광지 이름 및 주소 검색
- 관광지 상세 정보 조회
- 지도 기반 관광지 위치 확인
- 사용자 위치 기반 주변 관광지 검색
- 관심 관광지 북마크

### 3.3 여행 일정 관리

- 여행 계획 생성, 조회, 수정, 삭제
- 여행 날짜별 세부 일정 관리
- 관광지 일정 추가 및 삭제
- 드래그 앤 드롭 기반 방문 순서 변경
- 지도 기반 여행 경로 시각화
- 예상 이동 거리 및 소요 시간 조회
- 여행 예산 및 지출 관리
- 여행 일정 공유
- 여행 일정 최적화

### 3.4 AI 능동형 여행 플래너

사용자의 여행 조건과 실제 관광 데이터를 활용하여 개인 맞춤형 여행 일정을 생성합니다.

**AI 여행 일정 생성**

- 여행 지역, 기간, 인원, 예산, 교통수단 입력
- 사용자 여행 취향 분석
- 관광지 및 음식점 추천
- 날짜별 여행 일정 생성
- 관광지 추천 근거 제공
- 사용자 승인 후 여행 계획 저장

**능동형 일정 변경 제안**

- 여행 일정에 대한 외부 환경 정보 확인
- 날씨 변화 및 일정 영향 분석
- 실외 관광지 방문이 어려운 경우 대체 관광지 추천
- 기존 일정과 변경 제안 일정 비교
- 사용자 알림 제공
- 사용자 승인 후 변경 일정 반영

AI가 생성한 결과는 즉시 데이터베이스에 반영하지 않습니다. 서버에서 데이터의 유효성을 검증하고, 사용자가 승인한 경우에만 실제 여행 일정에 반영합니다.

### 3.5 GPS 기반 방문 인증

- 브라우저 Geolocation API를 활용한 현재 위치 확인
- 사용자 위치와 관광지 좌표 간 거리 계산
- 위치 정확도 및 인증 조건 검증
- 관광지 방문 인증 이력 저장
- 여행 일정의 방문 상태 갱신
- 최초 방문 여부 확인
- 최초 방문 시 관광지별 오브젝트 보상 지급

방문 인증과 보상 지급은 하나의 트랜잭션으로 처리하여 데이터 정합성을 유지합니다.

### 3.6 나만의 여행섬

실제 여행 경험을 기반으로 획득한 오브젝트를 배치하여 나만의 여행섬을 꾸밀 수 있습니다.

- 회원별 개인 여행섬 제공
- 관광지 방문을 통한 오브젝트 획득
- 보유 오브젝트 인벤토리 조회
- 오브젝트 배치, 이동, 회전, 회수
- 오브젝트 배치 영역 및 충돌 검증
- 전체 배치 정보 일괄 저장
- 여행섬 이름 및 공개 범위 설정
- 오브젝트별 연결된 여행 기록 조회
- 공개 여행섬 탐색

여행섬은 Vue.js와 Konva.js를 활용한 2.5D 아이소메트릭 형태로 구현하는 것을 목표로 합니다.

| 방문 지역 | 획득 가능한 오브젝트 예시 |
|---|---|
| 부산 | 광안대교, 해운대 |
| 서울 | 남산서울타워, 경복궁 |
| 제주 | 돌하르방, 한라산 |
| 경주 | 첨성대, 불국사 |
| 전주 | 한옥, 전통 가옥 |
| 강릉 | 해변, 바다 카페 |

### 3.7 여행 기록 및 일기

- GPS 방문 인증 기반 여행 일기 작성
- 여행 사진 등록
- 여행 기록 조회, 수정, 삭제
- 방문 관광지별 여행 기록 관리
- 지도 기반 여행 기록 조회
- AI 기반 여행 일기 초안 생성
- 여행섬 오브젝트와 여행 기록 연동
- 여행 기록 공개 범위 설정

### 3.8 커뮤니티

- 여행 후기 게시판
- 여행 코스 공유
- 여행 Q&A
- 핫플레이스 등록 및 조회
- 게시글 및 댓글 관리
- 게시글 좋아요
- 여행섬 공유
- 공지사항 조회

---

## 4. 서비스 이용 흐름

### 여행 전

1. 회원가입 및 여행 취향 설정
2. 관광지 검색 및 탐색
3. AI 맞춤형 여행 일정 생성
4. 추천 일정 검토 및 승인
5. 여행 계획 저장

### 여행 중

1. 여행 일정 확인
2. 날씨 및 외부 환경 변화 감지
3. AI 대체 일정 제안
4. 사용자 승인 후 일정 변경
5. 관광지 GPS 방문 인증
6. 최초 방문 보상 획득

### 여행 후

1. 방문 관광지별 여행 일기 작성
2. 여행 사진 등록
3. 획득한 오브젝트 확인
4. 나만의 여행섬 꾸미기
5. 오브젝트를 통한 여행 추억 확인
6. 여행 기록 및 여행섬 공유

---

## 5. 기술 스택

### 5.1 Frontend

| 기술 | 사용 목적 |
|---|---|
| Vue.js 3 | SPA 기반 사용자 인터페이스 구현 |
| Vite | 프론트엔드 개발 및 빌드 환경 |
| Vue Router | 페이지 라우팅 및 접근 제어 |
| Pinia | 전역 상태 관리 |
| Axios | REST API 통신 |
| Konva.js | Canvas 기반 여행섬 오브젝트 배치 |
| JavaScript | 프론트엔드 로직 구현 |
| HTML5 / CSS3 | 화면 구성 및 반응형 디자인 |
| Kakao Maps API | 지도 및 관광지 위치 시각화 |
| Geolocation API | 사용자 현재 위치 확인 |

### 5.2 Backend

| 기술 | 사용 목적 |
|---|---|
| Java | 백엔드 애플리케이션 개발 |
| Spring Boot | 서버 애플리케이션 구성 |
| Spring MVC | REST API 및 요청 처리 |
| Spring Security | 인증 및 인가 |
| JWT | 토큰 기반 사용자 인증 |
| MyBatis | 데이터베이스 접근 및 SQL 매핑 |
| Spring AI | 생성형 AI 및 Tool Calling 연동 |
| Spring Scheduler | 주기적인 여행 환경 정보 확인 |
| Jakarta Validation | 요청 데이터 유효성 검증 |
| Lombok | 반복적인 Java 코드 감소 |
| Gradle | 프로젝트 빌드 및 의존성 관리 |
| JUnit 5 | 단위 및 통합 테스트 |
| Mockito | 단위 테스트 의존성 모킹 |
| Springdoc OpenAPI | API 문서화 및 Swagger UI 제공 |

### 5.3 Database

| 기술 | 사용 목적 |
|---|---|
| MySQL 8.x | 회원, 관광지, 일정, 방문 기록 등 영구 데이터 관리 |
| Redis | Refresh Token 및 단기 인증 데이터 관리 |

### 5.4 AI 및 외부 API

| 기술 | 사용 목적 |
|---|---|
| OpenAI API | 사용자 맞춤형 여행 일정 및 여행 기록 생성 |
| Spring AI Tool Calling | 실제 데이터 기반 AI 응답 생성 |
| 한국관광공사 TourAPI | 관광지 및 지역 관광 정보 수집 |
| Kakao Maps API | 지도 및 위치 정보 제공 |
| 날씨 API | 날씨 조회 및 일정 변경 제안 |
| 경로 탐색 API | 이동 거리 및 소요 시간 계산 |

### 5.5 Infrastructure & Collaboration

| 기술 | 사용 목적 |
|---|---|
| Git / GitLab | 형상 관리 및 팀 협업 |
| GitLab CI/CD | 빌드 및 테스트 자동화 |
| Docker | 실행 환경 표준화 |
| Docker Compose | 개발 환경 통합 관리 |
| Nginx | 정적 리소스 제공 및 Reverse Proxy |
| Apidog | API 설계, 문서화 및 테스트 |
| Swagger UI | 실제 백엔드 API 검증 |
| ERDCloud | 데이터베이스 모델링 |
| Figma | UI/UX 설계 |
| Google Sheets / Docs | 요구사항 및 개발 일정 관리 |

※ 세부 라이브러리 버전과 배포 구성은 실제 개발 환경에 맞추어 확정합니다.

---

## 6. 시스템 아키텍처

### 6.1 전체 시스템 구조

```mermaid
flowchart TD
    USER["사용자 / PC · Mobile Web"]

    USER --> NGINX["Nginx"]
    NGINX --> FE["Vue.js SPA"]
    FE -->|REST API / JWT| BE["Spring Boot"]

    subgraph Backend["Backend Application"]
        BE --> AUTH["인증 및 회원 관리"]
        BE --> ATT["관광지 관리"]
        BE --> PLAN["여행 일정 관리"]
        BE --> AI["AI 여행 플래너"]
        BE --> VISIT["방문 인증 및 보상"]
        BE --> ISLAND["여행섬 관리"]
        BE --> RECORD["여행 기록"]
        BE --> COMMUNITY["커뮤니티"]
    end

    AUTH --> REDIS[("Redis")]
    BE --> MYSQL[("MySQL")]

    AI --> LLM["OpenAI API"]
    AI --> TOOLS["Spring AI Tools"]
    TOOLS --> MYSQL
    TOOLS --> WEATHER["날씨 API"]
    TOOLS --> ROUTE["경로 탐색 API"]

    ATT --> TOUR["한국관광공사 TourAPI"]
    FE --> MAP["Kakao Maps API"]
```

### 6.2 백엔드 아키텍처

백엔드는 Modular Monolith 구조를 기반으로 구성하며, 각 기능을 도메인 단위로 분리합니다.

각 도메인 내부에서는 Layered Architecture를 적용하여 요청 처리, 비즈니스 로직, 데이터 접근의 책임을 분리합니다.

```mermaid
flowchart TD
    CLIENT["Vue.js Client"]
    SECURITY["Spring Security / JWT Filter"]
    CONTROLLER["Controller"]
    SERVICE["Service"]
    MAPPER["MyBatis Mapper"]
    XML["Mapper XML"]
    DB[("MySQL")]

    CLIENT --> SECURITY
    SECURITY --> CONTROLLER
    CONTROLLER --> SERVICE
    SERVICE --> MAPPER
    MAPPER --> XML
    XML --> DB

    SERVICE --> REDIS[("Redis")]
    SERVICE --> INTEGRATION["External API Integration"]
```

| 계층 | 책임 |
|---|---|
| Controller | HTTP 요청 및 응답 처리 |
| Service | 비즈니스 로직 및 트랜잭션 관리 |
| Mapper | 데이터베이스 접근 |
| DTO | 요청 및 응답 데이터 전달 |
| Model | 도메인 데이터 표현 |
| Validator | 비즈니스 조건 및 데이터 검증 |
| Integration | 외부 API 연동 |
| Global | 공통 설정, 보안, 예외 처리 |

### 6.3 프론트엔드 아키텍처

```mermaid
flowchart TD
    USER["User"]
    ROUTER["Vue Router"]
    VIEW["Views"]
    COMPONENT["Components"]
    STORE["Pinia Store"]
    COMPOSABLE["Composables"]
    API["API Modules"]
    AXIOS["Axios Instance"]
    SERVER["Spring Boot API"]

    USER --> ROUTER
    ROUTER --> VIEW
    VIEW --> COMPONENT
    VIEW --> STORE
    COMPONENT --> COMPOSABLE
    STORE --> API
    COMPOSABLE --> API
    API --> AXIOS
    AXIOS --> SERVER
```

화면, 상태 관리, API 통신, 재사용 가능한 로직을 분리하여 유지보수성과 확장성을 확보합니다.

---

## 7. 핵심 기술 설계

### 7.1 AI 여행 일정 생성 및 변경

```mermaid
sequenceDiagram
    actor User as 사용자
    participant Vue as Vue.js
    participant Server as Spring Boot
    participant AI as Spring AI
    participant Tool as AI Tools
    participant DB as MySQL

    User->>Vue: 여행 조건 입력
    Vue->>Server: AI 일정 생성 요청
    Server->>AI: 사용자 조건 전달
    AI->>Tool: 관광지 및 외부 정보 조회
    Tool->>DB: 실제 관광 데이터 조회
    DB-->>Tool: 관광 데이터 반환
    Tool-->>AI: 조회 결과 반환
    AI-->>Server: 추천 일정 생성
    Server->>Server: 일정 유효성 검증
    Server->>DB: 변경 제안 저장
    Server-->>Vue: 추천 일정 반환
    Vue-->>User: 일정 검토 화면 제공
    User->>Vue: 일정 승인
    Vue->>Server: 승인 요청
    Server->>DB: 버전 검증 및 일정 반영
    Server-->>Vue: 저장 결과 반환
```

**설계 원칙**

- AI는 실제 관광 데이터 및 외부 API 조회 결과를 기반으로 응답합니다.
- 존재하지 않는 관광지 ID 또는 잘못된 일정은 서버에서 검증합니다.
- AI는 실제 여행 일정을 직접 수정하지 않습니다.
- 사용자 승인 이후에만 여행 일정을 생성하거나 변경합니다.
- 일정 버전 검증을 통해 오래된 AI 제안이 최신 일정을 덮어쓰는 것을 방지합니다.

### 7.2 GPS 방문 인증 및 보상 지급

```mermaid
flowchart TD
    A["사용자 위치 정보 수집"]
    B["방문 인증 요청"]
    C["관광지 좌표 조회"]
    D["Haversine 거리 계산"]
    E{"인증 조건 충족?"}
    F["방문 인증 실패"]
    G["방문 기록 저장"]
    H{"최초 방문?"}
    I["오브젝트 보상 지급"]
    J["보상 지급 이력 저장"]
    K["방문 인증 완료"]

    A --> B --> C --> D --> E
    E -->|아니오| F
    E -->|예| G --> H
    H -->|예| I --> J --> K
    H -->|아니오| K
```

사용자 위치와 관광지 위치 사이의 거리는 Haversine 공식을 활용하여 계산합니다.

최초 방문 여부 확인, 방문 기록 저장, 오브젝트 지급, 보상 이력 저장을 트랜잭션으로 관리합니다.

중복 요청 및 동시 요청에 따른 보상 중복 지급을 방지하기 위해 데이터베이스 제약조건과 서버 검증 로직을 함께 적용합니다.

### 7.3 여행섬 오브젝트 관리

여행섬은 오브젝트의 종류와 실제 회원이 획득한 오브젝트를 분리하여 관리합니다.

| 테이블 | 역할 |
|---|---|
| island_objects | 오브젝트 기본 정보 |
| member_objects | 회원이 획득한 개별 오브젝트 |
| attraction_rewards | 관광지별 보상 지급 규칙 |
| reward_histories | 보상 지급 이력 |
| islands | 회원별 여행섬 정보 |
| island_placements | 여행섬 내 오브젝트 배치 정보 |

오브젝트의 좌표, 회전 방향, 크기 및 소유권을 검증하고, 전체 배치 정보를 하나의 트랜잭션으로 저장합니다.

여행섬의 버전 정보를 활용하여 여러 요청이 동시에 발생했을 때 데이터가 유실되는 것을 방지합니다.

### 7.4 JWT 및 Redis 인증 구조

- Access Token을 활용한 REST API 인증
- Refresh Token의 Redis 기반 관리
- Refresh Token의 만료 시간 관리
- HttpOnly Cookie 기반 Refresh Token 전달
- 로그아웃 시 Refresh Token 무효화
- 사용자 및 관리자 권한 분리
- 리소스 소유권 검증

Refresh Token은 MySQL에 영구 저장하지 않으며, Redis를 활용하여 만료 및 인증 세션을 관리합니다.

---

## 8. 데이터베이스 설계

### 8.1 데이터베이스 구성

- Database: MySQL 8.x
- Database Name: myrealssafy
- Character Set: utf8mb4
- Storage Engine: InnoDB
- 총 테이블 수: 33개

### 8.2 도메인별 테이블 구성

| 도메인 | 테이블 |
|---|---|
| 회원 | members, social_accounts, member_preferences |
| 관광지 | regions, attraction_types, attractions, attraction_images, bookmarks |
| 여행 일정 | travel_plans, travel_days, travel_plan_items, travel_expenses |
| AI | ai_conversations, ai_messages, ai_plan_suggestions |
| 방문 인증 | visit_records |
| 오브젝트 및 보상 | island_objects, member_objects, attraction_rewards, reward_histories |
| 여행섬 | islands, island_placements, island_likes |
| 여행 기록 | travel_records, travel_photos, hot_places |
| 커뮤니티 | posts, comments, post_likes, post_attachments |
| 시스템 | notices, notifications, tourism_news |

### 8.3 데이터베이스 설계 원칙

- 도메인별 책임에 따른 테이블 분리
- PK, FK, UNIQUE 제약조건을 활용한 데이터 무결성 확보
- 회원별 여행섬 중복 생성 방지
- 관광지별 최초 방문 보상 중복 지급 방지
- 개별 오브젝트 소유권 및 배치 상태 관리
- 방문 인증과 여행 기록 간의 참조 관계 유지
- 여행 일정 및 여행섬 버전 관리
- 주요 검색 및 조회 조건에 대한 인덱스 적용
- 인증용 단기 데이터와 영구 데이터 분리

### 8.4 ERD

- ERDCloud: https://www.erdcloud.com/d/tnPTE9tffCLwEqNvG
- MySQL Schema: `docs/database/schema.sql`
- 테이블 명세서: `docs/database/DATABASE.md`

---

## 9. API 설계

### 9.1 API 기본 정책

| 항목 | 규칙 |
|---|---|
| API 스타일 | REST API |
| API Version | v1 |
| Base Path | /api/v1 |
| 데이터 형식 | JSON |
| 인코딩 | UTF-8 |
| 인증 | JWT Bearer Token |
| JSON 필드 | camelCase |
| URL | kebab-case |
| API 명세 규격 | OpenAPI 3.0.3 |
| API 관리 도구 | Apidog |
| API 테스트 | Apidog, Swagger UI |

### 9.2 주요 API 도메인

| 도메인 | 주요 경로 |
|---|---|
| Auth | /api/v1/auth |
| Member | /api/v1/members |
| Attraction | /api/v1/attractions |
| Travel Plan | /api/v1/plans |
| AI Planner | /api/v1/ai |
| Visit | /api/v1/visits |
| Reward | /api/v1/members/me/rewards |
| Inventory | /api/v1/members/me/objects |
| Island | /api/v1/islands |
| Travel Record | /api/v1/records |
| Hot Place | /api/v1/hot-places |
| Community | /api/v1/posts |
| Notice | /api/v1/notices |
| Notification | /api/v1/notifications |
| Admin | /api/v1/admin |

### 9.3 공통 응답 형식

**성공 응답**

```json
{
  "success": true,
  "message": "요청이 성공적으로 처리되었습니다.",
  "data": {}
}
```

**실패 응답**

```json
{
  "success": false,
  "code": "INVALID_REQUEST",
  "message": "잘못된 요청입니다.",
  "data": null
}
```

### 9.4 API 문서

- OpenAPI 명세: `docs/api/openapi.yaml`
- API 목록: `docs/api/API_LIST.md`
- 오류 코드 명세: `docs/api/ERROR_CODES.md`
- Apidog: 팀 프로젝트 API 명세 참조
- Swagger UI: `http://localhost:8080/swagger-ui/index.html`

API 구현 시 OpenAPI 명세를 기준으로 Request, Response, HTTP Status 및 인증 정책을 일치시킵니다.

---

## 10. 핵심 비즈니스 정책

| ID | 정책 |
|---|---|
| BR-001 | 회원당 여행섬은 1개만 생성합니다. |
| BR-002 | 관광지 최초 방문 시에만 보상을 지급합니다. |
| BR-003 | AI 일정 변경은 사용자 승인 이후 반영합니다. |
| BR-004 | 여행 일기는 GPS 방문 인증을 기반으로 작성합니다. |
| BR-005 | 회원이 획득한 오브젝트는 개별 ID로 관리합니다. |
| BR-006 | 여행섬의 기본 공개 범위는 비공개입니다. |
| BR-007 | 여행섬 배치 정보는 전체 배치를 일괄 저장합니다. |
| BR-008 | Refresh Token은 Redis에 저장합니다. |

세부 비즈니스 정책은 `docs/BUSINESS_RULES.md`를 참조합니다.

---

## 11. 프로젝트 디렉터리 구조

```text
myrealssafy/
├── README.md
├── AGENTS.md
├── .gitignore
├── .env.example
├── .editorconfig
├── docker-compose.yml
├── .gitlab-ci.yml
│
├── back/
│   ├── AGENTS.md
│   ├── build.gradle
│   ├── settings.gradle
│   ├── gradlew
│   ├── gradlew.bat
│   ├── Dockerfile
│   └── src/
│       ├── main/
│       │   ├── java/
│       │   │   └── com/ssafy/myrealssafy/
│       │   │       ├── global/
│       │   │       ├── domain/
│       │   │       └── integration/
│       │   └── resources/
│       │       ├── application.yml
│       │       ├── application-local.yml
│       │       ├── application-dev.yml
│       │       ├── application-prod.yml
│       │       ├── mapper/
│       │       └── prompts/
│       └── test/
│
├── front/
│   ├── AGENTS.md
│   ├── package.json
│   ├── vite.config.js
│   ├── .env.example
│   ├── Dockerfile
│   ├── public/
│   └── src/
│       ├── api/
│       ├── assets/
│       ├── components/
│       ├── composables/
│       ├── constants/
│       ├── layouts/
│       ├── router/
│       ├── stores/
│       ├── utils/
│       ├── views/
│       ├── App.vue
│       └── main.js
│
├── docs/
│   ├── PROJECT_OVERVIEW.md
│   ├── REQUIREMENTS.md
│   ├── FUNCTIONAL_SPEC.md
│   ├── BUSINESS_RULES.md
│   ├── ARCHITECTURE.md
│   ├── CONVENTIONS.md
│   ├── GIT_CONVENTIONS.md
│   ├── SECURITY.md
│   ├── TEST_CASES.md
│   ├── DECISIONS.md
│   ├── api/
│   │   ├── openapi.yaml
│   │   ├── API_LIST.md
│   │   └── ERROR_CODES.md
│   ├── database/
│   │   ├── ERD.png
│   │   ├── DATABASE.md
│   │   ├── schema.sql
│   │   └── seed.sql
│   └── redis/
│       └── KEY_SPEC.md
│
└── infra/
    └── nginx/
        └── nginx.conf
```

위 구조는 목표 프로젝트 구조이며, 실제 구현 진행 상황에 따라 필요한 파일을 추가합니다.

---

## 12. 개발 환경 설정 및 실행 방법

### 12.1 사전 설치 프로그램

| 프로그램 | 권장 환경 |
|---|---|
| Java | JDK 17 이상 |
| Node.js | Vite와 호환되는 LTS 버전 |
| MySQL | 8.0.16 이상 |
| Redis | 프로젝트 설정과 호환되는 버전 |
| Git | 최신 안정 버전 |
| Docker | 선택 사항 |
| Docker Compose | 선택 사항 |

### 12.2 프로젝트 다운로드

```bash
git clone <GITLAB_REPOSITORY_URL>
cd myrealssafy
```

### 12.3 환경변수 설정

프로젝트에서 제공하는 `.env.example`을 참고하여 로컬 환경변수를 설정합니다.

**Backend 환경변수 예시**

```env
DB_HOST=localhost
DB_PORT=3306
DB_NAME=myrealssafy
DB_USERNAME=root
DB_PASSWORD=

REDIS_HOST=localhost
REDIS_PORT=6379
REDIS_PASSWORD=

JWT_SECRET=

OPENAI_API_KEY=
TOUR_API_KEY=
WEATHER_API_KEY=
KAKAO_REST_API_KEY=

FRONTEND_URL=http://localhost:5173
```

**Frontend 환경변수 예시**

```env
VITE_API_BASE_URL=http://localhost:8080/api/v1
VITE_KAKAO_MAP_KEY=
```

환경변수의 실제 이름은 `application.yml`, `vite.config.js` 및 `.env.example`과 일치시킵니다.

실제 API Key, 데이터베이스 비밀번호 및 JWT Secret은 Git 저장소에 등록하지 않습니다.

또한 `VITE_` 접두사가 붙은 환경변수는 브라우저에 노출될 수 있으므로 서버 전용 비밀키를 등록하지 않습니다.

### 12.4 MySQL 설정

`docs/database/schema.sql`을 실행하여 데이터베이스 및 테이블을 생성합니다.

```bash
mysql -u root -p < docs/database/schema.sql
```

초기 데이터 파일이 준비된 경우 다음 명령어를 실행합니다.

```bash
mysql -u root -p myrealssafy < docs/database/seed.sql
```

### 12.5 Redis 실행

Docker Compose 설정이 준비된 경우 다음 명령어로 개발용 인프라를 실행합니다.

```bash
docker compose up -d
```

Redis 연결 확인:

```bash
redis-cli ping
```

정상 연결 시 다음 결과가 반환됩니다.

```text
PONG
```

### 12.6 Backend 실행

```bash
cd back
```

macOS / Linux:

```bash
./gradlew bootRun --args='--spring.profiles.active=local'
```

Windows:

```bash
gradlew.bat bootRun --args="--spring.profiles.active=local"
```

### 12.7 Frontend 실행

```bash
cd front
npm install
npm run dev
```

### 12.8 서비스 접속

| 서비스 | 주소 |
|---|---|
| Frontend | http://localhost:5173 |
| Backend | http://localhost:8080 |
| Swagger UI | http://localhost:8080/swagger-ui/index.html |
| OpenAPI JSON | http://localhost:8080/v3/api-docs |

실행 명령어 및 접속 주소는 초기 개발 환경의 목표 설정이며, 실제 설정 파일과 구현 상태에 따라 변경될 수 있습니다.

---

## 13. Git 협업 규칙

### 13.1 브랜치 전략

| 브랜치 | 역할 |
|---|---|
| main | 최종 배포 및 안정 버전 관리 |
| develop | 개발 기능 통합 |
| feature/* | 신규 기능 개발 |
| fix/* | 오류 수정 |
| refactor/* | 코드 리팩터링 |
| docs/* | 문서 작성 및 수정 |

### 13.2 브랜치 생성 예시

```bash
git checkout develop
git pull origin develop
git checkout -b feature/visit-authentication
```

### 13.3 커밋 메시지 규칙

```text
feat: GPS 방문 인증 기능 구현
fix: 보상 중복 지급 오류 수정
refactor: 여행 일정 서비스 로직 분리
docs: API 명세서 작성
test: 여행섬 배치 검증 테스트 추가
chore: Redis 개발 환경 설정
style: 프론트엔드 코드 포맷 수정
```

### 13.4 협업 원칙

- 기능별 브랜치를 생성하여 개발합니다.
- main 및 develop 브랜치에 직접 Push하는 것을 지양합니다.
- 기능 구현 후 Merge Request를 생성합니다.
- 팀원의 코드 리뷰 이후 병합합니다.
- API 및 데이터베이스 변경 시 관련 설계 문서를 함께 수정합니다.
- 비밀키 및 개인정보를 Git 저장소에 등록하지 않습니다.

---

## 14. AI 기반 개발 가이드

본 프로젝트는 생성형 AI 및 AI 코딩 에이전트를 개발 보조 도구로 활용합니다.

AI를 활용하더라도 프로젝트의 아키텍처, API 계약, 데이터베이스 구조 및 비즈니스 정책을 일관되게 유지해야 합니다.

### 14.1 AI 개발 지침 파일

| 파일 | 역할 |
|---|---|
| AGENTS.md | 프로젝트 공통 AI 개발 지침 |
| back/AGENTS.md | 백엔드 전용 개발 지침 |
| front/AGENTS.md | 프론트엔드 전용 개발 지침 |
| docs/BUSINESS_RULES.md | 비즈니스 정책 |
| docs/CONVENTIONS.md | 공통 코드 작성 규칙 |
| docs/api/openapi.yaml | API 구현 계약 |
| docs/database/schema.sql | 데이터베이스 구조 기준 |

### 14.2 AI 활용 원칙

1. 작업 전 관련 AGENTS.md 및 설계 문서를 확인합니다.
2. 기존 API 명세와 데이터베이스 구조를 준수합니다.
3. 확정되지 않은 비즈니스 정책을 임의로 결정하지 않습니다.
4. 요청받은 기능의 범위를 벗어나는 코드 변경을 최소화합니다.
5. 예외 처리, 인증 및 인가, 데이터 검증을 생략하지 않습니다.
6. 새로운 라이브러리 및 기술 도입 시 팀원과 협의합니다.
7. 구현 이후 실제 테스트를 수행하고 결과를 확인합니다.
8. 실행하지 않은 테스트를 성공했다고 보고하지 않습니다.
9. API Key 및 개인정보를 외부에 노출하지 않습니다.

AI가 생성한 코드는 개발자가 직접 검토하고 검증한 이후 프로젝트에 반영합니다.

---

## 15. 테스트 전략

### 15.1 Backend 테스트

- JUnit 기반 단위 테스트
- Mockito 기반 Service 테스트
- MyBatis Mapper 테스트
- REST API 통합 테스트
- 인증 및 인가 테스트
- 트랜잭션 롤백 테스트
- 데이터베이스 제약조건 테스트

### 15.2 Frontend 테스트

- 사용자 입력 유효성 검증
- 페이지 라우팅 및 접근 제어 검증
- API 요청 및 응답 처리 검증
- 로딩 및 오류 상태 검증
- 반응형 화면 검증
- 여행섬 오브젝트 배치 및 충돌 검증

### 15.3 핵심 테스트 시나리오

| ID | 테스트 내용 |
|---|---|
| TC-001 | 회원가입 시 여행섬이 정상적으로 생성되는지 확인 |
| TC-002 | 동일 회원의 여행섬 중복 생성 방지 |
| TC-003 | JWT 만료 및 Refresh Token 재발급 확인 |
| TC-004 | 관광지 검색 및 상세 조회 확인 |
| TC-005 | AI 일정 생성 결과 유효성 검증 |
| TC-006 | 사용자 승인 전 AI 일정 변경 방지 |
| TC-007 | 오래된 일정 변경 제안 승인 방지 |
| TC-008 | GPS 인증 조건 미충족 시 방문 인증 거부 |
| TC-009 | 최초 방문 시 오브젝트 정상 지급 |
| TC-010 | 동일 관광지 재방문 시 중복 보상 방지 |
| TC-011 | 보상 지급 실패 시 트랜잭션 롤백 |
| TC-012 | 타인 소유 오브젝트 배치 방지 |
| TC-013 | 오브젝트 겹침 및 배치 범위 초과 방지 |
| TC-014 | 여행섬 전체 배치 저장 및 복원 |
| TC-015 | 비공개 여행섬 접근 방지 |
| TC-016 | 방문 인증 없이 여행 일기 작성 방지 |
| TC-017 | 동시 저장 요청 시 버전 충돌 처리 |
| TC-018 | 외부 API 장애 발생 시 예외 처리 |

---

## 16. 보안 및 데이터 관리

- 비밀번호 단방향 암호화
- JWT 기반 사용자 인증
- Redis 기반 Refresh Token 관리
- 사용자 및 관리자 권한 분리
- 리소스 소유권 검증
- SQL Injection 방지를 위한 MyBatis 파라미터 바인딩
- 요청 데이터 유효성 검증
- API Key 환경변수 관리
- 개인정보 및 인증 토큰 로그 출력 방지
- GPS 위치 정보 수집에 대한 사용자 동의
- 여행 기록 및 여행섬 공개 범위 검증
- 외부 API 호출 실패 및 타임아웃 처리
- 운영 환경 HTTPS 적용

---

## 17. 개발 일정

| 기간 | 주요 작업 |
|---|---|
| 11.30 ~ 12.04 | 프로젝트 기획, 요구사항 분석, ERD 및 API 설계 |
| 12.07 ~ 12.11 | 개발 환경 구성, 회원, 관광지, 여행 일정, AI 기본 기능 |
| 12.14 ~ 12.17 | AI 능동형 플래너, GPS 인증, 보상, 여행섬, 여행 기록 |
| 12.18 | 핵심 기능 동결 및 통합 테스트 |
| 12.21 | 오류 수정 및 배포 준비 |
| 12.22 | 최종 검증, 발표 자료 및 시연 준비 |
| 12.23 | 최종 제출 및 발표 |

---

## 18. 개발 진행 현황

- [x] 프로젝트 주제 선정
- [x] 핵심 서비스 기능 기획
- [x] 주요 비즈니스 정책 확정
- [x] 데이터베이스 ERD 초안 설계
- [x] 테이블 명세서 작성
- [x] OpenAPI 기반 API 설계 초안 작성
- [ ] 최종 요구사항 명세 확정
- [ ] API 및 ERD 정합성 검증
- [ ] 프론트엔드 UI/UX 최종 설계
- [ ] 개발 환경 구성
- [ ] 회원 및 인증 기능 구현
- [ ] 관광지 검색 기능 구현
- [ ] 여행 일정 관리 기능 구현
- [ ] AI 여행 플래너 구현
- [ ] GPS 방문 인증 기능 구현
- [ ] 오브젝트 보상 기능 구현
- [ ] 여행섬 꾸미기 기능 구현
- [ ] 여행 기록 및 커뮤니티 구현
- [ ] 통합 테스트
- [ ] 서비스 배포
- [ ] 최종 발표

---

## 19. 팀원 및 역할

| 팀원 | 담당 역할 | 주요 담당 기능 |
|---|---|---|
| 팀원 1 | 협의 후 작성 | 협의 후 작성 |
| 팀원 2 | 협의 후 작성 | 협의 후 작성 |

---

## 20. 프로젝트 관련 문서

| 문서 | 경로 |
|---|---|
| AI 공통 개발 지침 | [AGENTS.md](./AGENTS.md) |
| 백엔드 개발 지침 | [Backend AGENTS.md](./back/AGENTS.md) |
| 프론트엔드 개발 지침 | [Frontend AGENTS.md](./front/AGENTS.md) |
| 요구사항 명세서 | [REQUIREMENTS.md](./docs/REQUIREMENTS.md) |
| 기능 명세서 | [FUNCTIONAL_SPEC.md](./docs/FUNCTIONAL_SPEC.md) |
| 비즈니스 정책 | [BUSINESS_RULES.md](./docs/BUSINESS_RULES.md) |
| 시스템 아키텍처 | [ARCHITECTURE.md](./docs/ARCHITECTURE.md) |
| 개발 컨벤션 | [CONVENTIONS.md](./docs/CONVENTIONS.md) |
| API 명세서 | [openapi.yaml](./docs/api/openapi.yaml) |
| API 목록 | [API_LIST.md](./docs/api/API_LIST.md) |
| 오류 코드 명세 | [ERROR_CODES.md](./docs/api/ERROR_CODES.md) |
| 데이터베이스 명세 | [DATABASE.md](./docs/database/DATABASE.md) |
| MySQL Schema | [schema.sql](./docs/database/schema.sql) |
| Redis Key 명세 | [KEY_SPEC.md](./docs/redis/KEY_SPEC.md) |
| 테스트 명세서 | [TEST_CASES.md](./docs/TEST_CASES.md) |

---

## 21. 기대 효과

마이리얼싸피는 단순히 관광지를 추천하는 서비스를 넘어, AI 기반 여행 계획 수립부터 실제 방문 인증, 여행 기록, 여행섬 꾸미기까지 여행의 전 과정을 연결합니다.

사용자는 개인화된 여행 계획을 제공받고, 여행 중 발생하는 상황 변화에 유연하게 대응하며, 실제 여행 경험을 시각적인 형태로 축적할 수 있습니다.

개발 측면에서는 공공 데이터 활용, 생성형 AI 연동, 위치 기반 서비스, 관계형 데이터베이스 설계, 인증 및 인가, 트랜잭션 관리, 인터랙티브 웹 서비스 구현을 하나의 프로젝트에서 경험하는 것을 목표로 합니다.

---

**My Real SSAFY**

Plan your journey, collect your memories, and build your own world.