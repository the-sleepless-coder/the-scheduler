# 스케줄러 에이전트 개발 규칙

이 지침은 현재 스케줄러의 Kotlin 백엔드인 `backend/`에 적용한다.
에이전트는 작업 전에 이 문서를 읽고, 사용자가 지정한 구현 방식을 코드에 적용한 뒤 도입이 완료된 내용만 문서에 반영한다.
새로운 사용자 지시가 기존 규칙을 변경하면 최신 지시를 우선하고 관련 문구도 갱신한다.

## 문서에 기록할 수 있는 내용

이 기준은 모든 에이전트가 `docs/` 아래 문서를 추가하거나 수정할 때 반드시 적용한다.

- 실제 코드에 도입된 구현과 현재 적용 중인 작업 규칙만 기록한다.
- 제안, 검토안, 초안, 향후 계획 및 아직 구현하지 않은 기능은 `docs/`에 추가하지 않는다. 이러한 내용은 대화에서 논의한다.
- 사용자가 구현을 승인했더라도 아직 코드에 반영하지 않았다면 도입된 내용으로 기록하지 않는다.
- 구현을 설명할 때는 실제 파일과 사용처를 확인한다. 제안한 클래스 이름, API, 설정값을 현재 구현처럼 적지 않는다.
- 새 작업 규칙은 사용자가 확정하고 실제 작업에 적용한 규칙만 기록한다.
- 기존 문서에 미구현 제안이 섞여 있으면 제거하고 실제 도입 상태와 일치시킨다.

## 실행 전 설명과 승인

1. 명령 실행이나 파일 변경 전에 무엇을 하려는지 사용자에게 설명하고 승인을 받는다.
2. 이미 승인한 범위는 이어서 수행하며 같은 승인을 반복해서 요청하지 않는다.
3. 컴파일, 실제 테스트 실행, 서비스 재시작을 구분한다. 컴파일만 승인한 경우 테스트나 재시작까지 진행하지 않는다.
4. 사용자가 테스트를 별도로 진행하도록 지시하면 그 범위를 따른다. 다른 작업 공간에서 검증했다고 보고하려면 실제 전달과 결과를 확인해야 한다.

## 엔티티별 Repository 사용

데이터 접근에는 각 엔티티 전용 Spring Data JPA Repository를 사용한다.
공통 `Records` 객체에 엔티티 종류와 조회 조건을 전달하는 방식으로 구현하지 않는다.
이름만 바꾼 범용 저장소를 만들어 같은 구조를 되살리지 않는다.

Repository는 `backend/src/main/kotlin/scheduler/repository/`에 두고
`interface EntityRepository : JpaRepository<Entity, Int>` 형태로 정의한다.
각 컨트롤러와 서비스는 필요한 구체적인 Repository를 생성자로 주입받아 사용한다.

| 엔티티 | 사용해야 하는 Repository |
| --- | --- |
| `User` | `UserRepository` |
| `UserSocialAccount` | `UserSocialAccountRepository` |
| `Task` | `TaskRepository` |
| `MemoItem` | `MemoItemRepository` |
| `MemoItemLog` | `MemoItemLogRepository` |
| `MonthMemo` | `MonthMemoRepository` |
| `MindTopic` | `MindTopicRepository` |
| `HiddenFolder` | `HiddenFolderRepository` |
| `RecurringItem` | `RecurringItemRepository` |
| `WeekItem` | `WeekItemRepository` |
| `PeriodItem` | `PeriodItemRepository` |

- 조회 목적과 반환 타입을 Repository 메서드에 명시한다. 조건은 메서드 이름으로 정의하거나 고정된 `@Query`에 작성한다.
- 컨트롤러나 서비스가 엔티티 클래스, 임의의 JPQL 조건 문자열, 정렬 문자열을 범용 조회 함수에 넘기지 않도록 한다.
- 컨트롤러나 서비스에서 `EntityManager`로 직접 쿼리를 작성하지 않고 해당 엔티티의 Repository로 옮긴다.
- 새로운 엔티티가 추가되면 그 엔티티 전용 Repository도 만든다.
- 기존 범용 저장소를 발견하면 호출부를 전용 Repository로 바꾼 뒤, 사용처가 없는 범용 저장소와 확장 함수를 제거한다.

## Repository 변경 시 유지할 동작

