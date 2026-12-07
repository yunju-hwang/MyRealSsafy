# MyRealSsafy 시스템 아키텍처 설계서 v1.1

## 1. 문서 정보

| 항목 | 내용 |
|---|---|
| 프로젝트명 | MyRealSsafy |
| 문서명 | 시스템 아키텍처 설계서 |
| 버전 | v1.1 |
| 작성일 | 2026.12.07 |
| 파일명 | architecture-v1.1.md |
| 아키텍처 유형 | Modular Monolith |
| 프론트엔드 | Vue.js 3 |
| 백엔드 | Spring Boot |
| 데이터베이스 | MySQL 8 |
| 인메모리 저장소 | Redis |
| AI 프레임워크 | Spring AI |
| 통신 방식 | REST API |
| 배포 방식 | Docker Compose 기반 배포 |

---

## 2. 아키텍처 설계 목표

- 프론트엔드와 백엔드의 책임 분리
- 기능별 모듈 분리를 통한 유지보수성 확보
- 공통 인증 및 인가 체계 구축
- 여행 계획 및 보상 데이터의 정합성 확보
- 외부 API 장애에 대한 안정적인 대응
- AI 응답의 신뢰성과 근거 확보
- 날씨 변화 기반 능동형 여행 일정 제안
- 여행섬 배치 데이터의 동시성 제어
- 개발 환경과 운영 환경의 설정 분리
- 프로젝트 일정에 적합한 구현 복잡도 유지

---

## 3. 기술 스택

### 3.1 Frontend

| 구분 | 기술 | 사용 목적 |
|---|---|---|
| Framework | Vue.js 3 | SPA 기반 사용자 인터페이스 |
| Language | JavaScript | 프론트엔드 기능 구현 |
| Build Tool | Vite | 개발 서버 및 빌드 |
| Routing | Vue Router | 화면 전환 및 인증 가드 |
| State Management | Pinia | 전역 상태 관리 |
| HTTP Client | Axios | REST API 통신 |
| Canvas | Konva.js | 여행섬 오브젝트 배치 |
| Map | Kakao Maps JavaScript SDK | 관광지 및 여행 경로 표시 |
| Geolocation | Browser Geolocation API | GPS 위치 측정 |
| Styling | CSS | 공통 디자인 시스템 |
| Testing | Vitest | 단위 테스트 |
| Code Quality | ESLint, Prettier | 코드 품질 및 스타일 통일 |

### 3.2 Backend

| 구분 | 기술 | 사용 목적 |
|---|---|---|
| Language | Java 17 | 서버 애플리케이션 구현 |
| Framework | Spring Boot | 서버 실행 및 자동 설정 |
| Web | Spring MVC | REST API 구현 |
| Security | Spring Security | 인증 및 인가 |
| Authentication | JWT | Access Token 인증 |
| Persistence | MyBatis | SQL 기반 데이터 접근 |
| Validation | Jakarta Validation | 요청 데이터 검증 |
| Transaction | Spring Transaction | 데이터 정합성 보장 |
| AI | Spring AI | LLM 및 Tool Calling |
| LLM | OpenAI API | 여행 일정 생성 및 챗봇 |
| Scheduling | Spring Scheduler | 날씨 모니터링 |
| Batch | Spring Batch | 관광지 데이터 대량 수집 후보 |
| Redis Client | Spring Data Redis | 토큰, 예보 및 캐시 관리 |
| Email | Spring Mail | 비밀번호 재설정 |
| API Documentation | Springdoc OpenAPI | Swagger API 문서 |
| Testing | JUnit 5, Mockito | 단위 및 통합 테스트 |
| Build Tool | Gradle | 의존성 및 빌드 관리 |

Spring Boot, Spring AI, Springdoc의 세부 버전은 상호 호환성을 확인한 후 확정한다.

### 3.3 Database 및 Infrastructure

| 구분 | 기술 | 사용 목적 |
|---|---|---|
| RDBMS | MySQL 8 | 영구 데이터 저장 |
| In-memory Store | Redis | 임시 데이터 및 인증 세션 |
| Web Server | Nginx | 정적 파일 제공 및 Reverse Proxy |
| Container | Docker | 실행 환경 표준화 |
| Orchestration | Docker Compose | 서비스 컨테이너 통합 관리 |
| Version Control | Git | 소스코드 버전 관리 |
| Repository | GitHub | 협업 및 코드 관리 |
| API Collaboration | Apidog | API 명세 및 테스트 |
| UI Design | Figma | 화면 설계 및 프로토타입 |
| Database Design | ERDCloud | 데이터베이스 설계 |
| Documentation | Markdown | 설계 문서 관리 |

---

## 4. 전체 시스템 구성도

```mermaid
flowchart TB
    USER["사용자 브라우저"]

    subgraph CLIENT["Frontend"]
        VUE["Vue.js 3"]
        ROUTER["Vue Router"]
        PINIA["Pinia"]
        AXIOS["Axios"]
        KONVA["Konva.js"]
        GPS["Geolocation API"]

        VUE --- ROUTER
        VUE --- PINIA
        VUE --- AXIOS
        VUE --- KONVA
        VUE --- GPS
    end

    NGINX["Nginx / HTTPS"]

    subgraph SERVER["Spring Boot"]
        SECURITY["Spring Security / JWT"]
        CONTROLLER["REST Controller"]
        SERVICE["Domain Service"]
        MAPPER["MyBatis Mapper"]
        AI["Spring AI"]
        SCHEDULER["Spring Scheduler"]
        REDISCLIENT["Redis Service"]
        EXTERNALCLIENT["External API Client"]

        SECURITY --> CONTROLLER
        CONTROLLER --> SERVICE
        SERVICE --> MAPPER
        SERVICE --> AI
        SERVICE --> REDISCLIENT
        SERVICE --> EXTERNALCLIENT
        SCHEDULER --> SERVICE
        AI --> SERVICE
    end

    MYSQL[("MySQL")]
    REDIS[("Redis")]

    TOUR["TourAPI"]
    WEATHER["OpenWeatherMap"]
    MAP["Kakao Maps / Route API"]
    LLM["OpenAI API"]

    USER --> NGINX
    NGINX --> VUE
    AXIOS --> NGINX
    NGINX --> SECURITY

    MAPPER --> MYSQL
    REDISCLIENT --> REDIS

    EXTERNALCLIENT --> TOUR
    EXTERNALCLIENT --> WEATHER
    EXTERNALCLIENT --> MAP
    AI --> LLM
    VUE --> MAP
```

AI Tool은 읽기 전용 서비스 또는 제안 생성 서비스에 접근하며, 승인 없이 실제 여행 계획을 변경하지 않는다.

---

## 5. 아키텍처 패턴

### 5.1 Modular Monolith

MyRealSsafy는 하나의 Spring Boot 애플리케이션 내부에서 기능별 모듈을 분리한다.

각 모듈은 Controller, Service, Mapper, DTO 등의 내부 계층을 가진다.

### 5.2 선택 이유

- 제한된 개발 기간 내 구현 가능
- 단일 애플리케이션 배포 및 관리
- 도메인별 역할 분리
- MySQL 트랜잭션 활용
- 분산 트랜잭션 복잡도 감소
- 기능별 테스트 및 유지보수 용이
- 향후 독립 서비스 분리 가능

### 5.3 계층 구조

```mermaid
flowchart TD
    CLIENT["Vue.js Client"]
    FILTER["Security Filter"]
    CONTROLLER["Controller"]
    SERVICE["Service"]
    MAPPER["MyBatis Mapper"]
    XML["Mapper XML"]
    DB[("MySQL")]

    CLIENT --> FILTER
    FILTER --> CONTROLLER
    CONTROLLER --> SERVICE
    SERVICE --> MAPPER
    MAPPER --> XML
    XML --> DB
```

