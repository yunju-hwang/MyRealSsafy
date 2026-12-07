# MyRealSsafy Redis 설계 명세서

## 1. 문서 정보

| 항목 | 내용 |
|---|---|
| 프로젝트명 | MyRealSsafy |
| 문서명 | Redis 설계 명세서 |
| 파일명 | redis-specification.md |
| 문서 버전 | v1.1 |
| 작성일 | 2026.12.07 |
| 관련 문서 | requirements-v1.1.md |
| 관련 문서 | functional-specification-v1.1.md |
| 관련 문서 | database-v1.1.md |
| 기술 스택 | Spring Boot, Spring Data Redis, Lettuce |
| 데이터 저장 형식 | String, JSON |
| 주요 활용 영역 | JWT 인증, 날씨 모니터링, 캐싱, 동시성 제어 |

---

## 2. Redis 도입 목적

### 2.1 인증 및 세션 관리

- JWT Refresh Token의 서버 측 저장 및 검증
- Access Token 재발급
- Refresh Token Rotation
- 로그아웃 시 Refresh Token 폐기
- 비밀번호 변경 및 회원 탈퇴 시 인증 세션 무효화
- 비밀번호 재설정 인증정보의 임시 저장

### 2.2 능동형 AI 여행 플래너

- 이전 날씨 예보 저장
- 최신 예보와 이전 예보 비교
- 강수확률 위험 감지
- 동일 날씨 위험에 대한 중복 AI 제안 방지
- 외부 날씨 API 호출 횟수 감소
- 스케줄러 중복 실행 방지

### 2.3 저장소 분리 원칙

MySQL은 서비스의 영구적인 비즈니스 데이터를 저장한다.

Redis는 유효기간이 존재하거나 재생성할 수 있는 임시 데이터를 저장한다.

Redis에만 저장된 정보가 유실되더라도 여행 계획, AI 변경 제안, 방문 기록, 보상, 여행섬 및 여행 일기는 유실되지 않아야 한다.

---

## 3. 확정 비즈니스 정책

| 정책 항목 | 확정값 |
|---|---|
| Refresh Token 저장소 | Redis |
| 이전 날씨 예보 저장소 | Redis |
| 날씨 모니터링 주기 | 1시간 |
| 날씨 모니터링 시작 | 여행 시작 3일 전 |
| 날씨 모니터링 종료 | 여행 종료일 또는 여행 완료 시점 |
| 강수확률 변경 검토 기준 | 70% 이상 |
| AI 일정 변경 | 사용자 승인 후 반영 |
| 챗봇 이용 권한 | 로그인 회원 |

모니터링 종료 조건의 구체적인 처리 방식은 본 문서에서 제안하는 구현 기준이다.

---

## 4. Redis Key 설계 규칙

### 4.1 기본 구조

```text
myrealssafy:{domain}:{resource}:{identifier}
```

### 4.2 환경별 Key 분리

```text
myrealssafy:local:auth:refresh:101:session01
myrealssafy:dev:auth:refresh:101:session01
myrealssafy:prod:auth:refresh:101:session01
```

환경별 Redis 인스턴스를 분리하는 것을 우선으로 하며, Key Prefix도 환경별로 구분한다.

### 4.3 Key 작성 원칙

- 소문자 영문을 사용한다.
- 계층 구분에는 콜론을 사용한다.
- 복수 식별자는 일정한 순서로 작성한다.
- 이메일, 비밀번호, 원본 JWT 등 민감한 정보를 Key에 포함하지 않는다.
- 임시 데이터에는 TTL을 설정한다.
- 운영 환경에서 KEYS 명령어를 사용하지 않는다.
- 대량 Key 탐색이 필요한 경우 SCAN을 사용한다.

---

## 5. Redis Key 전체 명세

| ID | Key 패턴 | 자료형 | TTL 제안 | 용도 |
|---|---|---|---|---|
| RED-001 | auth:refresh:{memberId}:{sessionId} | String(JSON) | 7일 | Refresh Token 검증 |
| RED-002 | auth:sessions:{memberId} | Set | 세션 수명 이상 | 회원별 세션 목록 |
| RED-003 | auth:reset:{tokenHash} | String(JSON) | 10분 | 비밀번호 재설정 |
| RED-004 | weather:forecast:{locationKey} | String(JSON) | 30분 | 날씨 API 캐시 |
| RED-005 | weather:previous:{planId}:{itemId} | String(JSON) | 48시간 | 이전 예보 |
| RED-006 | weather:risk:{planId}:{itemId} | String(JSON) | 48시간 | 위험 감지 상태 |
| RED-007 | lock:scheduler:weather-monitor | String | 30분 | 스케줄러 실행 잠금 |
| RED-008 | lock:weather:{planId} | String | 5분 | 계획별 중복 처리 방지 |

위 Key에는 공통 프로젝트 및 환경 Prefix가 생략되어 있다.

세션 목록의 TTL은 활성 세션의 만료 시각보다 짧아지지 않도록 관리한다.

잠금 TTL은 작업 수행 시간에 따라 안전하게 연장할 수 있어야 한다.

---

## 6. JWT 인증 설계

### 6.1 토큰 정책

| 항목 | 설계값 |
|---|---|
| Access Token 유효기간 | 30분 |
| Refresh Token 유효기간 | 7일 |
| Access Token 전달 방식 | Authorization Bearer Header |
| Refresh Token 전달 방식 | HttpOnly Cookie |
| Refresh Token 저장 방식 | 토큰 해시 저장 |
| 토큰 재발급 | Refresh Token Rotation |
| 다중 로그인 | 세션별 토큰 관리 |

