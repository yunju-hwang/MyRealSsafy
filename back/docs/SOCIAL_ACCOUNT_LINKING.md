# 기존 회원의 카카오·네이버 계정 연결

기존 회원으로 로그인한 상태에서 카카오 또는 네이버를 인증한 뒤 명시적으로 연결을 확인한다. 이메일이 같다는 이유만으로 회원을 합치지 않는다. DB 스키마 변경은 없다.

## 프론트 연동

기준 주소: `https://tripbit.duckdns.org/api/v1`

1. `GET /auth/social/connections`로 `data.providers`를 조회해 연결 상태를 표시한다.
2. `POST /auth/social/KAKAO/link/authorize` 또는 `POST /auth/social/NAVER/link/authorize`를 호출한다. 본문은 없고, 기존 로그인 access token의 `Authorization: Bearer ...`와 `credentials: include`가 필요하다.
3. 응답의 `data.authorizationUrl`로 현재 브라우저를 이동시킨다. 서버가 설정하는 HttpOnly 인증 쿠키를 유지한다.
4. 인증 성공 시 `/account?provider=KAKAO&social=link_confirm` 또는 NAVER로 돌아온다. `provider`는 화면 표시용이며 실제 연결 제공자는 서버가 검증한 증표에 저장된다. 기존 네이버 콜백처럼 provider가 없는 URL도 프론트에서 네이버로 처리한다.
5. 연결 대상 제공자 이름과 확인·취소 버튼을 표시한다. 이 시점에는 DB에 연결되지 않았다.
6. 사용자가 확인하면 `POST /auth/social/link`를 같은 로그인 세션의 Bearer token과 쿠키로 호출한다. 본문은 없다. HttpOnly인 `socialLinkProof`는 JS로 읽거나 요청 본문에 복사하지 않는다.
7. 성공 응답의 `data.providers`로 상태를 갱신하고 URL의 `social`, `provider`, `code`를 제거한다. 연결 후에는 기존 로그인 방법과 연결한 소셜 로그인으로 같은 회원에 접근한다.

인증 취소·실패 시 `/account?provider=KAKAO&social=link_error&code=...` 형태로 돌아온다. 콜백 경로는 기존 로그인과 동일하므로 제공자 콘솔에 새로운 연결 전용 콜백을 등록할 필요는 없다.

## 오류와 제한

- `401`: 로그인 후 다시 시작한다. 로그인 토큰은 콜백을 거친 뒤에도 기존 세션이어야 한다.
- `INVALID_SOCIAL_LINK_PROOF`: 증표 만료·사용 완료·다른 회원 또는 세션이다. 연결 버튼부터 다시 시작한다.
- `SOCIAL_LINK_CONFLICT`: 해당 소셜 계정이 다른 회원에게 연결되어 있거나, 현재 회원에 같은 제공자의 다른 계정이 연결되어 있다. 자동 병합·교체하지 않는다.
- `SOCIAL_AUTH_CANCELLED`: 제공자 인증을 취소했거나 인증 코드가 없다.
- `SOCIAL_EMAIL_CONFLICT`: 일반 소셜 로그인에서 발생하는 기존 오류다. 기존 회원으로 로그인한 뒤 계정 설정에서 연결한다.

인증 state와 연결 증표는 각각 5분 동안 유효하며 한 번만 소비한다. 연결 증표는 시작한 회원 ID·세션 ID에 묶인다. 이미 같은 소셜 계정이 현재 회원에 연결되어 있다면 다시 연결해도 중복 저장하지 않는다.

## 검증 범위

`SocialLoginTests`는 두 제공자의 state·증표 바인딩, 재사용 차단, 계정 충돌, 기존 이메일 자동 연결 방지와 배포 전 네이버 증표 호환을 검증한다. `SocialLinkControllerTests`는 실제 Spring Security 필터를 적용해 인증 필수 조건, Bearer 요청, 쿠키 속성과 콜백을 검증한다. 프론트 `SocialLinkAndCommunityMedia.spec.js`는 두 제공자의 연결 시작·확인·오류 처리를 검증한다.

자동 테스트는 제공자의 실제 OAuth 요청과 DB 저장을 대체한다. 실제 계정 로그인·연결은 배포 후 브라우저에서 확인해야 한다.
