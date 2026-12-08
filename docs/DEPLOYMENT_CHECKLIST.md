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