토큰 유효기간과 다중 로그인 정책은 구현 제안이다.

### 6.2 Refresh Token 저장

#### Key

```text
myrealssafy:prod:auth:refresh:101:session01
```

#### Value

```json
{
  "memberId": 101,
  "sessionId": "session01",
  "tokenHash": "sha256-hash-value",
  "issuedAt": "2026-12-07T10:00:00+09:00",
  "expiresAt": "2026-12-14T10:00:00+09:00"
}
```

#### TTL

```text
604800 seconds
```

Refresh Token 원본은 Redis에 저장하지 않는다.

JWT의 서명 및 만료 검증 이후 서버에 저장된 토큰 해시를 비교한다.

### 6.3 회원별 세션 목록

#### Key

```text
myrealssafy:prod:auth:sessions:101
```

#### Value

```text
session01
session02
session03
```

회원별 활성 세션을 관리한다.

비밀번호 변경 및 회원 탈퇴 시 모든 Refresh Token을 폐기하는 데 활용한다.

만료된 세션 식별자는 조회 및 갱신 과정에서 정리한다.

### 6.4 로그인 처리 흐름

```mermaid
sequenceDiagram
    participant C as Vue Client
    participant S as Spring Boot
    participant M as MySQL
    participant R as Redis

    C->>S: 로그인 요청
    S->>M: 회원정보 조회
    M-->>S: 회원정보 반환
    S->>S: 비밀번호 검증
    S->>S: Access/Refresh Token 생성
    S->>R: Refresh Token 해시 및 세션 저장
    R-->>S: 저장 성공
    S-->>C: Access Token + Refresh Cookie
```

#### 처리 정책

1. 회원정보를 조회한다.
2. BCrypt 등 안전한 비밀번호 해시 검증을 수행한다.
3. 고유한 세션 식별자를 생성한다.
4. Access Token과 Refresh Token을 발급한다.
5. Refresh Token 해시를 Redis에 저장한다.
6. 세션 목록에 세션 식별자를 등록한다.
7. Redis 저장 성공 이후 토큰을 반환한다.

Redis 저장에 실패한 경우 정상 로그인 응답을 반환하지 않는다.

### 6.5 Refresh Token 재발급

#### API

```http
POST /api/v1/auth/refresh
```

#### 처리 순서

1. HttpOnly Cookie에서 Refresh Token을 추출한다.
2. JWT 서명 및 만료 시각을 검증한다.
3. 토큰 유형이 Refresh Token인지 확인한다.
4. 회원 ID와 세션 ID를 추출한다.
5. Redis에서 해당 세션의 토큰 해시를 조회한다.
6. 전달된 토큰의 해시와 저장된 해시를 비교한다.
7. 새로운 Access Token과 Refresh Token을 생성한다.
8. 기존 Refresh Token을 새로운 토큰 해시로 교체한다.
9. 새로운 토큰을 반환한다.

토큰 비교와 교체는 Redis Lua Script 등을 이용하여 원자적으로 수행한다.

### 6.6 Refresh Token Rotation

```text
기존 Refresh Token A
        ↓
Redis 저장값 검증
        ↓
새로운 Refresh Token B 생성
        ↓
Redis 저장값 A → B 교체
        ↓
기존 Refresh Token A 사용 불가
```

동일 Refresh Token을 이용한 동시 재발급 요청은 하나만 성공하도록 처리한다.

프론트엔드는 여러 API 요청에서 동시에 Access Token 만료가 발생하는 경우 하나의 재발급 요청만 수행하고 나머지 요청은 결과를 기다리도록 구현한다.

이미 교체된 토큰이 다시 전달되는 경우 재사용 위험을 고려하여 해당 세션을 폐기하는 정책을 적용할 수 있다.

### 6.7 로그아웃

#### API

```http
POST /api/v1/auth/logout
```

#### 처리 정책

- 해당 세션의 Refresh Token Key를 삭제한다.
- 회원별 세션 목록에서 해당 세션을 제거한다.
- Refresh Token Cookie를 만료시킨다.
- 프론트엔드에 저장된 Access Token을 제거한다.

별도의 Access Token Blacklist를 적용하지 않는 경우 이미 발급된 Access Token은 만료 시점까지 유효할 수 있다.

즉시 Access Token 폐기가 필요한 경우 Blacklist 또는 세션 유효성 검증 정책을 추가로 결정한다.

### 6.8 비밀번호 변경 및 회원 탈퇴

- 회원별 활성 세션 목록을 조회한다.
- 모든 Refresh Token Key를 삭제한다.
- 회원별 세션 목록을 삭제한다.
- 클라이언트의 인증정보를 초기화한다.
- 재로그인을 요구한다.

회원 탈퇴 이후 기존 Access Token으로 보호된 기능을 사용할 수 없도록 회원 활성 상태 검증 정책을 적용한다.

---

## 7. 비밀번호 재설정 인증 설계

### 7.1 Key

```text
myrealssafy:prod:auth:reset:{tokenHash}
```

### 7.2 Value

```json
{
  "memberId": 101,
  "purpose": "PASSWORD_RESET",
  "createdAt": "2026-12-07T10:00:00+09:00"
}
```

### 7.3 TTL

```text
600 seconds
```

### 7.4 처리 정책