| 계층 | 책임 |
|---|---|
| Controller | HTTP 요청 및 응답 처리 |
| Service | 비즈니스 로직 및 트랜잭션 |
| Mapper | 데이터베이스 접근 |
| Mapper XML | SQL 정의 |
| DTO | 계층 및 API 간 데이터 전달 |
| Security | 인증 및 인가 |
| External Client | 외부 API 호출 |
| Scheduler | 주기적 백그라운드 작업 |

Controller에서 Mapper를 직접 호출하지 않는다.

외부 API 호출과 핵심 DB 트랜잭션은 가능한 한 분리한다.

---

## 6. 프로젝트 디렉터리 구조

```text
MyRealSsafy/
├── back/
│   ├── src/
│   ├── build.gradle
│   ├── settings.gradle
│   ├── gradlew
│   ├── gradlew.bat
│   └── Dockerfile
│
├── front/
│   ├── src/
│   ├── public/
│   ├── package.json
│   ├── vite.config.js
│   └── Dockerfile
│
├── docs/
│   ├── requirements.md
│   ├── functional-spec.md
│   ├── api/
│   ├── database/
│   ├── architecture/
│   └── revisions/
│
├── infra/
│   ├── nginx/
│   │   └── nginx.conf
│   └── mysql/
│       └── init/
│
├── .github/
│   └── workflows/
│
├── docker-compose.yml
├── .env.example
├── .gitignore
└── README.md
```

하나의 GitHub Repository에서 프론트엔드와 백엔드를 함께 관리하는 Monorepo 구조를 사용한다.

---

## 7. 백엔드 패키지 구조

### 7.1 전체 패키지

```text
back/src/main/java/com/ssafy/myrealssafy/
│
├── MyRealSsafyApplication.java
│
├── global/
│   ├── config/
│   ├── security/
│   ├── exception/
│   ├── response/
│   ├── validation/
│   └── util/
│
├── auth/
├── member/
├── attraction/
├── bookmark/
├── plan/
├── ai/
├── chatbot/
├── weather/
├── visit/
├── reward/
├── inventory/
├── island/
├── record/
├── hotplace/
├── community/
├── notice/
├── notification/
├── admin/
├── external/
├── scheduler/
└── batch/
```

### 7.2 모듈 내부 구조

여행 계획 모듈을 예시로 정의한다.

```text
plan/
├── controller/
│   └── TravelPlanController.java
│
├── service/
│   ├── TravelPlanService.java
│   ├── TravelPlanServiceImpl.java
│   └── RouteOptimizationService.java
│
├── mapper/
│   ├── TravelPlanMapper.java
│   ├── TravelDayMapper.java
│   ├── TravelPlanItemMapper.java
│   └── TravelExpenseMapper.java
│
├── model/
│   ├── TravelPlan.java
│   ├── TravelDay.java
│   ├── TravelPlanItem.java
│   └── TravelExpense.java
│
└── dto/
    ├── request/
    │   ├── PlanCreateRequest.java
    │   ├── PlanUpdateRequest.java
    │   ├── PlanItemRequest.java
    │   └── PlanOrderUpdateRequest.java
    │
    └── response/
        ├── PlanSummaryResponse.java
        ├── PlanDetailResponse.java
        └── PlanVersionResponse.java
```

모든 Service에 반드시 인터페이스를 생성할 필요는 없다.

구현체 교체 가능성 또는 테스트 및 설계상의 필요에 따라 인터페이스를 적용한다.

### 7.3 모듈별 책임

| 모듈 | 주요 책임 |
|---|---|
| auth | 회원가입, 로그인, 토큰 재발급, 비밀번호 재설정 |
| member | 회원정보, 여행 취향, 회원 탈퇴 |
| attraction | 관광지 검색, 상세 조회, 추천 |
| bookmark | 관광지 찜 관리 |
| plan | 여행 일정, 경비, 경로 최적화 |
| ai | AI 공통 대화, 일정 생성, 제안 승인 |
| chatbot | 일반 여행 질의응답 |
| weather | 날씨 조회, 예보 비교, 위험 판단 |
| visit | GPS 방문 인증 |
| reward | 최초 방문 보상 지급 |
| inventory | 보유 오브젝트 및 추억 조회 |
| island | 여행섬 조회 및 전체 배치 저장 |
| record | 여행 일기 및 사진 |
| hotplace | 핫플레이스 관리 |
| community | 게시글, 댓글, Q&A |
| notice | 공지사항 |
| notification | 알림 생성 및 조회 |
| admin | 관리자 기능 |
| external | 외부 API 통신 |
| scheduler | 주기적 작업 실행 |
| batch | 관광지 대량 데이터 수집 |

### 7.4 모듈 의존성 정책

- 다른 모듈의 Mapper를 직접 호출하지 않는다.
- 다른 모듈의 데이터가 필요한 경우 해당 모듈의 Service를 활용한다.
- 모듈 간 순환 참조를 방지한다.
- 여러 모듈을 연결하는 핵심 작업은 별도의 조정 Service에서 처리한다.
- 공통 패키지에 특정 도메인의 비즈니스 로직을 포함하지 않는다.

---

## 8. 공통 모듈 설계

```text
global/
├── config/
│   ├── SecurityConfig.java
│   ├── RedisConfig.java
│   ├── MyBatisConfig.java
│   ├── WebConfig.java
│   ├── OpenApiConfig.java
│   └── AiConfig.java
│
├── security/
│   ├── jwt/
│   │   ├── JwtTokenProvider.java
│   │   └── JwtAuthenticationFilter.java
│   ├── principal/
│   │   └── CustomUserDetails.java
│   ├── CustomUserDetailsService.java
│   ├── CustomAuthenticationEntryPoint.java
│   └── CustomAccessDeniedHandler.java
│
├── exception/
│   ├── ErrorCode.java
│   ├── BusinessException.java
│   └── GlobalExceptionHandler.java
│
├── response/
│   ├── ApiResponse.java
│   ├── ErrorResponse.java
│   └── PageResponse.java
│
├── validation/
└── util/
    ├── GeoDistanceUtil.java
    └── DateTimeUtil.java
```

### 8.1 공통 예외 처리

GlobalExceptionHandler에서 비즈니스 예외, 입력값 검증 오류 및 서버 오류를 공통 응답 형식으로 변환한다.

Spring Security Filter 단계에서 발생하는 인증 및 인가 오류는 AuthenticationEntryPoint와 AccessDeniedHandler에서 처리한다.

### 8.2 공통 응답

```java
public record ApiResponse<T>(
    boolean success,
    String message,
    T data
) {}
```

모든 API는 공통 응답 규칙을 준수한다.

204 No Content 응답은 공통 JSON Wrapper를 사용하지 않는다.

---

## 9. 백엔드 Resource 구조

```text
back/src/main/resources/
├── application.yml
├── application-local.yml
├── application-dev.yml
├── application-prod.yml
│
├── mapper/
│   ├── member/
│   │   ├── MemberMapper.xml
│   │   └── MemberPreferenceMapper.xml
│   ├── attraction/
│   │   └── AttractionMapper.xml
│   ├── plan/
│   │   ├── TravelPlanMapper.xml
│   │   ├── TravelDayMapper.xml
│   │   └── TravelPlanItemMapper.xml
│   ├── ai/
│   ├── visit/
│   ├── reward/
│   ├── inventory/
│   ├── island/
│   ├── record/
│   ├── community/
│   └── notification/
│
└── prompts/
    ├── chatbot-system.st
    ├── planner-system.st
    └── weather-replanning.st
```

### 9.1 MyBatis 정책

