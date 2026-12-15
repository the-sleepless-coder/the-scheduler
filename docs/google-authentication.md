# Google 인증 및 계정 연결

현재 Kotlin 백엔드는 Spring Security OAuth2 Login의 Google OIDC 인증을 지원한다.
콜백 컨트롤러 없이 OAuth2LoginAuthenticationFilter가 코드 교환·state·ID Token 검증을 처리하고
OAuth2SuccessHandler가 검증된 Google 식별 정보를 HTTP 세션에 보관한다.

## 적용 규칙

- Google 인증의 최초 요청, 연결 대상, 검증 결과는 서블릿 컨테이너의 로컬 HTTP 세션에만 보관한다. OAuth 절차용 Redis 저장소나 Spring Session Redis는 추가하지 않는다.
- 기존 RefreshTokenRepository의 Redis 사용은 유지한다. 이는 최종 서비스 로그인 후 발급하는 Refresh Token의 저장소다.
- User는 Record를 상속하지 않고 기존 ID·이메일·이름·생성·수정·삭제 시각을 직접 매핑한다. 비밀번호는 nullable이며 소셜 전용 회원에게 임의의 비밀번호를 만들지 않는다.
- User의 관리 권한 role과 상품 등급 tier는 Google 가입에서도 서버가 USER·FREE로 지정한다. 가입 요청에 이 필드를 추가하지 않는다. V3 마이그레이션은 기존 회원에도 같은 기본값을 채운다.
- UserSocialAccount도 상속을 사용하지 않는다. User·SocialProvider·providerUserId는 기본값 없는 필수 생성자 인자다. `@ManyToOne`의 user가 DB userId를 매핑하며 별도 쓰기 가능한 userId 필드는 두지 않는다.
- 제공자와 Google sub로 연결을 조회한다. email만 일치하는 계정을 자동 연결하지 않는다. 연결 조회 후 User와 연결 기록의 deletedAt을 모두 검사한다.
- 소셜 계정 식별자는 ASCII binary 컬럼으로 대소문자를 구분한다. 제공자+식별자 및 사용자+제공자에 UNIQUE를 둔다. 기존 삭제된 연결의 식별자를 다른 사용자에게 자동 재배정하지 않는다.
- Google의 검증된 ID Token에서 이메일·sub를 읽고 email_verified도 확인한다. 자체 인증 이메일 발송·확인 기능은 포함하지 않는다.
- Google 토큰은 API JWT로 사용하지 않는다. Google 인증 성공 후 세션에 임시 보관된 authorized client 토큰도 제거하고 신원 클레임만 남긴다.
- Google 인증 결과의 유효 기간은 최초 요청 기준 5분이다. 연결 시작 때의 비밀번호 재인증 유효 기간도 이 범위에 포함한다. 세션의 활동으로 절차 유효 기간을 연장하지 않는다.
- SCH_OAUTH 쿠키는 HttpOnly, SameSite=Lax, Path=/이며 Secure는 REFRESH_COOKIE_SECURE를 따른다. 프론트와 백엔드는 같은 사이트에서 사용하며 로컬에서는 localhost와 127.0.0.1을 섞지 않는다.
- 인증 절차를 완료하거나 취소하면 임시 세션과 쿠키를 지운다. 같은 세션의 완료 요청은 직렬화하여 한 번만 처리한다. 자체 로그인·가입·로그아웃 성공도 진행 중 OAuth 세션을 정리한다.
- 서버 재시작으로 메모리의 임시 세션이 사라지면 Google 인증부터 다시 시작한다. 로그인 후 API 요청은 기존 JWT 인증을 사용한다.

## 회원 처리

| 인증 결과 | 처리 |
| --- | --- |
| 제공자+sub에 해당하는 활성 연결과 활성 사용자가 있음 | LOGIN_READY, 최종 로그인 POST에서 공통 서비스 토큰 발급 |
| 연결이 없고 이메일 중복도 없음 | SIGNUP_REQUIRED, 이름과 연결 동의를 받아 User와 연결 기록을 한 DB 트랜잭션에서 생성 |
| 연결이 없고 기존 이메일 회원이 있음 | LINK_REQUIRED, 기존 계정으로 로그인한 뒤 마이페이지에서 연결 시작 |
| 기존 계정에서 시작한 Google 연결 인증 | LINK_CONFIRMATION_REQUIRED, 같은 계정의 JWT와 명시적 동의로 연결 확정 |