- 암호학적으로 안전한 무작위 재설정 토큰을 생성한다.
- 사용자에게 이메일로 재설정 링크를 전달한다.
- Redis에는 원본 토큰 대신 해시를 Key로 저장한다.
- 재설정 토큰은 일회용으로 관리한다.
- 토큰 소비는 원자적으로 처리한다.
- 비밀번호 변경 완료 후 기존 인증 세션을 폐기한다.
- 만료되거나 이미 사용된 토큰은 사용할 수 없다.
- 계정 존재 여부가 외부에 노출되지 않도록 응답을 구성한다.
- 반복 요청에 대한 횟수 제한을 적용한다.

Redis 토큰 소비 이후 MySQL 비밀번호 변경에 실패하는 경우 재설정 토큰을 재발급받도록 처리하는 것을 기본안으로 한다.

---

## 8. 날씨 모니터링 설계

### 8.1 목적

여행 예정 관광지의 날씨 변화를 주기적으로 확인하고, 강수확률이 위험 기준에 도달한 경우 AI를 이용한 대체 여행 일정 생성을 검토한다.

실제 여행 일정은 사용자 승인 이전까지 변경하지 않는다.

### 8.2 모니터링 주기

```text
매시간 0분
```

Spring Scheduler 설정 예시:

```java
@Scheduled(
    cron = "0 0 * * * *",
    zone = "Asia/Seoul"
)
public void monitorTravelWeather() {
    weatherMonitoringService.monitor();
}
```

### 8.3 모니터링 대상

다음 조건을 모두 만족하는 여행 계획을 조회한다.

- 여행 시작일이 현재 날짜로부터 3일 이내이거나 여행이 진행 중이다.
- 여행 종료일이 지나지 않았다.
- 여행이 취소되거나 완료되지 않았다.
- 방문 예정 관광지가 존재한다.
- 방문 예정 시각이 지나지 않았다.
- 관광지 좌표가 유효하다.

실제 조회에 사용하는 여행 계획 상태 코드는 기존 ERD 및 API 명세서와 일치시킨다.

### 8.4 모니터링 제외 대상

- 방문 완료 일정
- 방문 생략 일정
- 방문 예정 시간이 이미 지난 일정
- 취소 또는 완료된 여행 계획
- 방문 예정 시간이 설정되지 않은 일정
- 날씨 API 예보 제공 범위를 벗어난 일정
- 유효한 관광지 좌표가 없는 일정

---

## 9. 외부 날씨 API 캐싱

### 9.1 목적

여러 회원이 동일하거나 인접한 지역을 여행할 때 중복 날씨 API 호출을 줄인다.

### 9.2 Key

```text
myrealssafy:prod:weather:forecast:{locationKey}
```

예시:

```text
myrealssafy:prod:weather:forecast:35.16:129.16
```

locationKey는 관광지 좌표를 일정한 기준으로 정규화한 값이다.

좌표 소수점 둘째 자리 단위 정규화는 구현 제안이며, 실제 예보 정확도와 API 호출량을 고려하여 결정한다.

### 9.3 Value

```json
{
  "latitude": 35.16,
  "longitude": 129.16,
  "provider": "OPEN_WEATHER_MAP",
  "fetchedAt": "2026-12-18T10:00:00+09:00",
  "forecasts": [
    {
      "forecastAt": "2026-12-20T12:00:00+09:00",
      "temperature": 12.5,
      "precipitationProbability": 80,
      "weatherCode": "RAIN"
    },
    {
      "forecastAt": "2026-12-20T15:00:00+09:00",
      "temperature": 13.1,
      "precipitationProbability": 65,
      "weatherCode": "CLOUDS"
    }
  ]
}
```

### 9.4 TTL

```text
1800 seconds
```

### 9.5 조회 정책

```text
날씨 조회 요청
    ↓
Redis Cache 조회
    ↓
Cache Hit → 저장된 예보 반환
    ↓
Cache Miss → 외부 날씨 API 호출
    ↓
응답 정규화 및 Redis 저장
    ↓
날씨 예보 반환
```

### 9.6 데이터 정규화

외부 API 응답을 서비스 내부 공통 DTO로 변환한다.

강수확률이 0~1 범위로 제공되는 경우 0~100 범위로 변환한다.

```text
0.8 → 80%
0.7 → 70%
0.3 → 30%
```

외부 API의 강수확률 단위를 확인하지 않고 직접 70과 비교하지 않는다.

### 9.7 예보 시각 매칭

- 관광지 방문 날짜와 방문 예정 시간을 결합한다.
- Asia/Seoul 시간대를 기준으로 방문 시각을 계산한다.
- 외부 API의 예보 시간대와 일치하도록 변환한다.
- 방문 예정 시간과 대응되는 예보 구간을 조회한다.
- 이전 예보와 최신 예보는 동일한 예보 대상 시각을 기준으로 비교한다.
- 예보가 제공되지 않는 경우 임의로 강수확률을 생성하지 않는다.

3시간 단위 예보를 사용하는 경우 방문 예정 시각이 포함되는 예보 구간을 기준으로 판단하는 방식을 기본안으로 한다.

---

## 10. 이전 날씨 예보 저장

### 10.1 목적

이전 모니터링 시점의 날씨 예보와 현재 모니터링 시점의 예보를 비교한다.

### 10.2 Key

```text
myrealssafy:prod:weather:previous:{planId}:{itemId}
```

예시:

```text
myrealssafy:prod:weather:previous:201:301
```

### 10.3 Value

```json
{
  "planId": 201,
  "itemId": 301,
  "attractionId": 101,
  "planVersion": 3,
  "visitAt": "2026-12-20T12:00:00+09:00",
  "forecastAt": "2026-12-20T12:00:00+09:00",
  "precipitationProbability": 30,
  "weatherCode": "CLOUDS",
  "fetchedAt": "2026-12-18T09:00:00+09:00"
}
```