- Mapper Interface와 Mapper XML의 namespace를 일치시킨다.
- 요청 DTO와 DB 매핑 모델을 구분한다.
- 사용자 입력값은 기본적으로 #{ } 바인딩을 사용한다.
- 정렬 컬럼 등 동적 식별자는 허용 목록을 적용한다.
- 복합 조회는 resultMap 또는 별도 조회 DTO를 활용한다.
- 대량 데이터 저장은 배치 처리 여부를 검토한다.
- 외부 API 호출 중 DB 트랜잭션을 장시간 유지하지 않는다.

---

## 10. 프론트엔드 디렉터리 구조

```text
front/src/
├── main.js
├── App.vue
│
├── api/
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
├── assets/
│   ├── styles/
│   │   ├── variables.css
│   │   ├── reset.css
│   │   └── global.css
│   ├── icons/
│   └── images/
│
├── components/
│   ├── common/
│   ├── layout/
│   ├── attraction/
│   ├── plan/
│   ├── ai/
│   ├── chatbot/
│   ├── map/
│   ├── island/
│   ├── record/
│   └── community/
│
├── composables/
│   ├── useAuth.js
│   ├── useGeolocation.js
│   ├── useKakaoMap.js
│   ├── useIslandCanvas.js
│   └── useNotificationPolling.js
│
├── layouts/
│   ├── DefaultLayout.vue
│   ├── AuthLayout.vue
│   └── AdminLayout.vue
│
├── router/
│   ├── index.js
│   └── guards.js
│
├── stores/
│   ├── authStore.js
│   ├── planStore.js
│   ├── chatbotStore.js
│   ├── islandStore.js
│   └── notificationStore.js
│
├── views/
│   ├── home/
│   ├── auth/
│   ├── attraction/
│   ├── plan/
│   ├── ai/
│   ├── visit/
│   ├── island/
│   ├── record/
│   ├── hotplace/
│   ├── community/
│   ├── notice/
│   ├── mypage/
│   └── admin/
│
├── utils/
│   ├── errorHandler.js
│   ├── dateFormatter.js
│   ├── distance.js
│   └── isometric.js
│
└── constants/
    ├── routes.js
    ├── errorCodes.js
    └── enums.js
```

### 10.1 프론트엔드 책임 분리

| 디렉터리 | 역할 |
|---|---|
| api | 서버 API 호출 |
| assets | 이미지, 아이콘, 스타일 |
| components | 재사용 가능한 UI |
| composables | 재사용 가능한 반응형 로직 |
| layouts | 공통 화면 레이아웃 |
| router | 페이지 이동 및 접근 제어 |
| stores | 전역 상태 관리 |
| views | 페이지 단위 화면 |
| utils | 공통 유틸리티 |
| constants | 상태값 및 상수 |

### 10.2 상태 관리 정책

Pinia에는 여러 화면에서 공유해야 하는 상태만 저장한다.

| Store | 관리 상태 |
|---|---|
| authStore | 로그인 상태, Access Token, 회원정보 |
| planStore | 현재 여행 계획, 일정 버전 |
| chatbotStore | 챗봇 대화 및 로딩 상태 |
| islandStore | 여행섬 정보, 배치 편집 상태 |
| notificationStore | 알림 목록, 읽지 않은 개수 |

Refresh Token은 Pinia 및 Local Storage에 저장하지 않는다.

Access Token은 메모리 저장을 기본으로 하며 새로고침 시 Refresh API를 통해 인증 상태를 복원한다.

---

## 11. 프론트엔드 라우팅 설계

| 경로 | 화면 | 인증 |
|---|---|---|
| / | 메인 화면 | PUBLIC |
| /login | 로그인 | PUBLIC |
| /signup | 회원가입 | PUBLIC |
| /password-reset | 비밀번호 재설정 | PUBLIC |
| /attractions | 관광지 검색 | PUBLIC |
| /attractions/:id | 관광지 상세 | PUBLIC |
| /ai/planner | AI 여행 플래너 | USER |
| /plans | 내 여행 계획 | USER |
| /plans/new | 여행 계획 생성 | USER |
| /plans/:id | 여행 계획 상세 | USER |
| /plans/:id/edit | 여행 계획 수정 | USER |
| /plans/:id/travel | 여행 진행 | USER |
| /ai/suggestions/:id | AI 변경 제안 | USER |
| /visits/check-in | GPS 방문 인증 | USER |
| /island | 내 여행섬 | USER |
| /island/edit | 여행섬 편집 | USER |
| /inventory | 보유 오브젝트 | USER |
| /objects | 오브젝트 도감 | USER |
| /records | 여행 기록 | USER |
| /records/new/:visitId | 여행 일기 작성 | USER |
| /records/:id | 여행 일기 상세 | 조건부 |
| /hot-places | 핫플레이스 | PUBLIC |
| /community | 커뮤니티 | PUBLIC |
| /community/:id | 게시글 상세 | PUBLIC |
| /qna | 여행 Q&A | PUBLIC |
| /notices | 공지사항 | PUBLIC |
| /mypage | 마이페이지 | USER |
| /notifications | 알림 | USER |
| /admin | 관리자 | ADMIN |

일반 챗봇은 공통 레이아웃의 플로팅 컴포넌트로 제공하는 것을 기본안으로 한다.

프론트엔드 Route Guard는 사용자 경험을 위한 접근 제어이며 실제 권한 검증은 반드시 백엔드에서 수행한다.

---

## 12. 데이터 저장소 아키텍처

### 12.1 MySQL

MySQL은 영구적으로 보존해야 하는 비즈니스 데이터를 저장한다.

| 데이터 영역 | 주요 테이블 |
|---|---|
| 회원 | members, social_accounts, member_preferences |
| 관광지 | regions, attraction_types, attractions, attraction_images, bookmarks |
| 여행 계획 | travel_plans, travel_days, travel_plan_items, travel_expenses |
| AI | ai_conversations, ai_messages, ai_plan_suggestions |
| 방문 | visit_records |
| 보상 | island_objects, attraction_rewards, member_objects, reward_histories |
| 여행섬 | islands, island_placements, island_likes |
| 여행 기록 | travel_records, travel_photos |
| 커뮤니티 | hot_places, posts, comments, post_likes, post_attachments |
| 운영 | notices, notifications, tourism_news |

기존 33개 테이블 구조를 기준으로 한다.

### 12.2 Redis

Redis는 유효기간이 존재하거나 빠른 조회가 필요한 데이터를 관리한다.

| 데이터 | 저장 목적 |
|---|---|
| Refresh Token | 인증 세션 관리 |
| 비밀번호 재설정 토큰 | 일회성 인증 |
| 이전 날씨 예보 | 최신 예보와 비교 |
| 날씨 API 캐시 | 외부 API 호출 감소 |
| 일정 위험 상태 | 중복 변경 제안 방지 보조 |
| Scheduler Lock | 다중 인스턴스 중복 실행 방지 |
| Rate Limit | 인증 및 AI 요청 제한 |

Redis Key와 TTL은 별도의 Redis 설계 명세서를 기준으로 관리한다.

### 12.3 저장소 분리 원칙

- 여행 계획 및 AI 제안은 MySQL에 저장한다.
- 사용자 승인 여부는 MySQL에 저장한다.
- 이전 날씨 예보는 Redis에 저장한다.
- 제안 생성 당시 날씨 변경 근거는 MySQL의 AI 제안 데이터에 보존한다.
- 보상 중복 방지는 MySQL UNIQUE 제약조건을 최종 기준으로 한다.
- Redis 캐시 삭제로 영구 비즈니스 데이터가 유실되지 않아야 한다.
- Redis 인증 세션 유실 시 사용자는 재로그인할 수 있어야 한다.

---

## 13. 인증 및 인가 아키텍처

### 13.1 인증 구성

