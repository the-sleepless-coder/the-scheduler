# 스케줄러 JWT 인증 구조

현재 Kotlin 백엔드는 JWT 발급과 검증, HTTP 요청 인증, 보안 설정을 별도 클래스로 구현한다.
로그인에서는 JWT를 발급하고, 이후 API 요청에서는 전달된 JWT를 검증하여 현재 요청의 인증 정보를 등록한다.

## 파일별 책임

| 파일 | 현재 책임 |
| --- | --- |
| [AuthController](../backend/src/main/kotlin/scheduler/controller/AuthController.kt) | 전용 요청 DTO로 AuthService에 위임하고 인증 ApiResponse와 Refresh 쿠키를 구성, 재발급·로그아웃 처리 |
| [AuthService](../backend/src/main/kotlin/scheduler/service/AuthService.kt) | 회원가입·로그인·비밀번호 변경의 트랜잭션과 처리 흐름, 로그인·가입의 내부 AuthSession 반환 |
| [CustomUserDetailsService](../backend/src/main/kotlin/scheduler/service/CustomUserDetailsService.kt) | UserRepository로 삭제되지 않은 사용자를 이메일로 조회하여 CustomUserDetails 반환 |
| [CustomUserDetails](../backend/src/main/kotlin/scheduler/model/dto/CustomUserDetails.kt) | User를 받아 id·email·name과 비밀번호 해시를 복사하며 로그인과 JWT 요청 인증의 principal로 사용 |
| [BcryptPasswordEncoder](../backend/src/main/kotlin/scheduler/support/BcryptPasswordEncoder.kt) | 기존 bcryptjs 호환 방식으로 비밀번호 해시 생성 및 비교 |
| [JwtTokenProvider](../backend/src/main/kotlin/scheduler/support/JwtTokenProvider.kt) | ID·이메일을 받아 JWT 발급, 서명 및 만료 검증, 검증한 토큰의 사용자 ID 반환 |
| [JwtAuthenticationFilter](../backend/src/main/kotlin/scheduler/filter/JwtAuthenticationFilter.kt) | JWT 검증 후 ID로 활성 User 조회, CustomUserDetails(user)를 Authentication에 담아 SecurityContext에 등록 |
| [SecurityConfig](../backend/src/main/kotlin/scheduler/config/SecurityConfig.kt) | PasswordEncoder와 AuthenticationManager Bean 구성, 접근 규칙과 JWT 필터·보안 예외 전달 클래스 연결 |
| [SecurityExceptionHandler](../backend/src/main/kotlin/scheduler/exception/SecurityExceptionHandler.kt) | AuthenticationEntryPoint와 AccessDeniedHandler를 구현하여 보안 예외를 MVC 전역 핸들러로 전달 |
| [GlobalExceptionHandler](../backend/src/main/kotlin/scheduler/exception/GlobalExceptionHandler.kt) | 인증·접근 거부·ApiException·요청 검증 예외의 HTTP 상태와 JSON 응답 생성 |
| [ErrorCode](../backend/src/main/kotlin/scheduler/exception/ErrorCode.kt) | 오류별 HTTP 상태와 기본 메시지 정의 |
| [Exceptions](../backend/src/main/kotlin/scheduler/exception/Exceptions.kt) | ErrorCode를 보관하는 ApiException과 구체적인 예외 클래스 정의 |
| [ApiResponse](../backend/src/main/kotlin/scheduler/model/ApiResponse.kt) | 인증 및 전역 예외 응답 코드에 사용하는 code·message·timestamp·data 공통 응답 모델 |
| [LoginResponseDto](../backend/src/main/kotlin/scheduler/model/dto/LoginResponseDto.kt) | 로그인 결과의 accessToken과 UserInfoDto를 담는 응답 DTO |
| [RegisterResponseDto](../backend/src/main/kotlin/scheduler/model/dto/RegisterResponseDto.kt) | 회원가입 결과의 accessToken과 UserInfoDto를 담는 응답 DTO |
| [ChangePasswordResponseDto](../backend/src/main/kotlin/scheduler/model/dto/ChangePasswordResponseDto.kt) | 비밀번호 변경 성공 여부인 ok를 담는 응답 DTO |
| [LoginRequest](../backend/src/main/kotlin/scheduler/model/dto/LoginRequest.kt) | 로그인 email·password와 입력 검증 조건 정의 |
| [RegisterRequest](../backend/src/main/kotlin/scheduler/model/dto/RegisterRequest.kt) | 회원가입 email·password·name과 입력 검증 조건 정의 |
| [ChangePasswordRequest](../backend/src/main/kotlin/scheduler/model/dto/ChangePasswordRequest.kt) | 비밀번호 변경 currentPassword·newPassword와 입력 검증 조건 정의 |
| [UserInfoDto](../backend/src/main/kotlin/scheduler/model/dto/UserInfoDto.kt) | 로그인 결과의 사용자 ID·이메일·이름(username)을 담는 응답 DTO |