### 10.4 TTL

```text
172800 seconds
```

48시간을 기본 TTL로 설정하고 정상적인 모니터링이 완료될 때 갱신한다.

여행 계획이 삭제되거나 방문 일정이 제거된 경우 관련 Key를 정리한다.

### 10.5 이전 예보 비교 조건

다음 정보가 동일하거나 유효하게 대응되는 경우에만 비교한다.

- 여행 일정 ID
- 관광지 ID
- 방문 예정 시각
- 예보 대상 시각

관광지 또는 방문 예정 시간이 변경된 경우 이전 예보와 직접 비교하지 않고 새로운 기준 예보를 저장한다.

여행 계획 버전은 제안의 유효성 검증 및 변경 감지에 활용한다.

### 10.6 갱신 정책

- 외부 API 조회 성공 시에만 최신 예보로 갱신한다.
- 이전 예보를 먼저 조회한 후 최신 예보와 비교한다.
- 날씨 위험 판단 및 필요한 제안 저장이 완료된 이후 최신 예보를 이전 예보로 저장한다.
- 외부 API 오류 발생 시 기존 예보를 정상 예보로 덮어쓰지 않는다.
- 동일한 외부 API 응답을 새로운 예보 변경으로 반복 처리하지 않는다.

---

## 11. 강수확률 위험 판단

### 11.1 위험 기준

```text
현재 강수확률 >= 70%
```

70%는 강수확률의 절대 기준이며, 이전 예보 대비 70%p 증가를 의미하지 않는다.

### 11.2 위험 판단표

| 이전 예보 | 최신 예보 | 위험 상태 | 처리 |
|---:|---:|---|---|
| 없음 | 30% | NORMAL | 기준 예보 저장 |
| 없음 | 80% | RAIN_RISK | 최초 위험 검토 |
| 30% | 60% | NORMAL | 예보 갱신 |
| 30% | 70% | RAIN_RISK | 신규 위험 검토 |
| 50% | 85% | RAIN_RISK | 신규 위험 검토 |
| 75% | 90% | RAIN_RISK | 기존 위험 상태 확인 |
| 80% | 40% | NORMAL | 위험 상태 해제 |
| 40% | 85% | RAIN_RISK | 새로운 위험 구간 검토 |

이전 예보가 없는 최초 조회에서도 강수확률이 70% 이상인 경우 위험 검토를 수행한다.

### 11.3 관광지 실내외 분류

| 분류 | 위험 판단 정책 |
|---|---|
| INDOOR | 기본적으로 변경 대상에서 제외 |
| OUTDOOR | 강수확률 기준 충족 시 변경 검토 |
| MIXED | 관광지 특성을 고려하여 변경 검토 |
| UNKNOWN | 날씨 영향 여부를 확인할 수 없음을 표시 |

실내외 분류에 따른 구체적인 처리 정책은 본 문서의 구현 제안이다.

---

## 12. 날씨 위험 상태 관리

### 12.1 목적

동일한 강수 위험이 여러 시간 지속되는 경우 AI 변경 제안이 매시간 생성되는 문제를 방지한다.

### 12.2 Key

```text
myrealssafy:prod:weather:risk:{planId}:{itemId}
```

### 12.3 Value

```json
{
  "planId": 201,
  "itemId": 301,
  "attractionId": 101,
  "visitAt": "2026-12-20T12:00:00+09:00",
  "riskType": "RAIN",
  "riskStatus": "RAIN_RISK",
  "riskEpisodeId": "episode-uuid",
  "processingStatus": "SUGGESTED",
  "firstDetectedAt": "2026-12-18T10:00:00+09:00",
  "lastDetectedAt": "2026-12-18T11:00:00+09:00",
  "lastProbability": 85,
  "suggestionId": 501,
  "baseVersion": 3
}
```

### 12.4 TTL

```text
172800 seconds
```

정상적인 모니터링이 지속되는 동안 TTL을 갱신한다.

### 12.5 위험 상태

| 상태 | 설명 |
|---|---|
| NORMAL | 강수확률 위험 기준 미충족 |
| RAIN_RISK | 강수확률 위험 기준 충족 |

### 12.6 처리 상태

| 상태 | 설명 |
|---|---|
| DETECTED | 위험 감지 완료 |
| PROCESSING | AI 변경 제안 생성 중 |
| SUGGESTED | 변경 제안 생성 완료 |
| FAILED | 변경 제안 생성 실패 |
| NO_ALTERNATIVE | 유효한 대체 관광지 없음 |

### 12.7 위험 구간 관리

위험 기준 미충족 상태에서 충족 상태로 변경되면 새로운 riskEpisodeId를 생성한다.

강수확률이 70% 이상으로 유지되는 동안 동일한 위험 구간 식별값을 사용한다.

```text
30% → 80% : 위험 구간 A 생성
80% → 90% : 위험 구간 A 유지
90% → 75% : 위험 구간 A 유지
75% → 40% : 위험 구간 A 종료
40% → 85% : 위험 구간 B 생성
```

Redis 위험 상태가 유실된 경우 MySQL의 기존 AI 변경 제안 및 판단 근거를 조회하여 중복 제안 여부를 확인한다.

기존 위험 구간의 연속 여부를 확실히 판단할 수 없는 경우 기존 제안이 있는 상태에서 새로운 알림을 자동으로 반복 생성하지 않는다.

### 12.8 사용자 거절 처리