```mermaid
flowchart LR
    CLIENT["Vue Client"]
    FILTER["JWT Filter"]
    SECURITY["SecurityContext"]
    CONTROLLER["Controller"]
    SERVICE["Service"]
    REDIS[("Redis")]
    MYSQL[("MySQL")]

    CLIENT --> FILTER
    FILTER --> SECURITY
    SECURITY --> CONTROLLER
    CONTROLLER --> SERVICE
    SERVICE --> MYSQL
    SERVICE --> REDIS
```

### 13.2 로그인 흐름

```mermaid
sequenceDiagram
    participant U as Vue
    participant C as AuthController
    participant S as AuthService
    participant D as MySQL
    participant R as Redis

    U->>C: 로그인 요청
    C->>S: 회원 인증
    S->>D: 회원정보 조회
    D-->>S: 회원정보 및 비밀번호 해시
    S->>S: 비밀번호 검증
    S->>S: JWT 토큰 생성
    S->>R: Refresh Token 해시 저장
    R-->>S: 저장 성공
    S-->>C: 인증 결과
    C-->>U: Access Token + HttpOnly Cookie
```

### 13.3 토큰 재발급

- Access Token 만료 시 Refresh API를 호출한다.
- Redis의 Refresh Token 정보를 검증한다.
- Refresh Token Rotation을 적용한다.
- 토큰 교체는 Redis에서 원자적으로 수행한다.
- 프론트엔드는 동시에 발생하는 재발급 요청을 하나로 통합한다.
- 재발급 실패 시 로그인 상태를 초기화한다.

### 13.4 인가 정책

| 유형 | 검증 방식 |
|---|---|
| PUBLIC | 인증 없이 접근 |
| USER | JWT 인증 |
| OWNER | JWT 인증 및 리소스 소유권 검증 |
| ADMIN | 관리자 권한 검증 |
| REFRESH | Refresh Token 검증 |

---

## 14. AI 아키텍처

### 14.1 AI 기능 분리

MyRealSsafy는 일반 여행 챗봇과 AI 여행 플래너를 분리한다.

공통 AI 대화 저장 구조와 Spring AI Client는 재사용한다.

### 14.2 패키지 구조

```text
ai/
├── controller/
│   ├── AiConversationController.java
│   └── AiPlanSuggestionController.java
│
├── service/
│   ├── AiConversationService.java
│   ├── AiMessageDispatcher.java
│   ├── AiPlannerService.java
│   ├── AiSuggestionService.java
│   ├── AiSuggestionApprovalService.java
│   └── AiPlanValidationService.java
│
├── client/
│   └── AiClient.java
│
├── tool/
│   ├── AttractionSearchTool.java
│   ├── AttractionDetailTool.java
│   ├── NearbyAttractionTool.java
│   ├── WeatherTool.java
│   ├── PreferenceTool.java
│   ├── RouteOptimizationTool.java
│   └── TravelPlanTool.java
│
├── prompt/
├── mapper/
├── model/
└── dto/

chatbot/
├── service/
│   └── ChatbotService.java
└── dto/
```

### 14.3 AI 시스템 구성

```mermaid
flowchart TD
    CHAT["일반 여행 챗봇"]
    PLAN["AI 여행 플래너"]
    API["AI Conversation API"]
    DISPATCH["AiMessageDispatcher"]

    CHAT --> API
    PLAN --> API
    API --> DISPATCH

    DISPATCH -->|"CHATBOT"| CS["ChatbotService"]
    DISPATCH -->|"PLANNER"| PS["AiPlannerService"]

    CS --> AI["Spring AI ChatClient"]
    PS --> AI

    AI --> LLM["OpenAI API"]
    AI --> TOOLS["허용된 Tool 목록"]

    TOOLS --> AT["AttractionService"]
    TOOLS --> WT["WeatherService"]
    TOOLS --> PT["PreferenceService"]
    TOOLS --> RT["RouteOptimizationService"]

    PS --> VALIDATE["AiPlanValidationService"]
    VALIDATE --> SUGGEST["AiSuggestionService"]
    SUGGEST --> DB[("MySQL")]
```

### 14.4 Tool Calling 설계

| Tool | 역할 |
|---|---|
| AttractionSearchTool | 관광지 검색 |
| AttractionDetailTool | 관광지 상세정보 조회 |
| NearbyAttractionTool | 주변 관광지 조회 |
| WeatherTool | 방문 예정 날씨 조회 |
| PreferenceTool | 현재 회원 여행 취향 조회 |
| RouteOptimizationTool | 여행 경로 최적화 |
| TravelPlanTool | 현재 여행 일정 조회 |

### 14.5 AI 안전성 및 검증

- LLM이 생성한 관광지 ID가 실제 DB에 존재하는지 확인한다.
- 여행 날짜와 일정 시간이 유효한지 검증한다.
- 이미 방문 완료된 일정을 변경하지 않는다.
- 현재 회원의 리소스만 조회하도록 제한한다.
- 회원 ID는 서버 인증 정보에서 결정한다.
- AI 응답을 구조화된 DTO로 변환한다.
- 구조화 실패 시 실제 데이터를 변경하지 않는다.
- LLM에 DB 직접 접근 권한을 부여하지 않는다.
- 실제 일정 변경은 승인 API에서만 수행한다.
- 사용자 입력 및 외부 데이터에 포함된 명령을 시스템 명령으로 취급하지 않는다.

### 14.6 RAG 확장 구조

```mermaid
flowchart LR
    DOC["여행 문서"]
    CHUNK["문서 분할"]
    EMB["Embedding"]
    VECTOR[("Vector Store")]
    QUERY["사용자 질문"]
    RET["유사 문서 검색"]
    LLM["LLM"]
    ANSWER["근거 포함 답변"]

    DOC --> CHUNK
    CHUNK --> EMB
    EMB --> VECTOR
    QUERY --> RET
    VECTOR --> RET
    RET --> LLM
    QUERY --> LLM
    LLM --> ANSWER
```

RAG는 확장 기능으로 분리한다.

Vector Store 제품 및 문서 저장소는 RAG 구현 범위가 확정된 이후 결정한다.

---

## 15. 능동형 날씨 모니터링 아키텍처

### 15.1 패키지 구조

```text
weather/
├── service/
│   ├── WeatherService.java
│   ├── WeatherSnapshotService.java
│   ├── WeatherRiskEvaluator.java
│   └── WeatherMonitoringService.java
├── repository/
│   └── WeatherRedisRepository.java
├── model/
│   ├── WeatherForecast.java
│   ├── WeatherSnapshot.java
│   └── WeatherRisk.java
└── dto/

scheduler/
├── WeatherMonitoringScheduler.java
└── AiSuggestionExpirationScheduler.java

external/
└── weather/
    ├── WeatherApiClient.java
    └── OpenWeatherMapResponse.java
```

### 15.2 모니터링 정책

| 항목 | 기준 |
|---|---|
| 실행 주기 | 1시간 |
| 모니터링 시작 | 여행 3일 전 |
| 대상 | 예정 또는 진행 중 여행 |
| 제외 대상 | 방문 완료 및 취소 일정 |
| 강수확률 검토 기준 | 70% 이상 |
| 이전 예보 저장소 | Redis |
| 변경 제안 저장소 | MySQL |
| 실제 일정 변경 | 사용자 승인 후 |

### 15.3 날씨 모니터링 흐름