연결 시작은 현재 계정의 비밀번호를 AuthenticationManager로 재확인한다. 서버가 인증한 사용자 ID와
연결 목적을 세션에 기록하고 OAuth state에 묶는다. 콜백에서 동일 절차인지 확인하고,
확정 POST에서도 JWT 사용자 ID가 기록한 사용자와 일치해야 한다. 프론트가 보낸 사용자 ID·이메일·sub로 연결 대상을 결정하지 않는다.
연결 시 Google 이메일과 기존 서비스 이메일이 달라도 양쪽 인증과 명시적 동의를 거친 같은 절차에서는 연결할 수 있다.

## HTTP 계약

모든 일반 API 응답은 ApiResponse의 code·message·timestamp·data 형식이다.
쿠키를 사용하는 POST에는 `X-Requested-With: XMLHttpRequest`가 필요하고 CORS는 기존 명시적 Origin 목록을 따른다.

| 요청 | 인증/본문 | data 및 동작 |
| --- | --- | --- |
| GET /api/auth/google/options | 공개 | enabled |
| GET /oauth2/authorization/google | 브라우저 이동 | Google 인증 화면으로 리다이렉트 |
| GET /login/oauth2/code/google | Google code·state | Security 필터 처리 후 고정 프론트 경로로 리다이렉트 |
| POST /api/auth/google/result | 임시 세션 | status·email·name; 결과 확인만 하며 소비하지 않음 |
| POST /api/auth/google/login | LOGIN 목적 임시 세션 | LoginResponseDto, Refresh 쿠키; 임시 절차 소비 |
| POST /api/auth/google/signup | LOGIN 목적 임시 세션, name·agreeGoogleLink=true | 201 RegisterResponseDto, Refresh 쿠키; 임시 절차 소비 |
| POST /api/auth/google/link/start | JWT, currentPassword | authorizationPath; 연결 목적의 새 세션 생성 |
| GET /oauth2/authorization/google?intent=link | 재인증한 연결 세션 | Google 인증 시작; 의도만 담은 쿼리로 연결 권한을 부여하지 않음 |
| POST /api/auth/google/link | 같은 사용자의 JWT와 LINK 목적 세션, agreeGoogleLink=true | ok=true; 연결 저장 후 임시 절차 소비 |
| POST /api/auth/google/cancel | 공개, 전용 헤더 | ok=true; 임시 세션·쿠키 제거 |
| GET /api/auth/google/connection | JWT | enabled·connected·hasPassword |

name은 비어 있지 않은 1~30 코드 포인트이며 연결 동의는 필수다. 자체 비밀번호가 없는 회원의
비밀번호 로그인은 일반 로그인 실패 응답을 반환하고, 마이페이지는 비밀번호 변경 폼을 표시하지 않는다.
서비스 JWT는 응답 JSON에, 기존 Refresh Token은 HttpOnly 쿠키에 전달한다.
AuthSessionService를 자체 로그인과 Google 로그인·가입에서 함께 사용하며 현재 Refresh Token도 교체한다.
JWT나 Google 토큰을 리디렉션 URL에 넣지 않는다.

Google 절차가 만료·누락·잘못된 목적·다른 사용자면 INVALID_GOOGLE_FLOW의 401을 반환한다.
이 401에는 WWW-Authenticate: Bearer를 넣지 않는다. 신규 가입·기존 계정 연결이 필요한 경우와
중복 연결은 409, 동의·형식 오류는 400, 비밀번호 재확인 실패는 업무 오류 401이다.
OAuth 공급자 인증 실패는 임시 세션을 정리하고 /oauth2/failure로 이동한다.
성공 핸들러 내부 업무 예외는 handlerExceptionResolver를 통해 기존 전역 예외 처리로 전달한다.

## 환경 설정과 스키마

Google 로그인은 기본 비활성화다. 다음 환경변수로 활성화한다. 비밀값은 .env나 배포 환경에 보관하고 Git에 커밋하지 않는다.