사용자가 AI 변경 제안을 거절한 경우 동일 위험 구간 및 동일 여행 계획 버전에 대해 새로운 제안을 반복 생성하지 않는다.

다음과 같은 경우 새로운 변경 검토를 수행할 수 있다.

- 강수 위험이 해제된 후 다시 발생한 경우
- 사용자가 여행 일정을 변경한 경우
- 기존 제안과 다른 일정에 새로운 위험이 발생한 경우

---

## 13. AI 변경 제안 중복 방지

### 13.1 중복 방지 식별값

```text
SHA-256(
    planId
    + baseVersion
    + sortedAffectedItems
    + riskType
    + riskEpisodeIds
)
```

각 항목은 구분자가 있는 정규화된 형식으로 결합한다.

변경 대상 일정과 해당 위험 구간 식별값을 일정한 순서로 정렬하여 동일한 위험에 대해 동일한 식별값을 생성한다.

### 13.2 중복 방지 계층

| 계층 | 처리 방식 |
|---|---|
| Redis | 계획별 처리 잠금 |
| Redis | 위험 상태 및 제안 처리 상태 |
| MySQL | deduplication_key UNIQUE |
| Service | 기존 제안 상태 및 여행 계획 버전 검증 |

Redis만으로 중복 방지를 보장하지 않는다.

MySQL의 UNIQUE 제약조건을 최종적인 중복 방지 수단으로 활용한다.

### 13.3 제안 저장 순서

1. Redis에서 위험 상태를 확인한다.
2. MySQL에서 기존 변경 제안을 확인한다.
3. 외부 AI 및 관광지 추천 도구를 호출한다.
4. AI 응답의 유효성을 검증한다.
5. 현재 여행 계획 버전을 다시 확인한다.
6. MySQL에 AI 변경 제안과 알림을 저장한다.
7. MySQL 트랜잭션을 커밋한다.
8. Redis 위험 상태를 SUGGESTED로 갱신한다.
9. 최신 예보를 이전 예보로 저장한다.

MySQL 저장 이후 Redis 갱신이 실패한 경우 다음 실행에서 기존 제안을 조회하여 상태를 복구한다.

---

## 14. 능동형 AI 여행 플래너 처리 흐름

```mermaid
flowchart TD
    A[1시간마다 Scheduler 실행] --> B[실행 잠금 획득]
    B --> C[모니터링 대상 여행 계획 조회]
    C --> D[미방문 관광지 조회]
    D --> E[최신 날씨 예보 조회]
    E --> F[Redis 이전 예보 조회]
    F --> G{강수확률 70% 이상?}

    G -->|아니오| H[위험 상태 해제]
    G -->|예| I[실내외 관광지 분류 확인]

    I --> J{일정 변경 검토 대상?}
    J -->|아니오| K[예보 갱신]
    J -->|예| L[Redis 위험 상태 확인]

    L --> M{기존 제안 존재?}
    M -->|예| K
    M -->|아니오| N[AI 대체 일정 생성]

    N --> O[AI 응답 검증]
    O --> P[MySQL 제안 및 알림 저장]
    P --> Q[Redis 위험 상태 갱신]

    Q --> K
    H --> K
    K --> R[다음 일정 처리]
```

---

## 15. Scheduler 동시성 제어

### 15.1 스케줄러 실행 잠금

#### Key

```text
myrealssafy:prod:lock:scheduler:weather-monitor
```

#### Value

```text
고유한 실행 식별값 UUID
```

#### 잠금 획득 예시

```text
SET key executionId NX EX 1800
```

#### 처리 정책

- 잠금 획득에 성공한 인스턴스만 스케줄러를 실행한다.
- 잠금 획득에 실패한 인스턴스는 해당 실행을 건너뛴다.
- 작업이 완료되면 잠금을 해제한다.
- 잠금 소유자와 실행 식별값이 일치하는 경우에만 잠금을 삭제한다.
- 잠금 만료 이전에 작업이 완료되지 않으면 소유권을 확인한 후 TTL을 연장한다.
- 잠금 소유권을 상실한 경우 신규 작업 시작을 중단한다.

### 15.2 계획별 처리 잠금

#### Key

```text
myrealssafy:prod:lock:weather:{planId}
```

#### 목적

동일 여행 계획에 대한 날씨 변경 제안이 동시에 생성되는 것을 방지한다.

#### TTL

```text
300 seconds
```

AI 호출 시간이 길어지는 경우 잠금 만료 시간을 안전하게 연장한다.

### 15.3 잠금 해제

단순 DEL 명령으로 잠금을 해제하지 않는다.

Lua Script를 이용하여 잠금 소유권을 확인한 후 삭제한다.

```lua
if redis.call("get", KEYS[1]) == ARGV[1] then
    return redis.call("del", KEYS[1])
else
    return 0
end
```

Redis 잠금은 중복 실행 가능성을 줄이기 위한 수단이다.

잠금 만료 및 네트워크 장애가 발생할 수 있으므로 MySQL 버전 검증과 UNIQUE 제약조건을 함께 사용한다.

---

## 16. Spring Boot 기술 구성

### 16.1 의존성

```groovy
implementation 'org.springframework.boot:spring-boot-starter-data-redis'
```

Spring Boot의 기본 Redis 클라이언트인 Lettuce를 활용한다.

### 16.2 application.yml 설정 예시