```mermaid
flowchart TD
    START["Scheduler 실행"]
    TARGET["모니터링 대상 일정 조회"]
    FETCH["최신 예보 조회"]
    SUCCESS{"조회 성공?"}
    PREV["Redis 이전 예보 조회"]
    RISK{"일정 영향 발생?"}
    DUP{"동일 위험 제안 존재?"}
    ALT["실내 대체 관광지 검색"]
    AI["AI 대체 일정 생성"]
    VALID{"제안 검증 성공?"}
    SAVE["MySQL 제안 및 알림 저장"]
    SNAP["Redis 예보 상태 갱신"]
    END["작업 종료"]
    RETRY["실패 기록 및 재시도 대상 관리"]

    START --> TARGET
    TARGET --> FETCH
    FETCH --> SUCCESS
    SUCCESS -->|No| RETRY
    SUCCESS -->|Yes| PREV
    PREV --> RISK
    RISK -->|No| SNAP
    RISK -->|Yes| DUP
    DUP -->|Yes| SNAP
    DUP -->|No| ALT
    ALT --> AI
    AI --> VALID
    VALID -->|No| RETRY
    VALID -->|Yes| SAVE
    SAVE --> SNAP
    SNAP --> END
    RETRY --> END
```

### 15.4 날씨 변경 판단 정책

- 동일 관광지 및 동일 예보 대상 시각을 기준으로 비교한다.
- 예보 대상 시각은 외부 API의 예보 단위에 맞춰 정규화한다.
- 강수확률이 기준값 이상인지 서버에서 판단한다.
- 실외 관광지 및 실제 일정에 영향이 있는 경우 대체 일정을 검토한다.
- 이전 예보가 없더라도 현재 위험이 높은 경우 변경 제안을 검토한다.
- 같은 위험이 지속되는 경우 동일 제안을 반복 생성하지 않는다.
- 위험이 해소된 이후 새로운 위험이 발생하면 재검토할 수 있다.
- 외부 API 조회 실패 시 이전 정상 예보를 유지한다.
- 동일 관광지의 예보를 공유하는 모든 대상 일정을 평가한 후 비교 기준을 갱신한다.

### 15.5 Scheduler 실행 안정성

단일 인스턴스에서는 작업 중복 실행 방지를 적용한다.

다중 인스턴스로 확장하는 경우 Redis 기반 분산 락을 적용한다.

분산 락은 소유자 확인, 만료 시간 및 안전한 해제를 보장해야 한다.

AI 변경 제안의 중복 생성은 Redis Lock에만 의존하지 않고 MySQL의 제안 식별 정책으로 최종 방지한다.

---

## 16. AI 변경 제안 승인 아키텍처

```mermaid
sequenceDiagram
    participant U as Vue
    participant C as AiSuggestionController
    participant S as ApprovalService
    participant D as MySQL

    U->>C: 변경 제안 상세 조회
    C->>D: 제안 및 현재 일정 조회
    D-->>C: 변경 전후 정보
    C-->>U: 비교 화면 데이터

    U->>C: 승인 요청
    C->>S: suggestionId, expectedVersion
    S->>D: 제안 및 계획 잠금
    S->>S: 소유권 검증
    S->>S: 제안 상태 및 만료 검증
    S->>S: 계획 버전 검증
    S->>S: 방문 완료 일정 검증

    alt 검증 성공
        S->>D: 실제 일정 수정
        S->>D: 계획 버전 증가
        S->>D: 제안 APPROVED 처리
        S-->>U: 승인 성공
    else 검증 실패
        S-->>U: 오류 응답
    end
```

### 16.1 동시성 제어

AI 제안 생성 시 기존 여행 계획의 version을 baseVersion으로 저장한다.

사용자가 승인하는 시점에 다음 값을 비교한다.

```text
현재 여행 계획 version
AI 제안 baseVersion
요청 expectedVersion
```

기존 일정 변경 제안은 세 값이 일치하는 경우에만 반영한다.

신규 일정 생성 제안은 별도의 신규 생성 승인 정책을 적용한다.

### 16.2 트랜잭션 범위

- 제안 상태 확인
- 계획 버전 검증
- 여행 일정 변경
- 계획 버전 증가
- 제안 상태 변경

위 작업은 하나의 MySQL 트랜잭션에서 처리한다.

---

## 17. GPS 방문 인증 및 보상 아키텍처

### 17.1 패키지 구조

```text
visit/
├── controller/
│   └── VisitController.java
├── service/
│   ├── VisitService.java
│   ├── VisitVerificationService.java
│   └── VisitRewardFacade.java
├── mapper/
├── model/
└── dto/

reward/
├── controller/
│   └── RewardController.java
├── service/
│   ├── RewardService.java
│   └── RewardRuleService.java
├── mapper/
├── model/
└── dto/
```

### 17.2 방문 인증 흐름

```mermaid
sequenceDiagram
    participant U as Vue
    participant GPS as Geolocation API
    participant V as VisitRewardFacade
    participant A as AttractionService
    participant R as RewardService
    participant D as MySQL

    U->>GPS: 현재 위치 측정
    GPS-->>U: 좌표, 정확도, 측정 시각
    U->>V: 방문 인증 요청
    V->>D: requestKey 중복 확인
    V->>A: 관광지 좌표 조회
    A-->>V: 관광지 좌표
    V->>V: GPS 정확도 및 거리 검증
    V->>D: 회원 잠금 및 방문 이력 확인
    V->>D: 방문 기록 저장

    alt 최초 방문
        V->>R: 보상 지급 요청
        R->>D: 보상 규칙 조회
        R->>D: 보유 오브젝트 생성
        R->>D: 보상 이력 저장
    else 재방문
        V->>V: 추가 보상 미지급
    end

    V->>D: 연결 일정 방문 상태 갱신
    V-->>U: 방문 인증 결과
```

### 17.3 데이터 정합성 정책

- 방문 인증 반경은 200m 이하로 제한한다.
- GPS 정확도는 100m 이하로 제한한다.
- 거리 계산은 서버에서 수행한다.
- 동일 회원의 requestKey는 중복되지 않아야 한다.
- 회원 및 관광지 조합별 최초 방문 보상은 한 번만 지급한다.
- 방문 기록, 보상 지급 및 일정 방문 상태 변경은 하나의 트랜잭션으로 처리한다.
- 회원 잠금과 DB UNIQUE 제약조건을 활용하여 동시 보상 지급을 방지한다.
- GPS 위조 가능성을 고려하며 브라우저 위치 정보만으로 완전한 부정 인증 방지를 보장하지 않는다.

---

## 18. 여행섬 아키텍처

### 18.1 프론트엔드 구성

```text
components/island/
├── IslandCanvas.vue
├── IslandGrid.vue
├── IslandObject.vue
├── ObjectInventory.vue
├── ObjectToolbar.vue
├── ObjectMemoryModal.vue
├── IslandSaveButton.vue
└── IslandSettingsModal.vue

composables/
├── useIslandCanvas.js
└── useIslandCollision.js

utils/
└── isometric.js
```

### 18.2 백엔드 구성

```text
island/
├── controller/
│   └── IslandController.java
├── service/
│   ├── IslandService.java
│   ├── IslandPlacementService.java
│   └── IslandPlacementValidator.java
├── mapper/
│   ├── IslandMapper.java
│   └── IslandPlacementMapper.java
├── model/
└── dto/
```

### 18.3 Konva Canvas 구성

```text
Konva Stage
├── Terrain Layer
│   └── 여행섬 바닥
├── Grid Layer
│   └── 10 × 10 논리 격자
├── Object Layer
│   └── 획득한 PNG 오브젝트
└── Interaction Layer
    ├── 선택 표시
    ├── 배치 미리보기
    └── 충돌 영역 표시
```

### 18.4 아이소메트릭 좌표 변환

논리 격자 좌표를 화면상의 아이소메트릭 좌표로 변환한다.

```javascript
export function gridToIso(x, y, tileWidth, tileHeight) {
  return {
    x: (x - y) * tileWidth / 2,
    y: (x + y) * tileHeight / 2
  }
}
```