- 사용자 소유 데이터 조회에는 인증된 사용자의 `userId` 조건을 포함한다. ID만으로 조회하여 다른 사용자 데이터에 접근하지 않도록 한다.
- 새 사용자 소유 엔티티를 저장할 때 인증된 사용자의 `userId`를 지정한다.
- 일반 조회는 `deletedAt is null` 조건을 유지한다. 삭제는 `deletedAt`을 기록하는 soft delete로 처리하며 `delete`나 `deleteById`로 물리 삭제하지 않는다.
- 반복 일정 중복 생성 방지와 폴더 이름 변경처럼 삭제된 행까지 필요한 조회는 별도 메서드로 명확히 표현한다. 특히 삭제된 반복 일정의 발생 행도 이미 생성된 일정으로 취급한다.
- 기존 정렬 순서, 날짜 경계 포함 여부, 소유권 확인, 사용자 쓰기 잠금, 트랜잭션과 flush 시점을 유지한다.
- 카테고리와 메모 제목을 SQL로 비교하던 곳은 데이터베이스의 문자열 비교 규칙을 유지한다.
- 패키지나 Repository 구조를 정리하는 작업으로 기존 테이블, 컬럼, 사용자 ID 또는 저장된 데이터를 변경하지 않는다.

## Record 공통 상위 클래스의 의미

현재 [Record](../backend/src/main/kotlin/scheduler/model/entity/Record.kt)는
`id`, `createdAt`, `deletedAt` 매핑을 공유하는 추상 `@MappedSuperclass`다.
`Record` 자체의 테이블은 없으며 공통 필드는 각 하위 엔티티의 테이블에 매핑된다.

[OwnedRecord](../backend/src/main/kotlin/scheduler/model/entity/OwnedRecord.kt)는 여기에
`userId`와 `User` 연관관계를 더한다. 일정과 메모 등의 사용자 소유 엔티티는 `OwnedRecord`를 상속한다.
`User`와 `UserSocialAccount`는 상속 없이 ID·생성·삭제 시각 등 필요한 필드를 직접 선언한다.
`UserSocialAccount`는 필수 생성자 인자로 User·SocialProvider·providerUserId를 받으며
제공자를 GOOGLE로 자동 초기화하지 않는다. `user`는 `@ManyToOne`으로 매핑하고 DB의 userId에는 실제 FK를 둔다.
소셜 계정 식별자는 대소문자를 구분하며 제공자+식별자와 사용자+제공자에 각각 UNIQUE를 적용한다.
이 상속 관계는 제거한 `Records` 범용 데이터 접근 객체와 역할이 다르다.
상위 클래스에 범용 조회·저장 기능을 추가하여 Repository를 대신하게 만들지 않는다.

## 작업 후 문서 갱신

에이전트는 작업을 마칠 때 다음 절차도 반드시 수행한다.

1. 이번 작업에서 실제 도입한 구현 방식과 현재 적용한 사용자 작업 규칙을 확인한다.
2. 도입이 완료된 내용만 이 문서의 알맞은 항목에 구체적인 지시문으로 추가하거나 수정한다. 이후 코드에서도 도입된 방식을 따르도록 명시한다.
3. 기존 문구와 모순되면 관련 항목을 함께 고치고 중복된 규칙은 합친다. 미결정 사항과 미구현 제안은 기록하지 않는다.
4. 구현 지시가 승인된 범위에 있으면 코드도 그 지시에 맞게 변경한다. 문서만 작성하고 구현이 끝났다고 보고하지 않는다.
5. 완료 보고에는 실제 변경 사항과 실행한 검증 결과를 구분하여 적는다. 컴파일 성공을 실제 DB 연동 테스트 성공으로 표현하지 않는다.
6. 검증 결과나 현재 구현 상태를 문서에 적었다면 후속 작업에서 달라진 내용도 갱신한다.

## 엔티티별 Repository 전환 결과

2026년 11월 22일 전환 작업 기준으로 `Records`와 그 확장 함수는 제거했다.
기존 `UserRepository`에 더해 전용 Repository 9개를 추가하고,
컨트롤러 8개와 서비스 3개의 호출부를 변경했다.
백엔드 소스에서 `Records`와 `records` 참조가 없는 것을 확인했다.

이 전환 코드의 `./gradlew --no-daemon compileTestKotlin`은 성공했다.
전환 이후 실제 DB 연동 테스트는 아직 실행하지 않았다.

## 사용자 역할과 상품 등급