```yaml
spring:
  data:
    redis:
      host: ${REDIS_HOST:localhost}
      port: ${REDIS_PORT:6379}
      password: ${REDIS_PASSWORD:}
      timeout: 3s
      connect-timeout: 3s

app:
  redis:
    key-prefix: ${REDIS_KEY_PREFIX:myrealssafy:local}

  auth:
    access-token-ttl: 30m
    refresh-token-ttl: 7d
    password-reset-ttl: 10m

  weather:
    monitoring-cron: "0 0 * * * *"
    monitoring-start-days: 3
    precipitation-threshold: 70
    forecast-cache-ttl: 30m
    previous-forecast-ttl: 48h
    risk-state-ttl: 48h
    scheduler-lock-ttl: 30m
    plan-lock-ttl: 5m
```

app 하위 설정은 프로젝트에서 ConfigurationProperties를 통해 직접 바인딩하는 사용자 정의 설정이다.

실제 Scheduler 어노테이션도 설정값을 참조하도록 구현한다.

### 16.3 직렬화 방식

- Key: String
- 일반 Value: JSON String
- 세션 목록: Redis Set
- 실행 잠금: String

StringRedisTemplate과 ObjectMapper를 활용하는 방식을 기본안으로 한다.

Java 기본 직렬화에 의존하지 않는다.

---

## 17. 백엔드 패키지 구성

```text
com.ssafy.myrealssafy
├── global
│   ├── config
│   │   └── RedisConfig.java
│   └── redis
│       ├── RedisKeyGenerator.java
│       ├── RedisLockManager.java
│       └── RedisProperties.java
│
├── auth
│   ├── service
│   │   ├── AuthService.java
│   │   └── TokenService.java
│   ├── repository
│   │   ├── RefreshTokenRepository.java
│   │   └── PasswordResetRepository.java
│   └── dto
│       └── RefreshTokenData.java
│
├── weather
│   ├── client
│   │   └── WeatherApiClient.java
│   ├── config
│   │   └── WeatherProperties.java
│   ├── scheduler
│   │   └── WeatherMonitoringScheduler.java
│   ├── service
│   │   ├── WeatherService.java
│   │   ├── WeatherMonitoringService.java
│   │   └── WeatherRiskService.java
│   ├── repository
│   │   ├── WeatherCacheRepository.java
│   │   ├── PreviousForecastRepository.java
│   │   └── WeatherRiskRepository.java
│   └── dto
│       ├── WeatherForecastData.java
│       ├── PreviousForecastData.java
│       └── WeatherRiskData.java
│
└── ai
    └── service
        ├── AiPlannerService.java
        └── AiPlanSuggestionService.java
```

클래스명과 패키지 구조는 구현 기준안이며 기존 프로젝트 패키지 구조에 맞춰 조정할 수 있다.

### 17.1 클래스별 책임

| 클래스 | 책임 |
|---|---|
| RedisConfig | Redis 연결 및 공통 설정 |
| RedisKeyGenerator | Key 생성 규칙 관리 |
| RedisLockManager | 잠금 획득, 연장, 해제 |
| RefreshTokenRepository | Refresh Token 저장 및 조회 |
| PasswordResetRepository | 재설정 토큰 관리 |
| WeatherApiClient | 외부 날씨 API 호출 |
| WeatherService | 날씨 조회 및 캐싱 |
| WeatherCacheRepository | 날씨 API 캐시 관리 |
| PreviousForecastRepository | 이전 날씨 예보 관리 |
| WeatherRiskRepository | 위험 감지 상태 관리 |
| WeatherRiskService | 강수 위험 판단 |
| WeatherMonitoringScheduler | 1시간 주기 실행 |
| WeatherMonitoringService | 모니터링 전체 흐름 제어 |
| AiPlanSuggestionService | 변경 제안 생성 및 저장 |

---

## 18. Docker 기반 Redis 실행

### 18.1 로컬 개발용 docker-compose 예시

```yaml
services:
  redis:
    image: redis:7-alpine
    container_name: myrealssafy-redis
    restart: unless-stopped

    ports:
      - "127.0.0.1:6379:6379"

    command:
      - redis-server
      - --appendonly
      - "yes"

    volumes:
      - redis-data:/data

    healthcheck:
      test: ["CMD", "redis-cli", "ping"]
      interval: 10s
      timeout: 3s
      retries: 5

volumes:
  redis-data:
```

위 설정은 로컬 개발용 예시이다.

운영 환경에서는 Redis 포트를 외부에 공개하지 않고 인증, 접근 제어, 네트워크 격리 및 필요한 경우 TLS를 적용한다.

### 18.2 실행 명령어

```bash
docker compose up -d redis
```

### 18.3 연결 확인

```bash
docker exec -it myrealssafy-redis redis-cli ping
```

정상 응답:

```text
PONG
```

### 18.4 Key 조회

```bash
docker exec -it myrealssafy-redis redis-cli
```

```redis
SCAN 0 MATCH myrealssafy:local:* COUNT 100
```

### 18.5 TTL 확인

```redis
TTL myrealssafy:local:auth:refresh:101:session01
```

### 18.6 데이터 확인

```redis
GET myrealssafy:local:weather:previous:201:301
```

운영 환경에서는 인증 관련 데이터 및 민감한 정보의 무단 조회를 제한한다.

---

## 19. 장애 대응 정책

### 19.1 Redis 장애

| 기능 | 장애 시 처리 |
|---|---|
| 로그인 | 인증 세션 저장 실패 시 503 반환 |
| Access Token 재발급 | 재발급 중단 및 503 반환 |
| 로그아웃 | 서버 세션 폐기 실패를 명시하고 재시도 처리 |
| 비밀번호 재설정 | 인증 처리 중단 |
| 일반 관광지 조회 | MySQL 기반 조회 유지 |
| 여행 계획 조회 | MySQL 기반 조회 유지 |
| 날씨 모니터링 | 안전하게 실행 중단 |
| AI 변경 제안 조회 | MySQL 기반 조회 유지 |
| GPS 방문 인증 | MySQL 트랜잭션 기반 처리 유지 |
| 여행섬 조회 및 저장 | MySQL 기반 처리 유지 |

