# TRIPBIT AWS 배포 및 운영

[메인 README](../README.md) · [개발 환경](DEVELOPMENT.md) · [테스트](TESTING.md)

## 배포 구성

EC2 1대에서 Nginx가 Vue 정적 파일을 제공하고 /api/ 요청을 Spring Boot 8081로 전달한다. 백엔드는 tripbit-backend.service로 실행하며 MySQL·Redis는 Docker 컨테이너로 실행한다. HTTPS 인증서는 Certbot으로 적용한다.

| 위치·설정 | 값 |
|---|---|
| 도메인 | tripbit.duckdns.org |
| 정적 파일 | /var/www/tripbit |
| Nginx 사이트 | /etc/nginx/sites-available/tripbit |
| 백엔드 작업 폴더 | /home/ubuntu/MyRealSsafy/back |
| 서비스 | tripbit-backend |
| API 포트 | 서버 내부 8081 |
| 보안 그룹 | SSH 22는 관리자 IP, HTTP 80·HTTPS 443은 서비스 접근 허용 |

공인 IP가 변경되면 DuckDNS 레코드를 갱신한다. 서버 SSH 키와 DB 비밀번호는 문서에 기록하지 않는다.

## 운영 환경값

| 변수 | 설정 |
|---|---|
| FRONTEND_URL | https://tripbit.duckdns.org |
| AUTH_RESET_PAGE_URL | https://tripbit.duckdns.org/reset-password |
| AUTH_COOKIE_SECURE | true |
| AUTH_REDIS_KEY_PREFIX | 운영 전용 접두어 |
| DB_*, MYSQL_ROOT_PASSWORD | 서버 DB에 맞춘 별도 자격증명 |
| AUTH_JWT_SECRET | 재시작 후에도 유지할 운영 비밀키 |
| AI_CHAT_MODEL / GMS_API_KEY | openai / 유효한 GMS 키 |
| AI_EMBEDDING_MODEL | 문서 검색을 사용할 때 openai, 색인과 모델 권한 확인 |
| MAIL_SMTP_USERNAME / PASSWORD | Gmail 계정·앱 비밀번호. 일반 비밀번호 사용 금지 |
| AUTH_RESET_MAIL_* | SMTP 대신 Resend를 사용할 때 설정 |
| SOCIAL_KAKAO_* / SOCIAL_NAVER_* | 같은 제공자 앱의 키·Secret·HTTPS 콜백 |
| TAGO_* / TOUR_* / KAKAO_REST_API_KEY | 사용하는 외부 기능별 키 |
| MEDIA_STORAGE_DIRECTORY | 백업 가능한 영구 이미지 저장 경로 |
| WEATHER_MONITORING_ENABLED | 외부 날씨 설정과 운영 정책 확인 후 활성화 |

현재 개발용 Redis 컨테이너는 비밀번호를 설정하지 않으므로 REDIS_PASSWORD는 비워 둔다. Redis 인증을 추가할 때에는 컨테이너와 백엔드를 함께 변경한다.

소셜 콜백은 각각 https://tripbit.duckdns.org/api/v1/auth/social/KAKAO/callback 및 /NAVER/callback이다. 제공자 콘솔에도 동일 주소를 등록하고, 카카오 지도 웹 도메인에는 HTTPS 사이트 주소를 등록한다. 관련 이메일 동의항목과 서비스 검수·테스트 계정 상태를 확인한다.

## 빌드·반영·확인

```bash
cd ~/MyRealSsafy/back
./gradlew bootJar --no-daemon
```

프론트는 Node 환경에서 npm ci, VITE_API_BASE_URL=/api/v1 npm run build로 생성한 dist 내용을 /var/www/tripbit에 배치한다. 배포 전 JAR·정적 파일·Nginx 설정을 백업하고 실행 중인 JAR를 교체할 때는 서비스를 먼저 중지한다. .env와 업로드 파일은 빌드 결과에 포함하지 않는다.

```bash
sudo nginx -t
sudo systemctl reload nginx
sudo systemctl restart tripbit-backend
sudo systemctl status tripbit-backend --no-pager -l
sudo journalctl -u tripbit-backend -n 80 --no-pager
curl https://tripbit.duckdns.org/actuator/health
sudo /snap/bin/certbot renew --dry-run
```

서비스 시작 직후에는 아직 8081 포트가 준비되지 않을 수 있다. 잠시 기다린 뒤 health를 다시 확인하고 실패가 계속되면 로그를 점검한다. health UP은 외부 AI·OAuth·메일까지 성공했다는 의미는 아니다.

## 운영 확인 항목

- tripbit-backend와 Docker의 부팅 시 자동 실행, MySQL·Redis 컨테이너 재시작 정책.
- 인증서 자동 갱신, HTTP→HTTPS 전환, 브라우저의 쿠키·CORS·지도 도메인.
- DB 영구 볼륨과 업로드 이미지 별도 백업. Git clone만으로 로컬 데이터가 이전되지는 않는다.
- RAG 문서는 기본 관광지 데이터 이전에 포함되지 않는다. 필요하면 다시 등록·색인한다.
- 프론트 개발 전용 미리보기 계정은 배포 인증에 사용할 수 없다. 실제 회원에 ADMIN 권한을 부여해 테스트한다.
- 빌드 결과만 직접 전송한 경우 Git 소스와 서버 산출물이 달라질 수 있다. 다음 배포 전에 반영한 커밋을 맞춘다.