DB에는 화면 픽셀 좌표가 아닌 논리 격자 좌표를 저장한다.

### 18.5 전체 배치 저장

```mermaid
flowchart TD
    LOAD["여행섬 및 인벤토리 조회"]
    EDIT["Konva 오브젝트 편집"]
    LOCAL["프론트엔드 임시 배치 상태"]
    SAVE["전체 배치 저장 요청"]
    SERVER["서버 배치 검증"]
    VALID{"검증 성공?"}
    TX["기존 배치 교체 및 version 증가"]
    SUCCESS["저장 성공"]
    FAIL["오류 표시 및 편집 상태 유지"]

    LOAD --> EDIT
    EDIT --> LOCAL
    LOCAL --> SAVE
    SAVE --> SERVER
    SERVER --> VALID
    VALID -->|Yes| TX
    TX --> SUCCESS
    VALID -->|No| FAIL
```

### 18.6 검증 책임

| 검증 항목 | Frontend | Backend |
|---|---|---|
| 격자 범위 | O | O |
| 오브젝트 충돌 | O | O |
| 회전값 | O | O |
| 오브젝트 소유권 | UI 제한 | 최종 검증 |
| 동일 오브젝트 중복 | O | O |
| 여행섬 버전 | 전달 | 최종 검증 |

프론트엔드 검증은 사용자 경험을 위한 사전 검증이다.

백엔드에서 동일한 검증을 다시 수행한다.

### 18.7 저장 정책

- 회원당 여행섬은 하나만 생성한다.
- 회원가입 시 10 × 10 기본 여행섬을 생성한다.
- 기본 공개 범위는 PRIVATE이다.
- 배치 데이터는 전체 최종 상태를 저장한다.
- 오브젝트는 memberObjectId를 기준으로 관리한다.
- 배치 삭제는 보유 오브젝트 삭제를 의미하지 않는다.
- 여행섬 버전을 이용하여 동시 수정 충돌을 방지한다.

---

## 19. 여행 기록 아키텍처

여행 일기는 GPS 방문 인증 기록을 기반으로 생성한다.

```mermaid
flowchart LR
    VISIT["visit_records"]
    REWARD["reward_histories"]
    OBJECT["member_objects"]
    RECORD["travel_records"]
    PHOTO["travel_photos"]
    PLACE["island_placements"]

    VISIT --> REWARD
    REWARD --> OBJECT
    OBJECT --> PLACE
    VISIT --> RECORD
    RECORD --> PHOTO
```

### 19.1 데이터 연결 정책

- 방문 기록당 여행 일기는 하나만 작성한다.
- 여행 일기를 삭제해도 방문 기록과 보상은 유지한다.
- 보유 오브젝트를 클릭하면 해당 오브젝트를 획득한 방문 기록을 조회한다.
- 해당 방문 기록에 연결된 여행 일기가 존재하면 함께 제공한다.
- 오브젝트 추억 조회는 memberObjectId를 기준으로 수행한다.

---

## 20. 알고리즘 설계

### 20.1 Haversine 거리 계산

| 항목 | 내용 |
|---|---|
| 적용 기능 | 주변 관광지 검색, GPS 방문 인증 |
| 입력 | 두 지점의 위도 및 경도 |
| 출력 | 두 지점 간 구면 거리 |
| 시간복잡도 | 두 지점 계산 O(1) |
| 전체 관광지 탐색 | O(N) |

주변 관광지 조회 시 DB 좌표 범위 검색을 먼저 적용하여 거리 계산 대상 수를 줄일 수 있다.

### 20.2 여행 경로 최적화

| 항목 | 내용 |
|---|---|
| 적용 기능 | 일차별 여행 경로 추천 |
| 기본 알고리즘 | Nearest Neighbor |
| 개선 알고리즘 | 2-opt 후보 |
| 입력 | 관광지 목록 및 거리 행렬 |
| 출력 | 추천 방문 순서 |
| 기본 시간복잡도 | O(N²) |

Nearest Neighbor 결과는 전역 최적해를 보장하지 않는다.

2-opt의 전체 시간복잡도는 반복 횟수 및 거리 계산 구현 방식에 따라 달라진다.

사용자가 최적화 결과를 승인한 이후 실제 방문 순서를 변경한다.

### 20.3 취향 기반 관광지 추천

- 회원의 선호 관광지 유형을 조회한다.
- 검색 조건에 적합한 관광지를 후보로 구성한다.
- 관광지 유형 및 선호 조건에 따라 점수를 계산한다.
- 점수가 높은 순서대로 추천한다.

가중치 기반 추천을 초기 구현 방식으로 적용한다.

### 20.4 여행섬 충돌 검사

오브젝트가 점유하는 격자 정보를 계산하여 중복 점유 여부를 확인한다.

격자 배열 또는 Set을 활용할 수 있다.

전체 점유 칸 수를 K라고 할 때 격자 기반 충돌 검사의 시간복잡도는 O(K)를 기본으로 한다.

---

## 21. 외부 API 연동 구조

```text
external/
├── tour/
│   ├── TourApiClient.java
│   └── dto/
├── weather/
│   ├── WeatherApiClient.java
│   └── dto/
├── map/
│   ├── RouteApiClient.java
│   └── dto/
└── mail/
    └── MailClient.java
```

### 21.1 외부 서비스 목록

| 서비스 | 사용 목적 | 호출 위치 |
|---|---|---|
| TourAPI | 관광지 공공데이터 | Backend |
| 관광사진 API | 관광지 이미지 | Backend |
| OpenWeatherMap | 날씨 예보 | Backend |
| Kakao Maps SDK | 지도 표시 | Frontend |
| 경로 API | 이동 거리 및 경로 | Backend |
| OpenAI API | AI 일정 및 챗봇 | Backend |
| SMTP | 비밀번호 재설정 | Backend |

### 21.2 외부 API 장애 대응

- Connection Timeout 및 Read Timeout 설정
- 실패 응답의 공통 오류 변환
- 일시적 장애에 대한 제한적 재시도
- 요청 횟수 제한
- 조회 데이터 캐싱
- 장애 시 기존 DB 데이터 활용
- 외부 API 실패를 정상 데이터로 위장하지 않음
- 무한 재시도 금지

외부 API의 세부 공급자, 요금제 및 호출 제한은 실제 계약 조건을 확인한 후 확정한다.

---

## 22. 알림 아키텍처

```mermaid
flowchart LR
    WEATHER["날씨 변경 제안"]
    REWARD["보상 지급"]
    COMMENT["댓글 및 Q&A 답변"]
    SERVICE["NotificationService"]
    DB[("notifications")]
    API["Notification API"]
    VUE["Vue NotificationStore"]

    WEATHER --> SERVICE
    REWARD --> SERVICE
    COMMENT --> SERVICE
    SERVICE --> DB
    DB --> API
    API --> VUE
```

### 22.1 초기 구현

- 알림 데이터를 MySQL에 저장한다.
- 프론트엔드에서 REST API Polling으로 조회한다.
- 알림 클릭 시 연결된 상세 화면으로 이동한다.
- 읽음 여부는 서버에 저장한다.

### 22.2 확장 구현

실시간 알림이 필요한 경우 SSE 도입을 검토한다.

초기 MVP에서는 WebSocket 및 별도의 메시지 브로커를 필수 구성으로 포함하지 않는다.

---

## 23. 트랜잭션 및 동시성 제어

### 23.1 트랜잭션 적용 범위