로컬 Docker Compose는 프로젝트 루트의 `.env`를 읽고 backend 서비스의 환경변수로 전달한다.
`application.yml`의 scheduler.google 설정을 GoogleOAuthProperties에 바인딩하여 사용한다.
로컬 `.env`는 Git 제외 대상이며 파일 권한은 0600으로 제한한다. 예시 파일에는 실제 비밀키를 넣지 않는다.
Spring Boot를 직접 실행하는 경우에는 Compose가 환경변수를 주입하지 않으므로 실행 프로세스에 별도로 전달한다.

```dotenv
GOOGLE_LOGIN_ENABLED=true
GOOGLE_CLIENT_ID=<Google 웹 OAuth 클라이언트 ID>
GOOGLE_CLIENT_SECRET=<Google 웹 OAuth 클라이언트 비밀키>
GOOGLE_REDIRECT_URI=http://localhost:5004/login/oauth2/code/google
GOOGLE_FRONTEND_URL=http://localhost:5003
```

Google Cloud OAuth 클라이언트의 승인된 리디렉션 URI는 GOOGLE_REDIRECT_URI와 정확히 일치시킨다.
GOOGLE_FRONTEND_URL은 신뢰하는 고정 프론트 Origin이며 성공·실패 경로는 서버가 각각
/oauth2/complete, /oauth2/failure로 붙인다. 요청 파라미터로 외부 리디렉션 주소를 받지 않는다.
운영 URL은 HTTPS를 사용하며 로컬 HTTP는 localhost·127.0.0.1만 허용한다.

V2__google_social_accounts.sql은 users.password를 nullable로 바꾸고 user_social_accounts 테이블·FK·UNIQUE를 생성한다.
ddl-auto는 validate를 유지한다. 기존 V1을 고치지 않고 다음 백엔드 시작 시 Flyway가 새 마이그레이션을 적용한다.
FK의 기본 삭제 동작은 물리 사용자 삭제를 제한한다. 사용자와 연결의 일반 삭제는 deletedAt을 사용한다.

## 검증 소스 범위

GoogleAuthControllerE2ETest는 실제 테스트 MySQL·Redis와 MockMvc로 가입 동의, 중복 이메일,
연결 목적·사용자 바인딩, 중복 연결, sub 우선 식별, 삭제 사용자·연결, CSRF 헤더와 state 위조 거부를 검사한다.
업무 API용 Google 신원은 검증된 공급자 인증 결과에 해당하는 fixture로 준비하며 실제 Google 네트워크 호출과 유효 ID Token 교환을 재현하지 않는다.
GoogleOAuthSessionTest는 최초 만료 시각 경계, 한 번만 소비, state 불일치와 미인증 연결 시작을 검사한다.
이 테스트 소스의 존재나 컴파일 성공을 실제 Google 로그인 및 DB 연동 테스트 실행 성공으로 표현하지 않는다.

## 실행한 검증

2026년 12월 2일 AuthControllerE2ETest 18개, GoogleAuthControllerE2ETest 16개,
GoogleOAuthSessionTest 4개가 모두 통과했다. MySQL·Redis는 별도 Testcontainers를 사용했다.
공통 MockMvc 요청의 servletPath는 쿼리 문자열을 제외한 실제 요청 경로로 설정하여
CookieAuthenticationFilter의 경로별 헤더 검사를 실제 서버와 동일하게 실행한다.

로컬 Docker 백엔드·프론트엔드를 빌드하고 갱신했으며 기존 로컬 DB를 백업한 후
Flyway V2·V3 적용 성공과 기존 회원 수 유지, USER·FREE 기본값을 확인했다.
프론트 npm run build와 Kotlin compileTestKotlin도 성공했다.

실행 중인 localhost:5004·5003을 대상으로 Postman HTTP 요청 8개와 검증 항목 9개가 통과했다.
범위는 Google 활성 여부, Google 리디렉션과 콜백 주소·state·세션 쿠키,
세션·전용 헤더 누락 거부, 연결 조회의 JWT 요구, 잘못된 콜백 거부,
허용하지 않은 Origin 거부 및 프론트 콜백 경로다. Postman 결과 업로드는 비활성화했다.
요청 검사의 예상 401·403 응답은 검증 성공이며 실제 사용자 Google 인증·동의 및 유효한 코드 교환 완료는 아직 확인하지 않았다.
