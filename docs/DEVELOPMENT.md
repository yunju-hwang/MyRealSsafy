# TRIPBIT 개발 환경 및 데이터 수집

[메인 README](../README.md) · [ERDCloud](https://www.erdcloud.com/d/E7kjWHZt7FMqMMwXk) · [DB 스키마](database/schema.sql) · [배포](DEPLOYMENT.md)

## 프로젝트 다운로드

```bash
git clone https://github.com/yunju-hwang/MyRealSsafy.git
cd MyRealSsafy
```

## 준비

Java 17, Node.js 24.12 이상인 24.x 또는 프로젝트 engines에 맞는 버전, Docker Compose v2를 준비한다. back/.env.example을 back/.env로 복사하고 DB 비밀번호·루트 비밀번호·JWT 비밀키에 서로 다른 값을 넣는다. 실제 키·계정정보·DB 덤프·인증서 개인 키는 제출 파일이나 Git에 넣지 않는다.

## MySQL·Redis

프로젝트 루트에서 실행한다.

```bash
docker compose --env-file back/.env -f infra/compose.dev.yml up -d mysql redis
docker compose --env-file back/.env -f infra/compose.dev.yml ps
docker compose --env-file back/.env -f infra/compose.dev.yml exec redis redis-cli ping
```

MySQL 로그의 ready for connections와 Redis PONG을 확인한다. 두 DB 포트는 서버의 127.0.0.1에만 바인딩된다. 최초 초기화 후에는 .env 비밀번호만 바꿔도 기존 DB 계정 비밀번호가 변경되지는 않는다.

## 백엔드

Windows PowerShell의 back 폴더에서 실행한다.

```powershell
cd back
.\gradlew.bat bootRun
```

Linux/macOS는 같은 폴더에서 ./gradlew bootRun을 사용한다. back 디렉터리에서 실행하면 Spring 설정이 해당 .env를 읽는다. 기본 포트는 8081이다.

```bash
curl http://127.0.0.1:8081/actuator/health
```

## 프론트엔드

별도 터미널의 front 폴더에서 실행한다.

```bash
npm ci
npm run dev
```

개발 API 기본값은 http://localhost:8081/api/v1이다. VITE_API_BASE_URL로 덮어쓸 수 있으며, 운영 빌드는 /api/v1을 사용한다. VITE_KAKAO_MAP_APP_KEY는 지도용 JavaScript 키다. VITE_* 값은 브라우저에 공개되므로 서버 비밀값을 넣지 않는다.

## 관광 데이터 수집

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

## 서비스 접속

| 서비스 | 주소 |
|---|---|
| 로컬 Frontend | http://localhost:5173 |
| 로컬 Backend | http://localhost:8081 |
| 로컬 상태 확인 | http://localhost:8081/actuator/health |
| 로컬 Swagger UI | http://localhost:8081/swagger-ui/index.html |
| 운영 서비스 | https://tripbit.duckdns.org |
| 운영 상태 확인 | https://tripbit.duckdns.org/actuator/health |