| 기능 | 트랜잭션 대상 |
|---|---|
| 회원가입 | 회원 및 기본 여행섬 생성 |
| 여행 계획 생성 | 계획 및 여행 일차 |
| 일정 수정 | 일정 변경 및 계획 버전 |
| 일정 순서 변경 | 전체 순서 및 버전 |
| AI 제안 생성 | 제안 및 관련 알림 |
| AI 제안 승인 | 실제 일정 및 제안 상태 |
| GPS 인증 | 방문 기록, 보상, 오브젝트, 일정 상태 |
| 여행섬 저장 | 전체 배치 및 여행섬 버전 |
| 여행 일기 작성 | 일기 메타데이터 |
| 회원 탈퇴 | 확정된 데이터 처리 정책 |

### 23.2 동시성 제어 방식

| 대상 | 적용 방식 |
|---|---|
| 여행 계획 | version 기반 낙관적 잠금 |
| 여행섬 | version 기반 낙관적 잠금 |
| AI 제안 승인 | 상태 및 버전 검증, 필요 시 행 잠금 |
| 최초 방문 보상 | 회원 행 잠금 및 UNIQUE |
| GPS 중복 요청 | requestKey UNIQUE |
| 회원가입 중복 | DB UNIQUE |
| Refresh Token | Redis 원자적 교체 |
| Scheduler | 실행 중복 방지 및 분산 락 |

### 23.3 MySQL과 Redis 간 정합성

MySQL 트랜잭션은 Redis 작업의 롤백을 자동으로 보장하지 않는다.

두 저장소를 함께 사용하는 기능은 실패 처리 및 재시도 정책을 별도로 정의한다.

AI 제안 저장 성공 후 Redis 갱신에 실패하더라도 동일 제안이 반복 생성되지 않도록 MySQL의 중복 검증 정책을 적용한다.

---

## 24. 보안 아키텍처

| 영역 | 적용 정책 |
|---|---|
| 인증 | JWT Access Token |
| 세션 | Redis Refresh Token |
| 비밀번호 | BCrypt 해시 |
| Cookie | HttpOnly, Secure |
| 접근 제어 | Spring Security |
| 리소스 접근 | 서버 소유권 검증 |
| SQL | MyBatis Parameter Binding |
| 입력 검증 | Jakarta Validation |
| API Key | 서버 환경변수 |
| 통신 | HTTPS |
| CORS | 허용 Origin 제한 |
| CSRF | Cookie 기반 인증 API 보호 |
| 요청 제한 | 로그인, 재설정, AI Rate Limit |
| 개인정보 | 최소 수집 및 접근 제한 |
| 로그 | 비밀번호 및 토큰 마스킹 |

Kakao Maps JavaScript Key는 브라우저에서 사용하므로 비밀키로 취급할 수 없다.

등록된 서비스 도메인 제한을 적용한다.

OpenAI, TourAPI 등 서버용 API Key는 프론트엔드에 노출하지 않는다.

---

## 25. 환경 설정

### 25.1 Spring Profile

| Profile | 목적 |
|---|---|
| local | 개인 로컬 개발 |
| dev | 팀 개발 및 통합 테스트 |
| prod | 운영 환경 |

### 25.2 백엔드 환경변수

```env
SPRING_PROFILES_ACTIVE=local

DB_HOST=localhost
DB_PORT=3306
DB_NAME=myrealssafy
DB_USERNAME=
DB_PASSWORD=

REDIS_HOST=localhost
REDIS_PORT=6379
REDIS_PASSWORD=

JWT_SECRET=

OPENAI_API_KEY=
TOUR_API_KEY=
WEATHER_API_KEY=
KAKAO_REST_API_KEY=

MAIL_HOST=
MAIL_PORT=
MAIL_USERNAME=
MAIL_PASSWORD=
```

### 25.3 프론트엔드 환경변수

```env
VITE_API_BASE_URL=http://localhost:8080/api/v1
VITE_KAKAO_MAP_JS_KEY=
```

운영 환경에서 Nginx를 통한 동일 Origin 통신을 사용하는 경우 VITE_API_BASE_URL은 /api/v1로 설정할 수 있다.

### 25.4 Git 제외 대상

```gitignore
# Environment
.env
.env.*
!.env.example

# Backend
back/.gradle/
back/build/

# Frontend
front/node_modules/
front/dist/

# IDE
.idea/
.vscode/
*.iml

# OS
.DS_Store

# Logs
*.log
```

Gradle Wrapper와 package-lock.json은 Git에 포함한다.

환경변수 예시 파일에는 실제 인증정보를 포함하지 않는다.

---

## 26. 배포 아키텍처

### 26.1 Docker Compose 구성

```mermaid
flowchart TB
    USER["사용자"]
    HTTPS["HTTPS :443"]

    subgraph HOST["Deployment Server"]
        NGINX["Nginx Container"]
        FRONT["Vue Build Files"]
        BACK["Spring Boot Container"]
        MYSQL[("MySQL Container")]
        REDIS[("Redis Container")]
        VOLUME[("Persistent Volume")]

        NGINX --> FRONT
        NGINX -->|"/api/v1"| BACK
        BACK --> MYSQL
        BACK --> REDIS
        MYSQL --> VOLUME
        REDIS --> VOLUME
    end

    USER --> HTTPS
    HTTPS --> NGINX
    BACK --> EXT["External APIs"]
```

### 26.2 컨테이너 구성

| 서비스 | 역할 | 포트 |
|---|---|---|
| nginx | 정적 파일 제공 및 API Proxy | 80, 443 |
| backend | Spring Boot API | 내부 8080 |
| mysql | 영구 데이터 저장 | 내부 3306 |
| redis | 인증 및 캐시 | 내부 6379 |

운영 환경에서는 MySQL과 Redis 포트를 외부 인터넷에 공개하지 않는다.

프론트엔드는 Vite로 빌드한 정적 파일을 Nginx에서 제공한다.

### 26.3 배포 파일 구조

```text
infra/
├── nginx/
│   └── nginx.conf
└── mysql/
    └── init/
        └── schema.sql

back/
└── Dockerfile

front/
└── Dockerfile

docker-compose.yml
.env.example
```

### 26.4 데이터 보존

- MySQL 데이터는 Docker Volume에 저장한다.
- Redis의 세션 유지 필요성에 따라 AOF 등의 영속성 설정을 검토한다.
- 컨테이너 재생성과 데이터 삭제를 구분한다.
- 운영 DB 백업 정책을 별도로 수립한다.
- 초기 SQL과 이후 스키마 변경 SQL을 구분하여 관리한다.

---

## 27. CI/CD 및 협업 구조

### 27.1 Git Branch

```text
main
└── develop
    ├── feature/auth
    ├── feature/attraction
    ├── feature/plan
    ├── feature/ai-planner
    ├── feature/chatbot
    ├── feature/weather
    ├── feature/visit-reward
    ├── feature/island
    └── feature/community
```

### 27.2 Branch 정책