기존 Access Token으로 일반 기능을 이용할 수 있는지는 회원 활성 상태 및 세션 검증 정책에 따라 결정한다.

### 19.2 외부 날씨 API 장애

- 외부 API 오류를 기록한다.
- 기존 예보를 잘못된 값으로 덮어쓰지 않는다.
- 최신 예보를 확인할 수 없는 상태에서 신규 변경 제안을 생성하지 않는다.
- 제한된 재시도 이후 다음 모니터링 주기에 다시 조회한다.
- 오래된 예보를 최신 예보인 것처럼 제공하지 않는다.

### 19.3 AI API 장애

- 위험 감지 상태를 유지한다.
- 처리 상태를 FAILED로 기록한다.
- 실제 여행 일정은 변경하지 않는다.
- 실패한 AI 제안의 재시도 횟수를 제한한다.
- 정상적인 대체 관광지를 찾지 못한 경우 NO_ALTERNATIVE로 관리한다.

### 19.4 Redis 데이터 유실

- Refresh Token 검증이 불가능한 회원은 재로그인하도록 처리한다.
- 날씨 예보는 외부 API를 이용하여 다시 수집한다.
- 위험 상태는 MySQL의 기존 AI 제안 및 판단 근거를 활용하여 복구한다.
- 이미 저장된 여행 계획과 AI 변경 제안은 유지한다.
- 중복 방지 제약조건은 MySQL에서 유지한다.

### 19.5 Redis 영속성

개발 및 운영 환경에서 AOF 활성화를 고려한다.

Redis 영속성은 장애 복구를 보조하기 위한 수단이며, 모든 Redis 데이터의 무손실을 보장하지 않는다.

### 19.6 메모리 관리

인증 토큰과 날씨 캐시를 동일 Redis 인스턴스에서 관리하는 경우 캐시 증가로 인해 인증 토큰이 임의로 제거되지 않도록 주의한다.

초기에는 noeviction 정책과 메모리 사용량 모니터링을 권장한다.

서비스 규모가 증가하면 인증 저장소와 날씨 캐시 저장소를 별도 Redis 인스턴스로 분리할 수 있다.

---

## 20. 보안 정책

- Redis 외부 포트 공개 금지
- 운영 환경 Redis 인증 적용
- 환경변수 기반 비밀번호 관리
- Refresh Token 원본 저장 금지
- 민감한 인증정보 로그 출력 금지
- 비밀번호 재설정 토큰 일회성 보장
- 모든 임시 데이터 TTL 관리
- 인증 Key와 날씨 Key Prefix 분리
- Redis 관리 명령어 접근 제한
- 운영 환경 FLUSHALL 및 FLUSHDB 사용 제한
- HTTPS 기반 인증 통신
- Refresh Token Cookie의 HttpOnly, Secure 적용
- 서비스 배포 구조에 적합한 SameSite 및 CSRF 방어 정책 적용

---

## 21. 테스트 시나리오

### 21.1 인증 테스트

| 테스트 ID | 테스트 항목 | 기대 결과 |
|---|---|---|
| RED-TC-001 | 로그인 성공 | Refresh Token 해시 저장 |
| RED-TC-002 | 토큰 TTL 확인 | 설정된 유효기간 적용 |
| RED-TC-003 | 정상 토큰 재발급 | 새 토큰 발급 |
| RED-TC-004 | 이전 토큰 재사용 | 재발급 거부 |
| RED-TC-005 | 동시 재발급 요청 | 하나의 요청만 성공 |
| RED-TC-006 | 만료된 토큰 사용 | 인증 실패 |
| RED-TC-007 | 로그아웃 | 해당 세션 삭제 |
| RED-TC-008 | 비밀번호 변경 | 기존 Refresh Token 폐기 |
| RED-TC-009 | 회원 탈퇴 | 모든 세션 폐기 |
| RED-TC-010 | Redis 연결 실패 | 인증 저장 실패 처리 |
| RED-TC-011 | 재설정 토큰 재사용 | 인증 실패 |

### 21.2 날씨 테스트

| 테스트 ID | 테스트 항목 | 기대 결과 |
|---|---|---|
| RED-TC-012 | 최초 예보 30% | 기준 예보 저장 |
| RED-TC-013 | 최초 예보 80% | 위험 검토 |
| RED-TC-014 | 30%에서 69% 변경 | 변경 제안 미생성 |
| RED-TC-015 | 30%에서 70% 변경 | 위험 감지 |
| RED-TC-016 | 75%에서 90% 변경 | 동일 위험 구간 유지 |
| RED-TC-017 | 80%에서 40% 변경 | 위험 해제 |
| RED-TC-018 | 위험 해제 후 85% | 신규 위험 검토 |
| RED-TC-019 | 실내 관광지 강수확률 90% | 기본 변경 대상 제외 |
| RED-TC-020 | 방문 완료 관광지 | 모니터링 제외 |
| RED-TC-021 | 여행 시작 4일 전 | 모니터링 제외 |
| RED-TC-022 | 여행 시작 3일 전 | 모니터링 대상 포함 |
| RED-TC-023 | 날씨 캐시 존재 | 외부 API 호출 생략 |
| RED-TC-024 | 날씨 캐시 만료 | 외부 API 재호출 |
| RED-TC-025 | 외부 API 실패 | 기존 예보 유지 |
| RED-TC-026 | 방문 예정 시간 변경 | 기준 예보 재설정 |
| RED-TC-027 | 서로 다른 예보 시각 비교 | 직접 비교 방지 |

