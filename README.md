# The Scheduler

타임박싱 기반 일정 관리 앱. Monthly / Weekly / Daily 페이지로 확장 예정.

## 스택

- **Frontend**: React + Vite (포트 **5003**)
- **Backend**: Kotlin 2.4.21 + Spring Boot 4.2.0 + JPA + JWT (Java 21) (포트 **5004**)
- **DB**: MySQL 8 도커 (호스트 포트 **3307** — 로컬 mysqld가 3306 점유 중이라 옮김. DB명 `scheduler`, root 비번 `scheduler123`)
- **인증 저장소**: Redis 8 도커 (로컬 접속 `127.0.0.1:6379`, Refresh Token의 SHA-256 해시와 사용자 ID 저장)

## 백엔드 패키지 구조

`backend/src/main/kotlin/scheduler`는 계층별 패키지(Package by Layer)로 구성합니다.

```text
scheduler/
├── SchedulerApplication.kt
├── controller/      # HTTP 요청·응답 처리
├── service/         # 기존 비즈니스 서비스
├── repository/      # DB 조회·저장과 Repository 확장 함수
├── model/
│   ├── entity/      # JPA 엔티티
│   └── dto/         # 요청·응답 및 서비스 전달 데이터
├── config/          # Spring 설정
├── exception/       # API 예외와 공통 오류 응답 처리
└── support/         # 입력 검증, JWT, 날짜·응답 공통 함수
```

테스트는 `src/test/kotlin/scheduler` 아래의 해당 패키지에 두고, 공통 테스트 기반 클래스는 루트 패키지에서 관리합니다.

## 실행 (도커 전체)

```bash
docker compose up -d --build
```

- 프론트: http://localhost:5003
- 백엔드 API: http://localhost:5004/api

프록시가 필요한 Docker 빌더에서는 빌드 인자 `JAVA_TOOL_OPTIONS`에 JVM 프록시 호스트와 포트를 지정할 수 있습니다. 프록시 CA는 BuildKit 시크릿 `gradle_proxy_ca`로 전달할 수 있습니다.

## 실행 (로컬 개발)

```bash
# 1. MySQL과 Redis를 도커로
docker compose up -d --wait mysql redis

# 2. 백엔드 (JWT_SECRET은 직접 생성한 값을 사용: openssl rand -base64 48)
cd backend
DB_HOST=127.0.0.1 DB_PORT=3307 DB_PASSWORD=scheduler123 REDIS_PASSWORD=scheduler-local-redis JWT_SECRET=<직접 생성한 값> ./gradlew bootRun

# 3. 프론트
cd frontend && npm ci && npm run dev
```

## 기존 TypeORM 데이터베이스 사용

`V1-backend/`에 NestJS 원본이 있습니다. Kotlin 백엔드는 MySQL 8에서 같은 테이블, 컬럼, 사용자 ID, BCrypt 해시와 JWT 설정을 사용합니다. 기존 로그인 토큰을 유지하려면 이전과 같은 `JWT_SECRET`을 지정하세요.

- **새 빈 DB**에서는 Flyway가 첫 실행에 스키마를 생성합니다.
- **기존 DB**에서는 먼저 백업을 만들고 복제본에서 테이블과 컬럼을 [초기 스키마](backend/src/main/resources/db/migration/V1__legacy_schema.sql)와 비교하세요. Kotlin 전환 시에는 NestJS를 종료하고 첫 시작에만 `DB_BASELINE_ON_MIGRATE=true docker compose up -d --build`를 실행하세요. Flyway는 기존 스키마를 버전 1로 기록하고 Hibernate는 매핑을 검증합니다. 로컬 `bootRun`에도 동일한 환경 변수를 줄 수 있습니다. 후속 시작에서는 기본값을 사용하세요.
- Compose는 `scheduler` DB와 `mysql-data` 볼륨을 그대로 사용합니다. 볼륨을 삭제하거나 기존 DB를 초기화할 필요가 없습니다.

`DB_HOST`, `DB_PORT`, `DB_USER`, `DB_PASSWORD`, `DB_NAME`, `JWT_SECRET`, `PORT`를 설정할 수 있습니다. Compose 밖에서 기본 MySQL 컨테이너에 연결하는 포트는 3307입니다. 개발용 기본 JWT 키는 로컬 테스트용입니다.