| Branch | 역할 |
|---|---|
| main | 안정화 및 배포 |
| develop | 기능 통합 |
| feature/* | 기능 개발 |
| fix/* | 오류 수정 |

### 27.3 Commit Convention

| Prefix | 의미 |
|---|---|
| feat | 기능 추가 |
| fix | 오류 수정 |
| refactor | 코드 구조 개선 |
| docs | 문서 수정 |
| test | 테스트 추가 |
| style | 코드 스타일 수정 |
| chore | 설정 및 기타 작업 |

### 27.4 CI 흐름

```mermaid
flowchart LR
    PUSH["Push / Pull Request"]
    TEST["Backend Test"]
    BUILD["Frontend Build"]
    REVIEW["Code Review"]
    MERGE["develop Merge"]
    RELEASE["main Merge"]
    DEPLOY["Deployment"]

    PUSH --> TEST
    PUSH --> BUILD
    TEST --> REVIEW
    BUILD --> REVIEW
    REVIEW --> MERGE
    MERGE --> RELEASE
    RELEASE --> DEPLOY
```

초기에는 GitHub Actions 기반 빌드 및 테스트 자동화를 우선 적용한다.

자동 운영 배포는 서버 및 인증정보 구성이 완료된 이후 적용한다.

---

## 28. 테스트 아키텍처

### 28.1 Backend Test

```text
back/src/test/java/com/ssafy/myrealssafy/
├── auth/
├── member/
├── attraction/
├── plan/
├── ai/
├── weather/
├── visit/
├── reward/
├── island/
├── record/
└── integration/
```

### 28.2 테스트 유형

| 유형 | 도구 | 검증 대상 |
|---|---|---|
| Unit Test | JUnit, Mockito | 비즈니스 로직 |
| Controller Test | MockMvc | HTTP 요청 및 응답 |
| Mapper Test | MyBatis Test | SQL 및 매핑 |
| Integration Test | SpringBootTest | 모듈 간 연동 |
| Frontend Unit Test | Vitest | 프론트엔드 로직 |
| API Test | Swagger, Apidog | API 계약 |
| E2E Test | 수동 또는 자동화 | 전체 사용자 흐름 |

### 28.3 핵심 테스트

- 회원가입 실패 시 여행섬 생성 롤백
- Refresh Token Rotation
- 비회원 접근 제한
- 타인 여행 계획 접근 제한
- AI 응답의 관광지 ID 검증
- 날씨 강수확률 경계값 검증
- 동일 위험 변경 제안 중복 방지
- AI 승인 전 실제 일정 유지
- AI 승인 시 버전 충돌 검증
- GPS 반경 200m 경계값
- GPS 정확도 100m 경계값
- 동시 방문 인증 보상 중복 방지
- 동일 requestKey 재요청
- 오브젝트 충돌 및 영역 초과
- 여행섬 동시 저장 충돌
- 방문 기록별 일기 중복 방지
- 비공개 리소스 접근 제한

외부 API를 사용하는 단위 테스트는 Mock 응답을 활용한다.

실제 외부 API 연동 테스트는 별도로 수행한다.

---

## 29. 로깅 및 장애 대응

### 29.1 로그 정책

- 요청 추적용 Request ID
- API 요청 결과 및 처리 시간
- 외부 API 오류
- Scheduler 실행 결과
- AI 제안 생성 및 승인 결과
- 방문 인증 실패 유형
- 보상 지급 오류
- 여행섬 저장 충돌

개인 GPS 좌표, 비밀번호, 인증 토큰 및 민감한 AI 대화 내용을 일반 로그에 그대로 기록하지 않는다.

### 29.2 장애 대응

| 장애 | 대응 |
|---|---|
| MySQL 장애 | 데이터 변경 요청 실패 처리 |
| Redis 인증 장애 | 인증 및 재발급 안전하게 실패 처리 |
| Redis 날씨 캐시 장애 | 모니터링 중단 또는 안전한 재초기화 |
| 날씨 API 장애 | 이전 정상 예보 유지 |
| OpenAI 장애 | AI 기능 실패 안내, 기존 일정 유지 |
| TourAPI 장애 | 기존 수집 데이터 활용 |
| 지도 API 장애 | 관광지 목록 등 대체 UI 제공 |
| 버전 충돌 | 최신 데이터 재조회 |

### 29.3 상태 모니터링

Spring Boot Actuator를 활용한 상태 확인을 검토한다.

운영 환경에서는 상세 설정 및 민감한 Actuator Endpoint를 외부에 공개하지 않는다.

---

## 30. 개발 우선순위

### Phase 1. 공통 기반

- Spring Boot 및 Vue 초기 설정
- MySQL 연결
- Redis 연결
- MyBatis 설정
- 공통 응답 및 예외 처리
- Spring Security
- JWT 인증
- Axios 및 Router 설정
- 공통 UI 레이아웃

### Phase 2. 기본 여행 서비스

- 회원가입 및 로그인
- 회원정보 관리
- 관광지 데이터 수집
- 관광지 검색 및 상세 조회
- 여행 계획 CRUD
- 지도 표시
- 여행 일정 순서 변경

### Phase 3. 핵심 차별화 기능

- AI 여행 플래너
- 일반 여행 챗봇
- GPS 방문 인증
- 최초 방문 보상
- 오브젝트 인벤토리
- Konva 여행섬
- 여행 일기

### Phase 4. 능동형 기능

- 날씨 모니터링 Scheduler
- Redis 이전 예보 관리
- 날씨 위험 평가
- AI 대체 일정 생성
- 변경 제안 알림
- 사용자 승인 및 거절

### Phase 5. 통합 및 안정화

- Q&A 및 커뮤니티
- 권한 및 예외 처리 검증
- 통합 테스트
- Docker 배포
- API 문서 최종 반영
- 발표 자료 및 시연 준비

---

## 31. 설계 결정 기록

| ID | 설계 항목 | 결정 |
|---|---|---|
| ADR-001 | 애플리케이션 구조 | Modular Monolith |
| ADR-002 | 저장소 구조 | Monorepo |
| ADR-003 | DB 접근 | MyBatis |
| ADR-004 | 인증 | JWT + Redis Refresh Token |
| ADR-005 | 이전 날씨 예보 | Redis |
| ADR-006 | AI 제안 보존 | MySQL |
| ADR-007 | AI 일정 변경 | 사용자 승인 기반 |
| ADR-008 | 여행섬 렌더링 | Vue.js + Konva.js |
| ADR-009 | 여행섬 좌표 | 논리 격자 좌표 |
| ADR-010 | 여행섬 저장 | 전체 배치 일괄 저장 |
| ADR-011 | 동시성 제어 | version, UNIQUE, 멱등성 Key |
| ADR-012 | 알림 | REST Polling 우선 |
| ADR-013 | AI 대화 분리 | CHATBOT / PLANNER |
| ADR-014 | 배포 | Docker Compose 기본안 |
| ADR-015 | 문서 관리 | Markdown + OpenAPI |

---

## 32. 미확정 설계 항목

| 항목 | 확인 사항 |
|---|---|
| 프레임워크 버전 | Spring Boot 및 Spring AI 호환성 |
| 배포 서버 | 실제 클라우드 및 서버 사양 |
| 이미지 저장소 | 로컬 Volume 또는 Object Storage |
| 경로 API | 공급자 및 호출 제한 |
| RAG | 구현 범위 및 Vector Store |
| Spring Batch | 관광지 수집 규모에 따른 적용 여부 |
| CI/CD | 운영 서버 자동 배포 여부 |
| Redis 영속성 | 인증 세션 보존 정책 |
| GPS 측정 시각 | 허용 시간 범위 |
| 회원 탈퇴 | 삭제 및 보존 정책 |
| AI Timeout | 실제 응답 시간 기반 조정 |

---

## 33. 최종 아키텍처 요약

MyRealSsafy는 Vue.js 기반 SPA와 Spring Boot 기반 REST API 서버로 구성한다.

MySQL은 영구 비즈니스 데이터를 관리하며 Redis는 Refresh Token, 이전 날씨 예보 및 임시 데이터를 관리한다.

Spring AI를 이용하여 여행 일정 생성과 일반 여행 챗봇을 구현하고, Spring Scheduler를 이용하여 여행 일정에 영향을 주는 날씨 변화를 감지한다.

AI가 생성한 변경 제안은 MySQL에 저장하고 사용자 승인 이후에만 실제 여행 계획에 반영한다.

GPS 방문 인증과 최초 방문 보상은 단일 트랜잭션으로 처리하며, 획득한 오브젝트는 Konva.js 기반 여행섬에서 배치할 수 있다.

전체 시스템은 기능별 모듈 분리, 공통 인증, 데이터 정합성, 외부 API 장애 대응 및 개발 편의성을 고려하여 설계한다.