### 21.3 동시성 및 장애 테스트

| 테스트 ID | 테스트 항목 | 기대 결과 |
|---|---|---|
| RED-TC-028 | Scheduler 동시 실행 | 하나의 인스턴스만 잠금 획득 |
| RED-TC-029 | 동일 여행 계획 동시 처리 | 중복 제안 방지 |
| RED-TC-030 | 잠금 소유자 불일치 | 잠금 삭제 거부 |
| RED-TC-031 | 잠금 TTL 만료 | 후속 작업에서 소유권 확인 |
| RED-TC-032 | AI 제안 생성 실패 | 위험 상태 유지 및 실패 기록 |
| RED-TC-033 | MySQL 저장 성공 후 Redis 실패 | 기존 제안 조회 후 복구 |
| RED-TC-034 | Redis 위험 상태 유실 | MySQL 제안 기준 중복 확인 |
| RED-TC-035 | AI 제안 거절 후 동일 위험 | 반복 제안 미생성 |
| RED-TC-036 | AI 제안 생성 중 계획 수정 | 이전 버전 제안 적용 제한 |

---

## 22. 구현 우선순위

| 단계 | 기능 | 우선순위 |
|---|---|---|
| 1 | Redis 설치 및 연결 설정 | P0 |
| 2 | 공통 Key 생성 규칙 | P0 |
| 3 | Refresh Token 저장 및 조회 | P0 |
| 4 | 토큰 재발급 및 로그아웃 | P0 |
| 5 | 비밀번호 재설정 토큰 | P0 |
| 6 | 외부 날씨 API 연동 | P0 |
| 7 | 날씨 API 응답 캐싱 | P0 |
| 8 | 이전 날씨 예보 저장 | P0 |
| 9 | 강수확률 위험 판단 | P0 |
| 10 | Scheduler 주기 실행 | P0 |
| 11 | 위험 상태 및 중복 제안 방지 | P0 |
| 12 | AI 변경 제안 및 알림 연동 | P0 |
| 13 | Redis 분산 잠금 | P1 |
| 14 | 장애 복구 및 모니터링 고도화 | P1 |
| 15 | Access Token 즉시 폐기 기능 | 추가 정책 결정 |

단일 서버로 개발하는 초기 단계에서는 Scheduler 분산 잠금보다 핵심 날씨 비교 및 변경 제안 기능 구현을 우선한다.

다중 서버 운영 시 분산 잠금 및 동시성 제어를 필수적으로 적용한다.

---

## 23. 최종 검증 체크리스트

### 인증

- [ ] Redis 연결 정상 확인
- [ ] Refresh Token 해시 저장
- [ ] Refresh Token TTL 적용
- [ ] Refresh Token Rotation 구현
- [ ] 동시 재발급 방지
- [ ] 로그아웃 시 세션 삭제
- [ ] 비밀번호 변경 시 기존 세션 폐기
- [ ] 회원 탈퇴 시 기존 세션 폐기
- [ ] 비밀번호 재설정 토큰 만료 및 일회성 검증

### 날씨 모니터링

- [ ] 1시간 주기 Scheduler 실행
- [ ] 여행 시작 3일 전부터 모니터링
- [ ] 방문 예정 관광지 조회
- [ ] 방문 완료 일정 제외
- [ ] 외부 날씨 API 연동
- [ ] 날씨 API 응답 캐싱
- [ ] 이전 예보 Redis 저장
- [ ] 동일 예보 시각 기준 비교
- [ ] 강수확률 70% 이상 위험 감지
- [ ] 실내외 관광지 분류 적용
- [ ] 동일 위험 구간 중복 제안 방지
- [ ] AI 변경 제안 생성
- [ ] MySQL 변경 제안 근거 저장
- [ ] 사용자 알림 생성
- [ ] 사용자 승인 전 일정 변경 금지

### 운영 및 보안

- [ ] Key Prefix 통일
- [ ] 임시 데이터 TTL 설정
- [ ] Redis 외부 접근 제한
- [ ] 민감한 정보 로그 출력 방지
- [ ] Redis 장애 대응
- [ ] 외부 날씨 API 장애 대응
- [ ] AI API 장애 대응
- [ ] Scheduler 잠금 소유권 검증
- [ ] MySQL과 Redis 간 실패 복구

---

## 24. 설계 결론

MyRealSsafy는 Redis를 인증 세션 관리와 능동형 AI 여행 플래너의 임시 상태 관리에 활용한다.

이전 날씨 예보는 Redis에 저장하며, 매시간 최신 예보를 조회하여 동일한 예보 대상 시각을 기준으로 비교한다.

강수확률이 70% 이상인 경우 관광지 특성 및 기존 위험 상태를 확인하여 AI 변경 제안을 검토한다.

실제 변경 제안과 판단 근거는 MySQL에 저장하며, 사용자가 승인한 경우에만 여행 일정에 반영한다.

Redis 장애 또는 데이터 유실이 발생하더라도 기존 여행 계획 및 여행 기록의 데이터 무결성은 MySQL을 통해 유지한다.

기존 MySQL 33개 테이블 구조를 유지하며 별도의 날씨 예보 및 Refresh Token 테이블은 추가하지 않는다.