Redis는 `REDIS_HOST`, `REDIS_PORT`, `REDIS_PASSWORD`로 연결합니다. Compose의 Redis 포트는 호스트의 loopback에만 공개하고 컨테이너끼리는 내부 네트워크로 연결합니다. AOF 데이터는 `redis-data` 볼륨에 보관합니다. 기본 Redis 비밀번호는 로컬 개발용이며 배포 시 변경합니다.

인증 설정은 `ACCESS_TOKEN_TTL`(기본 `15m`), `REFRESH_TOKEN_TTL`(기본 `14d`), `REFRESH_COOKIE_SECURE`(로컬 HTTP 기본 `false`), `CORS_ALLOWED_ORIGINS`로 조절합니다. HTTPS 배포에서는 `REFRESH_COOKIE_SECURE=true`를 지정합니다. CORS 기본 허용 주소는 `http://localhost:5003,http://127.0.0.1:5003`입니다. LAN IP나 배포 주소를 사용할 때는 정확한 프론트 Origin을 쉼표로 구분해 지정하며 와일드카드는 허용하지 않습니다. 현재 쿠키는 host-only, `SameSite=Lax`, `Path=/api/auth`입니다.

## 검증

`cd backend && ./gradlew test bootJar`를 실행하세요. 테스트는 Docker로 별도 MySQL 8과 Redis를 시작해 레거시 스키마와 MockMvc API를 검증합니다. 프런트엔드는 `cd frontend && npm ci && npm run build`로 빌드합니다.

## API

[전체 레거시 API 계약](docs/kotlin-backend-contract.md)을 참고하세요.

| 메서드 | 경로 | 설명 |
|---|---|---|
| POST | `/api/auth/register` | 회원가입 `{email, password, name}` → `ApiResponse.data: {accessToken, user}`, Refresh 쿠키 발급 |
| POST | `/api/auth/login` | 로그인 → `ApiResponse.data: {accessToken, user}`, Refresh 쿠키 발급 |
| POST | `/api/auth/refresh` | Refresh 쿠키 검증 → `ApiResponse.data: {accessToken}` |
| POST | `/api/auth/logout` | 현재 Refresh Token 취소·쿠키 삭제 → `ApiResponse.data: {ok:true}` |
| POST | `/api/auth/change-password` | Bearer 인증 후 `{currentPassword, newPassword}`로 비밀번호 변경 |
| GET | `/api/tasks?date=YYYY-MM-DD` | 해당 날짜 할일 목록 |
| POST | `/api/tasks` | 할일 추가 `{title, date, category?}` |
| PATCH | `/api/tasks/:id` | 수정 (completed, top3Order, startTime/endTime 등) |
| DELETE | `/api/tasks/:id` | 삭제 (soft delete) |

로그인·회원가입·재발급·로그아웃 요청에는 `X-Requested-With: XMLHttpRequest` 헤더가 필요합니다. 브라우저 요청은 `credentials: include`로 쿠키를 전송합니다. Access Token은 기존처럼 프론트 localStorage에 저장하며 보호 API의 `Authorization: Bearer ...`에 넣습니다. Refresh Token 원문은 HttpOnly 쿠키로만 전달하고 응답 JSON에 포함하지 않습니다.

프론트는 Bearer 인증 실패의 401과 `WWW-Authenticate: Bearer` 응답을 받으면 재발급 한 건을 공유한 뒤 원래 요청을 한 번만 재시도합니다. 현재 비밀번호 불일치 같은 업무 오류의 401에는 재발급하지 않습니다. Refresh Token이 유효하지 않으면 재로그인 화면으로 돌아가며, 저장소 장애의 503이나 네트워크 오류에는 세션을 지우지 않습니다.

## 설계 메모

- 삭제는 전부 **soft delete** (`deletedAt` 컬럼)
- 인증은 이메일/비번 + 짧은 JWT와 Redis 기반 Refresh Token입니다. Refresh Token은 만료까지 재사용하며 재발급할 때 TTL을 연장하지 않습니다. 로그아웃은 현재 Refresh Token을 취소하고, 이미 발급한 Access Token은 만료까지 유효합니다.
- `tasks.top3Order`(1~3)로 Today's Top 3, `startTime`/`endTime`으로 타임박싱 지원 — 스키마는 이미 준비됨