## URL 접근 규칙

SecurityConfig는 다음 순서로 접근 규칙을 적용한다. 먼저 일치한 규칙이 사용된다.

| 요청 | 접근 조건 |
| --- | --- |
| POST /api/auth/register, POST /api/auth/login | Bearer 인증 없이 허용, 전용 요청 헤더 필수 |
| POST /api/auth/refresh, POST /api/auth/logout | Bearer 인증 없이 허용, Refresh 쿠키와 전용 요청 헤더 사용 |
| GET /api/auth/google/options | 공개, Google 활성 여부 |
| POST /api/auth/google/result, /api/auth/google/login, /api/auth/google/signup, /api/auth/google/cancel | Bearer 인증 없이 허용, Google 임시 세션 및 전용 요청 헤더 사용 |
| /admin/**, /api/** | 인증 필요 |
| 나머지 경로 | 인증 없이 허용 |

사용자 일정, 반복·주간·기간 일정, 메모, 기록, 마인드 토픽과 비밀번호 변경은 모두 /api/**에 포함된다.
따라서 나머지 경로에 permitAll을 적용해도 이 API들의 JWT 인증은 유지된다.
API 경로 안에 공개 기능을 추가할 때는 포괄적인 /api/** 규칙 앞에 공개 규칙을 명시한다.

사용자 데이터의 소유권은 인증과 별도로 Repository의 userId 조건으로 확인한다.
예를 들어 일정 변경·삭제는 인증된 CustomUserDetails.id와 일정 ID를 함께 사용해 조회한다.
클라이언트가 보낸 사용자 ID를 인증된 사용자 ID 대신 사용하지 않는다.

/admin/**의 현재 규칙은 authenticated이며 로그인 여부를 확인한다.
JWT 요청의 Authentication authorities는 빈 목록이므로 관리자 역할을 구분하는 규칙은 아니다.

## 사용자 역할과 상품 등급

User.role은 USER·ADMIN의 관리 권한이고 User.tier는 FREE·PRO의 상품 등급이다.
두 필드는 각각 UserRole·UserTier enum이며 @Enumerated(EnumType.STRING)과 @Column으로 매핑한다.
@JdbcTypeCode는 사용하지 않으며 실제 VARCHAR(20) 컬럼은 V3 마이그레이션에서 생성한다.
자체·Google 회원가입은 서버의 User 기본값 USER·FREE를 사용한다. 가입 DTO는 role·tier를 받지 않으며
추가 JSON 필드로 ADMIN·PRO를 보내도 이 값으로 가입하지 않는다.
V3__user_role_and_tier.sql은 기존 회원을 포함해 USER·FREE 기본값의 NOT NULL 컬럼을 추가한다.
로그인할 때 기존 role·tier를 기본값으로 덮어쓰지 않는다.
현재 이 필드 추가는 Spring Security authorities 매핑이나 관리자·상품 접근 제한을 도입한 것이 아니다.

## 비밀번호 인증 구성

SecurityConfig.authenticationManager는 CustomUserDetailsService와 PasswordEncoder를 연결한
DaoAuthenticationProvider를 만들고, 이를 사용하는 ProviderManager를 AuthenticationManager Bean으로 반환한다.
CustomUserDetailsService는 Service Bean이며 UserRepository를 직접 주입받는다.
SecurityConfig에는 사용자 조회나 비밀번호 비교를 실행하는 업무 코드를 넣지 않는다.

CustomUserDetailsService는 조회한 User 엔티티를 CustomUserDetails(user)에 전달한다.
CustomUserDetails는 user.id·user.email·user.name·user.password를 본문의 필드로 복사한다.
ID와 이메일을 다시 감싸는 객체나 개별 값을 받는 생성자는 두지 않는다.
이메일이 Spring Security의 username에 해당한다.
CredentialsContainer를 구현하여 인증 성공 후 ProviderManager가 비밀번호 해시를 지울 수 있게 한다.
이는 인증 객체에 복사한 값만 지우며 User 엔티티나 DB 비밀번호를 변경하지 않는다.

회원가입과 비밀번호 변경도 같은 PasswordEncoder Bean을 사용한다.
BcryptPasswordEncoder는 기존처럼 UTF-8 바이트의 앞 72바이트를 BCrypt에 전달하고 cost 10으로 해시를 생성한다.
기존 DB의 BCrypt 해시 형식과 긴 비밀번호 처리 방식을 유지하며 알고리즘 접두사를 새로 붙이지 않는다.

## 로그인 요청

1. 프론트가 `POST /api/auth/login`으로 email과 password를 보낸다.
2. SecurityConfig는 이 POST 경로를 공개하며 JWT 필터도 이 요청의 토큰 검사를 건너뛴다.
3. AuthController.login은 @Valid로 검증한 LoginRequest를 AuthService.login에 전달한다.
4. AuthService는 이메일과 비밀번호를 담은 미인증 UsernamePasswordAuthenticationToken을 만들어 AuthenticationManager.authenticate에 전달한다.
5. ProviderManager는 DaoAuthenticationProvider에 인증을 위임한다.
6. DaoAuthenticationProvider는 CustomUserDetailsService를 통해 UserRepository에서 활성 사용자를 조회하고 PasswordEncoder.matches로 비밀번호를 비교한다.
7. 인증에 성공하면 CustomUserDetails를 principal로 담은 Authentication이 반환된다. ProviderManager는 반환 전에 credentials와 principal의 비밀번호 해시를 지운다.
8. AuthService는 인증 결과의 user.id·user.email·user.name을 공통 AuthSessionService에 전달한다. 이 서비스가 JwtTokenProvider와 RefreshTokenService를 사용한다. 사용자 정보를 다시 DB에서 조회하지 않는다.
9. JwtTokenProvider는 HS256 헤더와 사용자 ID sub, email, iat, exp 클레임을 만들고 비밀키로 서명한다.
10. AuthSessionService는 JWT와 UserInfoDto, RefreshTokenService가 발급한 난수를 내부 AuthSession에 담는다. 새 JWT의 기본 만료 기간은 15분이며 설정으로 변경할 수 있다.
11. AuthController는 Refresh Token을 HttpOnly 쿠키에 넣고 LoginResponseDto에는 accessToken·user만 담아 ApiResponse로 반환한다. code는 기본값 200, message는 기본값 SUCCESS를 사용한다.

이메일이 없거나 비밀번호가 일치하지 않으면 DaoAuthenticationProvider의 BadCredentialsException을
AuthService가 잡아 Unauthorized 예외를 직접 던진다. 이 예외는 ErrorCode.UNAUTHORIZED를 사용한다.
UserInfoDto의 username에는 CustomUserDetails.name을 넣는다. Spring Security의 CustomUserDetails.username은 이메일이므로 응답의 사용자 이름과 구분한다.

JwtTokenProvider는 HTTP 요청이나 SecurityContext를 다루지 않는다.
로그인 메서드는 JWT를 발급하여 응답하며, 이 코드에서 SecurityContext에 Authentication을 설정하지 않는다.

## 회원가입과 비밀번호 변경

회원가입 요청은 @Valid @RequestBody RegisterRequest로 받아 email·password·name을 검증한다.
DTO의 @NotBlank로 빈 값·공백만 있는 값을, @Email로 이메일 형식을 검사한다.
@CodePointLength로 비밀번호 최소 8자와 이름 1~30자를 검사하여 기존 코드 포인트 단위의 길이 기준을 유지한다.
AuthService는 request.email·password·name에 직접 접근하고 Input이나 input.validate()를 호출하지 않는다.
AuthService는 활성 이메일 중복을 조회하고 같은 PasswordEncoder로 해시를 생성한 뒤 사용자를 저장한다.
사전 조회에서 중복이거나 저장 시 DataIntegrityViolationException이 발생하면 EmailAlreadyExists를 던진다.
저장한 사용자 ID·이메일로 JWT를 발급하고 이름은 UserInfoDto.username에 담는다.
서비스는 Refresh Token을 포함한 내부 AuthSession을 반환하고 컨트롤러가 Refresh 쿠키와 RegisterResponseDto 응답을 구성한다. HTTP 상태와 ApiResponse.code는 모두 201이다.

비밀번호 변경 요청은 @Valid @RequestBody ChangePasswordRequest로 받는다.
DTO에서 현재·새 비밀번호의 @NotBlank와 새 비밀번호 최소 8자를 검증한다.
활성 사용자의 쓰기 잠금을 얻고 현재 비밀번호를 확인한 뒤 새 해시를 저장한다.
사용자가 없으면 LoginRequired, 현재 비밀번호가 다르면 InvalidCurrentPassword를 직접 던진다.
성공 시 ApiResponse<ChangePasswordResponseDto>의 data는 {"ok":true}이고 HTTP 상태와 code는 200이다.
회원가입·비밀번호 변경의 쓰기 트랜잭션과 로그인 메서드의 readOnly 트랜잭션을 유지한다.
DTO 형식 검증 실패는 GlobalExceptionHandler의 MethodArgumentNotValidException 처리에서 400 ApiResponse로 반환한다.
이메일 중복·현재 비밀번호 불일치 등 업무 검사는 서비스에서 구체적인 예외를 던져 처리한다.
인증 요청 DTO는 다른 요청 DTO와 함께 model/dto에 둔다. JacksonConfig에서 문자열·숫자·불리언 간
자동 변환과 실수의 정수 변환을 막으며 JSON 바인딩 실패도 전역 핸들러에서 400으로 처리한다.

## 인증이 필요한 API 요청

1. 프론트의 공통 request 함수가 Authorization 헤더에 Bearer JWT를 넣어 보낸다.
2. SecurityConfig가 연결한 JwtAuthenticationFilter가 컨트롤러보다 먼저 실행된다.
3. 필터는 헤더의 JWT 문자열을 JwtTokenProvider.readAccessToken에 전달한다.
4. JwtTokenProvider는 HS256 알고리즘, 서명, 필수 클레임, 만료 및 nbf 조건을 확인한다. 유효하면 토큰의 사용자 ID를, 유효하지 않으면 null을 반환한다.
5. 필터는 ID로 UserRepository.findByIdAndDeletedAtIsNull을 호출하여 활성 User를 조회한다. 없거나 삭제된 사용자는 invalidToken으로 처리한다. 조회한 User로 CustomUserDetails(user)를 만들고 eraseCredentials로 복사된 비밀번호 해시를 지운다. 이를 principal로 하는 인증 완료 상태의 UsernamePasswordAuthenticationToken을 생성하며 credentials는 null, authorities는 현재 빈 목록이다.
6. 새 SecurityContext를 만들어 Authentication을 넣고 SecurityContextHolder.setContext로 현재 처리 스레드에 연결한다.
7. 다음 필터에서 인증 여부를 확인하고, 컨트롤러는 Authentication의 principal을 @AuthenticationPrincipal user: CustomUserDetails로 받아 user.id로 소유 데이터를 조회한다.
8. STATELESS 설정에서는 HTTP 세션으로 인증을 이어 가지 않는다. Spring Security가 요청 처리 종료 시 Holder를 정리하며 다음 요청도 JWT 검증을 거친다.

SecurityContext에 등록되는 값은 JWT 문자열이 아니라 검증 후 생성한 Authentication이다.
UsernamePasswordAuthenticationToken.authenticated 자체는 JWT를 검증하지 않는다. 검증은 JwtTokenProvider가 먼저 수행한다.
사용자 소유 데이터의 접근 범위는 각 Repository의 userId 조건으로 제한한다.

## 필터 등록과 인증 실패

SecurityConfig는 공개 경로 목록을 접근 규칙과 필터 생성에 함께 사용한다.
JwtAuthenticationFilter는 Component나 별도 Filter Bean으로 등록하지 않고 SecurityConfig에서 생성하여
SecurityFilterChain에 한 번 연결한다. 이로써 서블릿 필터 자동 등록과 Security 체인 등록이 겹치지 않는다.

필터는 유효하지 않은 JWT를 받으면 invalidToken 요청 속성을 설정하고 다음 필터로 진행한다.
보호된 경로의 인증이 거부되면 Spring Security가 AuthenticationEntryPoint로 등록된 SecurityExceptionHandler를 호출한다.
이 클래스는 handlerExceptionResolver Bean의 resolveException에 요청·응답·예외를 전달한다.
해당 Resolver가 GlobalExceptionHandler의 AuthenticationException 처리 메서드를 호출하여 401 JSON을 생성한다.
유효하지 않은 토큰의 메시지는 토큰이 유효하지 않습니다이며, 토큰 없이 인증이 필요한 경로에 접근한 경우 로그인이 필요합니다를 반환한다.

인증된 사용자의 접근이 거부되어 AccessDeniedHandler가 호출되는 경우도 같은 연결을 거쳐
GlobalExceptionHandler가 접근 권한이 없습니다 메시지와 403 JSON을 반환한다.
이 예외 처리 경로 자체가 사용자에게 관리자 권한을 부여하거나 새로운 접근 규칙을 추가하지는 않는다.

SecurityConfig는 예외 전달 클래스를 등록하며 응답 상태·헤더·메시지·JSON을 직접 만들지 않는다.
SecurityExceptionHandler도 응답 본문을 만들지 않고 예외 전달만 담당한다.
Resolver가 예외를 처리하지 못하면 원래 예외를 다시 던져 빈 성공 응답이 반환되지 않게 한다.

기존 HttpErrors의 ApiException·숫자 변환·요청 검증·JSON 읽기 오류 처리는 GlobalExceptionHandler로 합쳤고 HttpErrors는 제거했다.
GlobalExceptionHandler의 응답은 model/ApiResponse.kt의 ApiResponse<Any>로 생성한다.
HTTP 상태와 동일한 code, 오류 내용을 담은 문자열 message, 생성 시각 timestamp, null인 data를 반환한다.
예전 statusCode와 error 필드는 반환하지 않는다.
ApiException은 ErrorCode와 문자열 message를 보관하고 예전 detail·status 필드는 사용하지 않는다.
DTO 검증 결과가 여러 메시지이면 필드와 검증 코드 순서로 정렬하고 중복 메시지를 제거한 뒤 쉼표와 공백으로 연결하여 message에 담는다.
Exceptions.kt에는 예외 클래스만 정의하고 실제 호출부에서 throw한다. 예외를 던지는 공통 헬퍼는 사용하지 않는다.
각 전역 핸들러는 ApiResponse를 만들고 ResponseEntity(response, 상태코드)를 직접 반환한다.
토큰 누락은 LOGIN_REQUIRED, 유효하지 않은 토큰은 INVALID_TOKEN, 로그인 정보 불일치는 UNAUTHORIZED,
현재 비밀번호 불일치는 INVALID_CURRENT_PASSWORD, 중복 이메일은 EMAIL_ALREADY_EXISTS로 구분한다.
AuthenticationServiceException은 서버 오류 로그를 남기고 INTERNAL_SERVER_ERROR의 500 응답을 반환한다.
ApiResponse의 Schema 설명에는 swagger-annotations-jakarta 의존성을 사용한다.

ApiResponse의 code와 message 기본값은 각각 200과 SUCCESS다.
timestamp는 LocalDateTime.now()로 생성하며 data는 기본 null이다.
로그인과 회원가입의 accessToken과 user는 각각의 ApiResponse.data 아래에 있다.
인증 외 API의 성공 응답은 기존 Map·엔티티·목록 형태다.
프론트의 공통 request 함수는 성공 JSON을 그대로 반환한다.
인증용 api.register·api.login·api.changePassword·api.logout과 내부 재발급 함수에서 data를 꺼낸다.
로그인·회원가입의 user.username은 화면과 localStorage에서 사용하는 UserInfo.name으로 매핑한다.

## Redis Refresh Token 발급·재발급·취소

- RefreshTokenService.issue는 SecureRandom 32바이트를 Base64URL 무패딩 43자 문자열로 만든다. 인증이 성공한 자체·Google 로그인과 저장된 새 사용자에 대해서만 공통 AuthSessionService가 호출한다.
- 요청 쿠키의 현재 토큰은 currentRefreshToken, 새로 생성한 토큰은 newRefreshToken으로 구분한다. 새 토큰의 Redis 저장 성공 뒤 현재 토큰을 취소한다.
- 난수 생성과 Redis 저장은 한 번만 시도한다. 키가 이미 있으면 RefreshTokenIssueFailed로 500 ApiResponse를 반환하고 현재 토큰을 유지한다. 키 충돌은 전역 핸들러에 기록하며 Redis 접근 장애의 503과 구분한다.
- RefreshTokenRepository는 원문을 SHA-256으로 해시한 소문자 hex를 `refreshToken:<hash>` 키에 사용하고 사용자 ID 문자열을 값으로 저장한다. StringRedisTemplate.setIfAbsent로 TTL과 함께 저장해 기존 키를 덮어쓰지 않는다. Redis에는 원문을 저장하지 않는다.
- RefreshTokenCookie는 원문을 host-only HttpOnly 쿠키로 전달한다. 이름은 refreshToken, Path는 /api/auth, SameSite는 Lax이며 기본 유효 기간은 14일이다. 로컬 HTTP에서는 Secure=false이며 HTTPS 배포에서는 REFRESH_COOKIE_SECURE=true로 설정한다. 응답 JSON에는 Refresh Token을 포함하지 않는다.
- POST /api/auth/refresh는 CookieValue로 받은 원문을 같은 방식으로 해시해 Redis에서 사용자 ID를 찾고, UserRepository에서 활성 사용자를 확인한 뒤 ApiResponse<RefreshResponseDto>에 accessToken을 반환한다. 재발급 시 같은 Refresh Token을 유지하고 TTL을 연장하지 않는다.
- 재발급은 Access Token을 요구하지 않으며 JWT 필터도 이 공개 POST 경로를 건너뛴다. 요청 본문에 사용자 ID를 넣어도 인증 식별자로 사용하지 않는다.
- 누락·형식 오류·미등록·만료·삭제된 사용자의 토큰은 InvalidRefreshToken으로 401을 반환하고 쿠키를 삭제한다. Redis 접근 오류는 RefreshTokenStorageUnavailable의 503이며 쿠키를 지우지 않는다.
- POST /api/auth/logout은 현재 토큰의 Redis 키를 삭제하고 동일한 이름·Path의 쿠키를 Max-Age=0으로 만료시킨다. 응답은 ApiResponse<LogoutResponseDto>의 data={ok:true}이다. 이미 발급된 Access Token은 exp까지 유효하다. 재로그인·회원가입 성공 시 브라우저가 보내 온 이전 Refresh Token도 취소한다.
- 로그인·가입·재발급·로그아웃 응답은 Cache-Control: no-store를 사용한다.

AuthProperties는 ACCESS_TOKEN_TTL(15m), REFRESH_TOKEN_TTL(14d), REFRESH_COOKIE_SECURE(false), CORS_ALLOWED_ORIGINS를 연결한다. CORS 기본 Origin은 http://localhost:5003과 http://127.0.0.1:5003이며 와일드카드를 허용하지 않는다. Redis 연결에는 REDIS_HOST·REDIS_PORT·REDIS_PASSWORD를 사용한다. Compose에서는 비밀번호 인증과 AOF, redis-data 볼륨을 사용하고 호스트 포트는 127.0.0.1:6379에만 공개한다.

## 쿠키 요청 방어와 프론트 재시도

CookieAuthenticationFilter는 기존 공개 POST 네 경로와 Google 결과·로그인·가입·취소·연결 시작·확정 POST에서 X-Requested-With: XMLHttpRequest를 요구한다. 연결 시작·확정은 추가로 JWT 인증이 필요하다. 누락되면 SecurityExceptionHandler를 통해 전역 핸들러의 403 ApiResponse를 반환한다. HTML form이 추가할 수 없는 전용 헤더와 정확한 CORS Origin 허용 목록을 함께 사용한다. 헤더 자체를 사용자 인증 정보로 사용하지 않는다. SecurityConfig는 이 필터와 JWT 필터를 JWT Security 체인에만 한 번 등록한다.

Google 시작·콜백은 앞선 별도 OAuth2 Security 체인이 처리한다. HTTP 임시 세션은 API JWT 인증을 대신하지 않는다.
구현·설정·동의 API의 상세 계약은 [Google 인증 및 계정 연결](google-authentication.md)을 따른다.

전역 AuthenticationException 핸들러는 JWT 누락·실패의 401에 WWW-Authenticate: Bearer를 추가한다. 만료·무효 토큰에는 error="invalid_token"도 포함한다. 현재 비밀번호 불일치와 로그인 실패 같은 업무 예외 401에는 이 헤더를 넣지 않는다. CORS는 WWW-Authenticate를 브라우저에 노출한다.

프론트 공통 request는 credentials: include와 전용 헤더를 전송한다. Access Token과 사용자 정보는 기존 localStorage를 유지하고 Refresh Token은 JS 저장소에 복사하지 않는다. Bearer 401이 오면 동시에 실패한 요청들이 재발급 Promise 한 건을 공유하고 각각 한 번만 재시도한다. 다른 요청이 이미 토큰을 갱신했다면 갱신된 값을 사용한다. 세션 버전을 검사해 로그아웃이나 새 로그인 전의 재발급 결과가 저장되지 않게 한다.

재발급 401은 로컬 세션을 지우고 로그인 화면으로 전환한다. Redis의 503과 네트워크 오류는 세션을 유지한다. 로그아웃 UI는 서버에서 취소가 완료된 뒤 로컬 세션을 지우고, 실패하면 오류를 표시한다. 탭 사이 로그인·로그아웃은 localStorage의 변경 알림으로 반영한다.

## 구조 변경 검증

2026년 11월 22일 Tokens를 JwtTokenProvider로, Security를 SecurityConfig로 변경하고 익명 JWT 필터를 별도 클래스로 분리했다.
issue와 read 메서드는 각각 issueAccessToken과 readAccessToken으로 변경했다.
이 구조 변경 후 `./gradlew --no-daemon compileTestKotlin`이 성공했다. 실제 테스트 실행과 실행 중 서비스의 재시작은 수행하지 않았다.

같은 날 AuthService, AuthenticationManager, DaoAuthenticationProvider, CustomUserDetailsService,
CustomUserDetails 및 공유 PasswordEncoder를 사용하는 비밀번호 인증 구조를 도입했다.
이 변경 후에도 `./gradlew --no-daemon compileTestKotlin`이 성공했다.
이번 변경의 실제 테스트 실행과 서비스 재시작은 수행하지 않았다.

이후 URL 접근 규칙을 공개 POST 경로 → /admin/** 및 /api/** 인증 → 나머지 permitAll 순서로 변경했다.
이 변경 후 `./gradlew --no-daemon compileTestKotlin`이 성공했다. 실제 테스트와 서비스 재시작은 수행하지 않았다.

2026년 11월 23일 SecurityConfig의 직접 JSON 응답 생성을 제거하고,
SecurityExceptionHandler → HandlerExceptionResolver → GlobalExceptionHandler 구조로 통합했다.
이 변경 후 `./gradlew --no-daemon compileTestKotlin`이 성공했다. 실제 테스트와 서비스 재시작은 수행하지 않았다.

같은 날 model/ApiResponse.kt를 추가하고 GlobalExceptionHandler의 응답을 이 모델로 변경했다.
이 변경 후 `./gradlew --no-daemon compileTestKotlin`이 성공했다. 실제 테스트와 서비스 재시작은 수행하지 않았다.

LoginResponseDto.kt·UserInfoDto.kt를 분리했고 로그인 응답의 username에 DB 이름을 매핑했다.
이후 회원가입의 누락된 반환값을 복구하고 모든 인증 성공 응답을 ApiResponse와 전용 DTO로 맞췄다.
ErrorCode 기반 예외 클래스와 전역 핸들러를 연결하고 기존 예외 헬퍼의 호출부를 직접 throw로 전환했다.
프론트의 인증 응답 처리와 기존 테스트 소스의 예외·응답 참조도 새 형식에 맞췄다.
삭제된 /api/auth/me 대신 기존 일정 조회 경로로 JWT를 확인하도록 테스트 소스를 변경했다.

이 작업 후 `backend/`의 `./gradlew --no-daemon compileTestKotlin`이 13초에 성공했고
`frontend/`의 `npm run build`도 성공했다. 실제 테스트와 서비스 재시작은 수행하지 않았다.

이후 CustomUserDetails에 id·email·name을 직접 두고 로그인과 JWT 요청의 principal 타입을 통일했다.
JWT 발급은 id·email을 직접 받고, 컨트롤러 9개는 user: CustomUserDetails를 주입받도록 변경했다.
테스트 사용자 생성 헬퍼도 createUser와 TestUser로 변경했다.
이 변경 후 `./gradlew --no-daemon compileTestKotlin`은 13초에 성공했다.
실제 테스트 실행과 서비스 재시작은 수행하지 않았다.

이후 CustomUserDetails(user: User) 생성자를 사용하도록 맞추고 필드는 User에서 직접 복사한다.
JWT 검증 함수는 사용자 ID를 반환하고 필터는 활성 User를 조회한 뒤 같은 생성자로 인증 정보를 구성한다.
필터에서 자격 증명을 지우는 처리는 복사본만 변경한다.
이 수정 후 `./gradlew --no-daemon compileTestKotlin`은 12초에 성공했다.
실제 테스트 실행과 서비스 재시작은 수행하지 않았다.

2026년 11월 24일 회원가입·비밀번호 변경의 요청 DTO를 추가하고 인증 서비스의 Input 검증을 제거했다.
이 변경 후 `./gradlew --no-daemon compileTestKotlin`은 11초에 성공했다.
실제 테스트 실행과 서비스 재시작은 수행하지 않았다.

같은 날 인증 요청 DTO 3개를 model/dto로 옮기고 나머지 요청 본문 14개도 전용 DTO로 전환했다.
모든 요청 본문에서 Input·JsonBody를 제거했으며 기존 성공 응답 형식은 유지했다.
JSON 타입 변환 설정과 PATCH·입력 검증의 회귀 테스트 소스를 추가한 뒤
`./gradlew --no-daemon compileTestKotlin`은 8초에 성공했다.
실제 테스트 실행과 서비스 재시작은 수행하지 않았다.

2026년 11월 27일 Redis 기반 Refresh Token과 쿠키 발급·재발급·로그아웃, 프론트 자동 재시도를 도입했다.
`./gradlew --no-daemon compileTestKotlin`과 `npm run build`, `docker compose config --quiet`가 성공했다.
MySQL·Redis Testcontainers를 사용하는 인증 E2E 소스를 추가했으며 실제 테스트와 서비스 재시작은 수행하지 않았다.

같은 날 현재 토큰과 새 토큰의 변수 이름을 currentRefreshToken·newRefreshToken으로 통일했다.
이름 변경 후 `./gradlew --no-daemon compileTestKotlin`은 10초에 성공했으며 실제 테스트와 서비스 재시작은 수행하지 않았다.