- User.role은 UserRole(USER, ADMIN)로 관리 권한을, User.tier는 UserTier(FREE, PRO)로 상품 등급을 표현한다. 상품 등급을 관리자 권한으로 취급하지 않는다.
- 신규 자체·Google 회원은 서버의 User 기본값 USER·FREE로 생성한다. RegisterRequest와 GoogleSignupRequest에는 role·tier를 추가하거나 가입 요청값을 엔티티에 복사하지 않는다. 기존 규칙에 따라 정의하지 않은 요청 필드는 무시한다.
- User.role·tier에는 @Enumerated(EnumType.STRING)과 @Column을 사용하여 enum 이름을 저장하며 @JdbcTypeCode는 명시하지 않는다. 실제 컬럼은 V3 마이그레이션에서 VARCHAR(20)으로 생성한다. 스키마 생성·변경은 Hibernate가 아닌 Flyway에서 수행한다.
- V3__user_role_and_tier.sql은 NOT NULL DEFAULT 'USER'·'FREE' 컬럼을 추가하여 기존 회원도 기본값으로 채운다. 기존 V1·V2를 수정하지 않고 새 마이그레이션을 적용한다.
- role·tier 필드 저장과 접근 제어의 도입 여부를 구분한다. 현재 CustomUserDetails.authorities는 빈 목록이고 /admin/**는 authenticated 상태다. ADMIN 전용 접근 제어나 유료 등급 제한을 구현했다고 보고하지 않는다.

## JWT 인증 코드 구성

현재 도입된 인증 구조는 [JWT 인증 구조](backend-authentication.md)를 따른다.

- JWT 발급과 검증은 support/JwtTokenProvider에서 담당한다. issueAccessToken(id, email)은 사용자 ID와 이메일을 직접 받고 readAccessToken은 검증된 토큰의 사용자 ID를 반환한다.
- HTTP 요청에서 JWT를 읽고 Authentication을 SecurityContext에 등록하는 처리는 filter/JwtAuthenticationFilter에서 담당한다.
- config/SecurityConfig는 접근 규칙과 필터 연결을 설정한다. 필터는 이 설정에서 생성하여 Security 체인에 한 번 등록한다.
- 필터의 요청 처리 코드를 설정 클래스 안의 익명 클래스로 다시 합치지 않는다.
- 컨트롤러는 @AuthenticationPrincipal user: CustomUserDetails로 현재 사용자 정보를 받고 user.id·user.email로 직접 접근한다.

## URL 접근 규칙

- SecurityConfig의 규칙은 공개 POST 로그인·회원가입·재발급·로그아웃 및 Google 결과·로그인·가입·취소, GET Google options → /admin/** 및 /api/** 인증 필요 → 나머지 permitAll 순서로 적용한다. 공개된 재발급 API는 Refresh Token으로 별도 인증한다.
- Google 연결 시작·확정과 연결 상태 조회는 JWT 인증이 필요하다. OAuth2SecurityConfig의 앞선 별도 체인은 Google 시작·콜백 두 경로만 처리한다. OAuth HTTP 세션으로 API 인증을 대신하지 않는다.
- 사용자 일정과 메모 등의 /api/** 경로를 나머지 공개 경로와 혼동하지 않는다. 공개 API를 추가할 때는 /api/** 인증 규칙 앞에 해당 공개 규칙을 명시한다.
- URL 인증과 데이터 소유권 검사를 함께 유지한다. 사용자별 데이터 조회·변경·삭제에는 인증된 CustomUserDetails.id에 해당하는 userId 조건을 적용한다.
- /admin/**의 현재 authenticated 규칙은 로그인 여부 검사다. 관리자 역할 검사로 설명하지 않는다.

## Google 인증 구현 규칙

- 현재 구현과 HTTP 계약은 [Google 인증 및 계정 연결](google-authentication.md)을 따른다.
- Google 시작·콜백은 OAuth2SecurityConfig와 Spring Security 필터로 처리하고 별도 콜백 컨트롤러를 만들지 않는다. 성공·실패 후처리는 handler 패키지에 둔다.
- OAuth 임시 상태는 GoogleOAuthSession의 로컬 HTTP 세션에만 저장한다. 이 용도로 Redis를 도입하지 않는다. 기존 Refresh Token Redis 저장은 유지한다.
- 같은 이메일만으로 계정을 연결하지 않는다. 연결 시작은 기존 JWT와 비밀번호 재인증을 요구하고 Google 인증 응답의 state·목적·사용자 ID를 같은 절차에 묶는다. 최종 연결은 같은 사용자 JWT와 명시적 동의를 확인한다.
- 최종 가입·연결 POST가 서버 세션의 Google 식별 정보를 사용하도록 한다. 요청 본문의 사용자 ID·제공자·sub를 신뢰하지 않는다. 완료·취소 시 임시 절차를 폐기한다.
- 스키마 변경은 V2 마이그레이션에 기록했다. 실행한 V1을 수정하거나 ddl-auto를 update로 바꿔 우회하지 않는다.

## 전역 예외 처리

- HTTP 예외 응답은 exception/GlobalExceptionHandler의 @RestControllerAdvice 및 @ExceptionHandler에서 생성한다. 기존 HttpErrors로 분산하지 않는다.
- SecurityConfig에는 SecurityExceptionHandler를 AuthenticationEntryPoint와 AccessDeniedHandler로 연결하는 설정만 둔다. 상태·헤더·메시지·JSON 응답 생성 코드를 설정 클래스에 다시 넣지 않는다.
- SecurityExceptionHandler는 handlerExceptionResolver Bean으로 보안 예외를 전역 핸들러에 전달한다. 필터 단계의 예외가 @RestControllerAdvice에 자동으로 전달된다고 가정하지 않는다.
- Resolver가 처리하지 못한 예외는 다시 던지며 빈 성공 응답으로 종료하지 않는다.
- 인증 실패는 401, 인증된 사용자의 접근 거부는 403으로 구분한다. AuthenticationServiceException은 서버 오류 로그를 남기고 ErrorCode.INTERNAL_SERVER_ERROR의 500 응답으로 처리한다. 사용자 인증 실패인 401로 바꾸지 않는다.
- GlobalExceptionHandler가 처리하는 응답은 model/ApiResponse<T>의 code·message·timestamp·data 형식을 사용한다. statusCode·error를 담은 Map 응답으로 되돌리지 않는다.
- 오류 응답의 HTTP 상태와 code를 일치시키고, 데이터가 없는 오류에는 ApiResponse<Any>를 사용한다. data는 기본값 null이다. 각 핸들러는 ResponseEntity(response, 상태코드)를 직접 반환한다. 다른 핸들러를 응답 생성용 공통 함수처럼 호출하지 않는다.
- ErrorCode에 HTTP 상태와 기본 메시지를 정의하고 ApiException은 ErrorCode와 메시지를 보관한다. Exceptions.kt에는 예외 클래스만 정의한다. badRequest·notFound·conflict·unauthorized처럼 내부에서 throw하는 헬퍼를 다시 만들지 않는다.
- 서비스·컨트롤러·입력 검증의 예외 발생 위치에서 throw 예외클래스()를 직접 작성한다. BadRequest와 NotFound는 기존 상세 메시지를 생성자에 전달한다.
- 인증 정보 불일치는 Unauthorized, 활성 사용자가 없어 인증을 요구하는 경우는 LoginRequired, 현재 비밀번호 불일치는 InvalidCurrentPassword, 이메일 중복은 EmailAlreadyExists를 사용한다. 각각의 ErrorCode를 사용하여 메시지를 구분한다.
- ApiResponse.message는 String이므로 여러 검증 오류 메시지는 순서를 유지해 쉼표와 공백으로 연결한다.

## ApiResponse 모델의 적용 범위

- 공통 응답 모델은 backend/src/main/kotlin/scheduler/model/ApiResponse.kt에 둔다. code 기본값 200, message 기본값 SUCCESS, 생성 시점의 LocalDateTime timestamp, nullable data를 사용한다.
- AuthService의 회원가입·로그인은 컨트롤러에 내부용 AuthSession을 반환한다. AuthController는 Refresh Token을 쿠키에 넣고 ApiResponse<RegisterResponseDto> 또는 ApiResponse<LoginResponseDto>를 구성한다. 비밀번호 변경은 기존 ApiResponse<ChangePasswordResponseDto>를 사용한다. 회원가입은 HTTP 상태와 본문 code 모두 201이며 로그인·비밀번호 변경은 200이다.
- 인증 외 컨트롤러의 성공 응답은 기존 Map·엔티티·목록 형태를 사용한다. 인증 응답 전환을 전체 성공 응답 전환으로 설명하지 않는다.
- 프론트의 api.register·api.login·api.changePassword·api.logout과 내부 재발급 함수에서 인증 응답의 data를 꺼낸다. 로그인·회원가입의 UserInfoDto.username은 기존 화면과 저장 형식에 맞춰 UserInfo.name으로 매핑한다. 다른 API의 성공 응답에는 공통 data 해제를 적용하지 않는다.

## 인증 관련 DTO 파일 구성

- CustomUserDetails는 CustomUserDetails(user: User) 생성자를 사용하고 본문에서 val id = user.id, val email = user.email, val name = user.name으로 필드를 구성한다. ID와 이메일을 다시 묶는 중간 객체를 프로퍼티로 추가하거나 개별 값을 받는 생성자로 바꾸지 않는다.
- 로그인 응답 DTO 정의는 model/dto/LoginResponseDto.kt로 분리한다. accessToken과 UserInfoDto 타입의 user 필드를 가진다.
- 회원가입 응답 DTO는 model/dto/RegisterResponseDto.kt에 두며 accessToken과 UserInfoDto 타입의 user 필드를 가진다. 비밀번호 변경 응답 DTO는 model/dto/ChangePasswordResponseDto.kt에 두며 ok 필드를 가진다.
- 사용자 응답 DTO 정의는 model/dto/UserInfoDto.kt로 분리한다. 현재 필드는 id·email·username이며 클래스 이름은 UserInfoDto를 사용한다. 로그인 응답의 username에는 DB의 사용자 이름인 CustomUserDetails.name을 담는다. CustomUserDetails.username은 인증 식별자인 이메일을 반환하므로 혼동하지 않는다.
- 응답 DTO들은 각각 별도 파일에 정의한다. DTO 정의와 실제 응답 구성의 적용 여부는 구분해서 기록한다.

## 인증 요청 DTO와 입력 검증

- 인증 요청은 model/dto 아래의 LoginRequest·RegisterRequest·ChangePasswordRequest로 받는다. AuthController의 각 요청 DTO에 @Valid @RequestBody를 붙인다.
- RegisterRequest는 email·password·name을, ChangePasswordRequest는 currentPassword·newPassword를 가진다. 모든 필드는 기본값 없는 non-null String이다.
- 빈 문자열·공백만 있는 값은 @NotBlank로 검사하고, 이메일은 로그인과 동일하게 @Email을 사용한다. 비밀번호·새 비밀번호는 최소 8자, 이름은 1~30자로 검증한다.
- 길이 검증은 기존 Input의 codePointCount 기준을 유지하도록 @CodePointLength를 사용한다. 관련 의존성은 기존 validation starter에 포함된 Hibernate Validator를 사용한다.
- AuthService는 DTO 필드에 직접 접근한다. 인증 처리에 JsonBody·Input·input.validate() 및 입력 필드의 !!를 다시 추가하지 않는다.
- 형식 검증은 DTO 어노테이션과 컨트롤러의 @Valid로 수행하며 실패 응답은 GlobalExceptionHandler에서 생성한다. 이메일 중복 조회·현재 비밀번호 비교 등 업무 검사는 AuthService에서 수행하고 구체적인 예외를 던진다.

## 요청별 DTO 구성

- 요청 본문은 model/dto 아래의 요청별 DTO로 받는다. 현재 인증 3개와 일정·메모 등 도메인 요청 14개를 포함한 모든 @RequestBody에 전용 DTO와 @Valid를 적용한다. 필드나 검증 조건이 다른 생성·수정 요청은 별도 DTO로 정의한다.
- 컨트롤러는 DTO의 타입이 지정된 필드에 직접 접근한다. 제거한 Input·JsonBody 및 Map 기반의 범용 입력 검증기를 다시 만들지 않는다. 쿼리·경로 파라미터와 성공 응답 형식은 이번 요청 본문 전환과 구분한다.
- 길이·문자열 형식·숫자 범위 검증은 DTO 어노테이션에 둔다. 기존 코드 포인트 단위의 길이 검증은 @CodePointLength로 유지한다. 소유권·중복·시작일과 종료일 비교 등 업무 검사는 기존 컨트롤러나 서비스에서 수행한다.
- 날짜 계산에 사용하는 요청 날짜는 LocalDate로 받는다. 기존에 문자열 형식만 검사하던 월 메모 날짜와 월·토픽 키는 문자열과 @Pattern을 유지한다. 월 메모의 빈 content는 저장 생략·삭제 동작에 사용하므로 @NotBlank를 추가하지 않는다.
- UpdateTaskRequest·UpdateMemoItemRequest·UpdateMindTopicRequest는 변경 가능한 프로퍼티의 setter로 필드 전달 여부를 기록한다. nullable 필드의 생략은 기존 값 유지, 명시적 null은 기존 필드별 동작을 따른다. null로 지울 수 있는 필드를 단순한 ?.let만으로 처리하지 않는다.
- 필드 전달 여부는 @JsonSetter(nulls = Nulls.SET)에서 기록하고 전달 여부 프로퍼티에는 @JsonIgnore를 붙인다. 클라이언트가 categoryProvided·contentProvided 등의 내부 상태를 요청으로 설정하게 하지 않는다. isChore·isFolder의 JSON 필드 이름도 유지한다.
- config/JacksonConfig에서 문자열·숫자·불리언 사이의 자동 변환과 실수의 정수 변환을 막는다. DTO에 정의하지 않은 JSON 필드는 기존 입력 처리처럼 무시한다. 형식이 맞지 않는 JSON은 전역 핸들러의 400 응답으로 처리한다.

## 사용자 비밀번호 인증 구성

- AuthController는 요청을 받아 AuthService에 위임한다. 회원가입·로그인·비밀번호 변경의 트랜잭션과 처리 흐름은 AuthService에 둔다.
- 로그인은 AuthService → AuthenticationManager(ProviderManager) → DaoAuthenticationProvider 순서로 처리한다. 서비스나 컨트롤러에서 로그인 비밀번호를 직접 비교하는 방식으로 되돌리지 않는다.
- CustomUserDetailsService는 UserDetailsService를 구현하고 UserRepository로 삭제되지 않은 사용자를 이메일로 조회한다. SecurityConfig에서 Repository를 호출하지 않는다.
- SecurityConfig는 PasswordEncoder와 AuthenticationManager Bean을 구성하며, DaoAuthenticationProvider에 UserDetailsService와 PasswordEncoder를 연결한다.
- CustomUserDetails는 UserDetails와 CredentialsContainer를 구현한다. 인증 성공 시 지워지는 비밀번호 해시는 엔티티와 분리된 복사본이어야 하며, 자격 증명 삭제가 DB 비밀번호 변경으로 이어지면 안 된다.
- AuthService는 인증 결과의 CustomUserDetails.id·email·name을 AuthSessionService에 전달한다. AuthSessionService가 JWT와 기존 Redis Refresh Token을 발급하며 Google 로그인·가입도 같은 서비스를 사용한다. JWT 인증 필터와 컨트롤러는 CustomUserDetails를 principal로 사용한다.
- CustomUserDetailsService는 조회한 User를 CustomUserDetails(user)에 전달한다. CustomUserDetails의 비밀번호 해시는 user.password의 복사본이다.
- JWT 필터는 검증된 사용자 ID로 UserRepository.findByIdAndDeletedAtIsNull을 호출하고, 실제 User로 CustomUserDetails를 생성한다. 사용자가 없거나 삭제된 경우 invalidToken으로 처리한다. SecurityContext에 넣기 전에 eraseCredentials로 복사한 비밀번호 해시를 지우며 User 엔티티의 비밀번호는 변경하지 않는다.
- 테스트 사용자 생성 헬퍼는 createUser를, 반환 모델은 TestUser를 사용한다.
- 회원가입·로그인·비밀번호 변경은 같은 PasswordEncoder Bean을 사용한다. 현재 BcryptPasswordEncoder는 기존 bcryptjs의 앞 72 UTF-8 바이트 처리와 cost 10, 저장된 BCrypt 해시 형식을 유지한다.
- 로그인은 BadCredentialsException을 잡아 ErrorCode.UNAUTHORIZED를 사용하는 Unauthorized 예외를 직접 던진다. Kotlin catch 문법은 catch (변수명: 예외타입)을 사용한다.
- 로그인·회원가입·비밀번호 변경은 각각 LoginRequest·RegisterRequest·ChangePasswordRequest와 @Valid를 사용한다.
- 회원가입은 사용자 저장 후 JWT와 UserInfoDto를 반환한다. 이메일 사전 조회와 저장 시 DataIntegrityViolationException에서 EmailAlreadyExists를 던져 중복 가입을 처리한다.
- 비밀번호 변경은 활성 사용자 쓰기 잠금과 트랜잭션을 유지한다.

## Redis Refresh Token과 쿠키 인증

- RefreshTokenService는 인증에 성공한 사용자 또는 저장이 완료된 새 사용자에 대해 SecureRandom 32바이트를 생성하고 Base64URL 무패딩 문자열로 표현한다. Refresh Token은 JWT가 아니며 사용자 ID나 이메일로 생성하지 않는다.
- 로그인·회원가입 요청 쿠키에서 받은 기존 값은 currentRefreshToken, 새로 생성하는 값은 newRefreshToken으로 명명한다. 새 값을 저장한 뒤 현재 값을 취소한다.
- 발급은 난수를 한 번 생성하고 Redis 저장을 한 번 시도한다. 키가 이미 있으면 재시도하지 않고 RefreshTokenIssueFailed를 던져 500 ApiResponse를 반환하며 현재 토큰은 취소하지 않는다. 저장소 접근 오류의 503과 구분한다.
- RefreshTokenRepository는 토큰 원문을 UTF-8로 인코딩해 SHA-256으로 해시하고 소문자 hex로 표현한 `refreshToken:<hash>` 키에 사용자 ID 문자열을 저장한다. 저장·조회·취소는 같은 해시 규칙을 사용한다. 원문·쿠키·Authorization을 로그에 기록하지 않는다.
- 이 Redis 전용 Repository는 StringRedisTemplate을 사용하는 구체적인 클래스다. JPA 엔티티 Repository의 대체물이나 범용 Records 저장소로 확장하지 않는다. Redis repository 자동 스캔은 비활성화한다.
- setIfAbsent로 기존 키를 덮어쓰지 않으며 사용자 ID와 TTL을 한 번에 저장한다. 만료까지 같은 토큰을 사용하며 조회 시 TTL을 연장하지 않는다. 로그인·회원가입 성공 시 브라우저가 보내 온 이전 Refresh Token을 취소한다.
- AuthSession은 서비스와 컨트롤러 사이에서만 사용한다. Refresh Token을 public 응답 DTO에 추가하지 않는다. AuthSession의 refreshToken에는 JsonIgnore를 적용하고 토큰이 출력되는 data class toString을 만들지 않는다.
- AuthController는 로그인·회원가입에 RefreshTokenCookie로 HttpOnly, SameSite=Lax, host-only, Path=/api/auth 쿠키를 설정한다. 쿠키 Secure는 설정값을 따르며 로컬 HTTP 기본값은 false이고 HTTPS 배포에서는 true로 지정한다. 발급·삭제 시 같은 쿠키 이름과 Path를 사용한다.
- POST /api/auth/refresh는 쿠키만으로 Redis 기록과 활성 사용자를 조회하고 ApiResponse<RefreshResponseDto>에 새 accessToken을 담는다. 요청의 사용자 ID나 만료된 Access Token으로 사용자를 식별하지 않는다. 누락·잘못된 형식·미등록·만료·삭제된 사용자는 InvalidRefreshToken의 401이며 쿠키도 삭제한다.
- POST /api/auth/logout은 현재 Refresh Token의 Redis 키와 쿠키를 삭제하고 ApiResponse<LogoutResponseDto>를 반환한다. 누락된 쿠키의 로그아웃도 성공한다. 이미 발급된 Access Token은 자체 만료까지 유효하다.
- Redis DataAccessException은 RefreshTokenStorageUnavailable로 전달하고 전역 핸들러에서 503 ApiResponse와 오류 로그를 만든다. Redis 장애를 인증 실패 401로 바꾸거나 장애 때문에 브라우저 쿠키를 삭제하지 않는다.
- AuthProperties의 기본값은 Access 15분, Refresh 14일이다. ACCESS_TOKEN_TTL, REFRESH_TOKEN_TTL, REFRESH_COOKIE_SECURE, CORS_ALLOWED_ORIGINS와 REDIS_HOST·REDIS_PORT·REDIS_PASSWORD로 설정한다. 기존 JWT 검증은 원래 토큰의 exp를 따르며 새 기본 TTL을 소급 적용하지 않는다.
- 쿠키를 사용하는 기존 공개 POST와 Google 결과·로그인·가입·취소·연결 시작·확정 POST는 CookieAuthenticationFilter가 X-Requested-With: XMLHttpRequest를 검사한다. 연결 시작·확정 경로를 검사 대상에 추가하더라도 공개 경로로 만들지 않는다. CORS는 명시한 Origin 목록만 허용하며 와일드카드와 null Origin을 설정하지 않는다. 두 필터는 JWT Security 체인에만 한 번 등록한다.
- Bearer 인증 누락·실패에는 전역 핸들러가 WWW-Authenticate: Bearer 헤더를 반환하고 CORS로 이 헤더를 노출한다. 현재 비밀번호 불일치 등 업무 예외의 401에는 이 헤더를 추가하지 않는다.
- 프론트 공통 request는 credentials: include와 전용 요청 헤더를 사용한다. Bearer 401에만 재발급하고 동시 요청은 한 재발급 Promise를 공유한 뒤 원래 요청을 한 번 재시도한다. 재발급 401은 로컬 세션을 지우며 저장소·네트워크 오류에는 세션을 유지한다. 세션 버전을 확인해 로그아웃·새 로그인 이후의 오래된 재발급 결과가 토큰을 덮어쓰지 못하게 한다.
- Access Token과 사용자 정보의 기존 localStorage 저장은 유지하고 Refresh Token 원문은 JavaScript 저장소에 복사하지 않는다. 로그아웃 UI는 서버의 취소 성공 후 로컬 세션을 지운다.
- Compose의 Redis는 비밀번호 인증과 AOF를 사용하며 redis-data 볼륨에 저장한다. 호스트 포트는 127.0.0.1에만 공개하고 백엔드 컨테이너는 내부 Redis 주소를 사용한다. 운영 환경에서 개발용 기본 비밀번호를 사용하지 않는다.
- 인증 E2E 소스는 실제 Testcontainers MySQL·Redis와 공통 정리를 사용한다. 해시 키·TTL·쿠키, 재발급 사용자 식별, 무효 토큰, 로그아웃·재로그인, CSRF, Bearer 신호 및 Redis 오류 응답을 검증 대상으로 둔다.

## 현재 변경의 검증 결과

2026년 11월 23일 인증 응답 및 ErrorCode 기반 예외 전환 후 `backend/`의
`./gradlew --no-daemon compileTestKotlin`과 `frontend/`의 `npm run build`가 성공했다.
기존 테스트 소스도 새 인증 응답·예외 형식에 맞췄다. 삭제된 `/api/auth/me`를 다시 만들지 않고
JWT 인증 확인은 기존 일정 조회 경로를 사용하도록 바꿨다.
이 결과는 소스 컴파일과 프론트 빌드 확인이며, 실제 테스트 실행이나 실행 중 서비스 재시작 결과가 아니다.

이후 인증 사용자 정보를 CustomUserDetails의 직접 필드로 통일하고 JWT 발급 인자·검증 반환값,
컨트롤러 9개 및 테스트 사용자 생성 헬퍼를 함께 변경했다.
이 변경 후 `./gradlew --no-daemon compileTestKotlin`은 13초에 성공했다.
실제 테스트 실행과 서비스 재시작은 수행하지 않았다.

CustomUserDetails의 생성자는 이후 User를 받도록 맞췄으며 로그인과 JWT 요청 모두 실제 User로 구성한다.
JWT 요청은 검증된 ID로 활성 사용자를 조회한 뒤 복사한 비밀번호 해시를 지우고 인증 정보를 등록한다.
이 수정 후 `./gradlew --no-daemon compileTestKotlin`은 12초에 성공했다.
실제 테스트 실행과 서비스 재시작은 수행하지 않았다.

2026년 11월 24일 RegisterRequest·ChangePasswordRequest를 추가하고 AuthController·AuthService에 적용했다.
인증 입력의 형식 검증을 DTO 어노테이션과 @Valid로 옮긴 후
`./gradlew --no-daemon compileTestKotlin`은 11초에 성공했다.
실제 테스트 실행과 서비스 재시작은 수행하지 않았다.

같은 날 인증 외 요청 본문 14개를 전용 DTO로 전환하고 인증 요청 DTO 3개도 model/dto로 옮겼다.
컨트롤러 8개에서 Input·JsonBody 사용을 제거한 뒤 해당 클래스와 기존 Input 단위 테스트를 삭제했다.
요청 검증·PATCH의 필드 생략 및 null 처리·월 메모의 빈 내용 동작에 대한 E2E 테스트 소스를 추가했다.
이 변경 후 `./gradlew --no-daemon compileTestKotlin`은 8초에 성공했다.
실제 테스트 실행과 서비스 재시작은 수행하지 않았다.

2026년 11월 27일 Redis Refresh Token 도입 후 `./gradlew --no-daemon compileTestKotlin`은 19초에 성공했고,
프론트의 `npm run build`와 `docker compose config --quiet`도 성공했다.
실제 MySQL·Redis 연동 테스트 실행과 실행 중 서비스의 재시작은 수행하지 않았다.

같은 날 로그인·회원가입의 기존 토큰 인자를 currentRefreshToken, 생성한 값을 newRefreshToken으로 변경했다.
이름 변경 후 `./gradlew --no-daemon compileTestKotlin`은 10초에 성공했다. 실제 테스트와 서비스 재시작은 수행하지 않았다.

2026년 12월 2일 Google OAuth2 성공·실패 핸들러, 로컬 HTTP 세션 기반 가입·연결 동의,
독립 User·UserSocialAccount와 V2 FK 마이그레이션, 프론트 로그인·동의·연결 화면을 추가했다.
최종 `./gradlew --no-daemon compileTestKotlin`은 9초에 성공했고 프론트 `npm run build`,
`docker compose config --quiet`, `git diff --check`도 성공했다.
GoogleAuthControllerE2ETest·GoogleOAuthSessionTest 소스를 추가했으나 실제 테스트는 실행하지 않았다.
실행 중 DB의 마이그레이션·서비스 재시작·실제 Google 계정 로그인은 수행하지 않았다.

같은 날 User.role(USER·ADMIN)과 User.tier(FREE·PRO), VARCHAR 이름 매핑 및
기존 회원 기본값을 추가하는 V3 마이그레이션을 도입했다. 자체·Google 가입의 권한·등급 입력 무시와
기존 ADMIN·PRO 회원 로그인 시 값 유지를 확인하는 검증 소스를 추가했다.
`./gradlew --no-daemon compileTestKotlin`은 8초에 성공했다. 실제 테스트 실행·DB 적용·서비스 재시작은 수행하지 않았다.

이후 User.role·tier의 @JdbcTypeCode를 제거하고 @Enumerated(EnumType.STRING)과 @Column을 유지했다.
로컬 Google 설정은 Git에서 제외되는 루트 .env에 보관하고 Docker Compose 환경변수로 주입한다.
문서·소스·예시 파일에 실제 Google 비밀키를 기록하지 않는다.
MockMvc 공통 요청 도우미는 쿼리 문자열을 제외한 servletPath를 설정하여 쿠키 요청 필터를 실행한다.
이 상태에서 AuthControllerE2ETest 18개, GoogleAuthControllerE2ETest 16개,
GoogleOAuthSessionTest 4개가 모두 통과했고 compileTestKotlin·프론트 빌드도 성공했다.
로컬 DB 백업 후 컨테이너를 갱신하여 Flyway V2·V3 적용과 기존 회원 수·USER·FREE 기본값을 확인했다.
실행 중 서버에 대한 Postman 요청 8개·검증 항목 9개도 통과했다.
실제 Google 계정 로그인·동의와 정상 Authorization Code 교환 완료는 아직 검증하지 않았다.
