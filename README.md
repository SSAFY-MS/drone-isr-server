# drone-isr-server
드론 ISR 관제 플랫폼 - 경보·상태 관리 백엔드(Spring Boot) + 관제 대시보드 + MySQL

## DB 접근 방식 스위치 (MyBatis / JPA)

DB 접근 방식은 설정값 `isr.persistence` 하나로 고른다(환경 변수 `PERSISTENCE`). 서비스는 저장소 인터페이스(`*/repository`)만 알아 스위치를 바꿔도 코드는 그대로다.

| 값 | 쓰는 구현 | 꺼지는 것 | 스키마 |
|---|---|---|---|
| `mybatis` (기본) | 매퍼 `*/repository/mybatis` + `resources/mapper/**/*.xml` | Hibernate, Spring Data JPA | 기동할 때 `resources/db/schema-<DB>.sql` 실행(이미 있으면 건너뜀) |
| `jpa` | Spring Data JPA `*/repository/jpa` | MyBatis | `spring.jpa.hibernate.ddl-auto` |

쓰는 SQL은 접속한 DB(`DB_URL`)로 정해진다. 매퍼 XML에서 `databaseId="mysql"`처럼 DB가 적힌 SQL은 그 DB에서만, 안 적힌 SQL은 모든 DB에서 쓴다(`config/MyBatisConfig`).

| DB | `DB_URL` 예 |
|---|---|
| MySQL 8 (기본) | `jdbc:mysql://localhost:3307/drone?connectionTimeZone=UTC` (`docker compose up -d`, 호스트 3307. 시각을 UTC로 저장해 두 방식이 같은 값을 읽는다) |
| PostgreSQL 16 | `jdbc:postgresql://localhost:5432/drone` (컨테이너는 따로 띄운다) |

테스트는 H2를 MySQL 모드로 띄워 `schema-mysql.sql`과 MySQL용 SQL로 돈다.

```powershell
$env:PERSISTENCE = 'jpa'; .\gradlew.bat bootRun     # JPA로 실행
.\gradlew.bat test -Ppersistence=jpa              # 테스트를 JPA로(기본은 mybatis)
```

## 계정과 권한 (회원 관리)

계정은 `member` 테이블에 있고 비밀번호는 BCrypt 해시로만 저장한다. 처음 기동할 때 아래 두 계정이 없으면 만든다(`member/service/MemberSeeder`). 그 뒤의 추가, 수정, 탈퇴는 관리자가 대시보드의 회원 관리 화면에서 한다.

| 권한 | 설정값(환경 변수) | 할 수 있는 것 |
|---|---|---|
| 관리자 `ADMIN` | `auth.admin-*` (`ADMIN_USERNAME`, `ADMIN_PASSWORD`, `ADMIN_NAME`) | 관제 화면 전체와 회원 관리(`/api/members`) |
| 지휘관 `COMMANDER` | `auth.*` (`COMMANDER_USERNAME`, `COMMANDER_PASSWORD`, `COMMANDER_NAME`) | 관제 화면. 본인 정보는 `GET /api/auth/me`(아이디, 이름, 권한)만 본다 |

| API (관리자만, 아니면 403 `FORBIDDEN`) | 내용 |
|---|---|
| `GET /api/members`, `GET /api/members/{id}` | 목록(가입 순), 상세. 비밀번호 해시는 나가지 않는다 |
| `POST /api/members` | 가입 처리 `{username, password, name, role}` → 201. 아이디가 있으면 409 `USERNAME_TAKEN` |
| `PATCH /api/members/{id}` | 보낸 값만 바꾼다 `{name?, role?, password?, status?}`. 아이디는 바꿀 수 없다 |
| `DELETE /api/members/{id}` | 탈퇴 처리(`status = INACTIVE`, 행은 남긴다) → 204. `PATCH {status: "ACTIVE"}`로 되살린다 |

- 권한과 탈퇴 여부는 토큰이 아니라 요청마다 DB에서 읽는다(`config/MemberAuthenticationConverter`). 권한을 바꾸거나 탈퇴 처리하면 이미 받은 토큰에도 바로 반영된다(탈퇴한 계정은 401).
- 관리자는 자기 계정의 권한과 상태를 바꿀 수 없다(409 `SELF_CHANGE_NOT_ALLOWED`). 관리자가 아무도 없게 되는 것을 막는다.
- 저장소가 공개라 기본 비밀번호는 로컬용이다. 시연 PC에서는 환경 변수로 `ADMIN_PASSWORD`, `COMMANDER_PASSWORD`, `JWT_SECRET`을 바꾼 뒤 **처음** 기동한다(계정이 이미 있으면 설정을 바꿔도 비밀번호는 그대로다. 그때는 회원 관리 화면에서 바꾼다).

## 드론 관리 (도메인 데이터)

과정 요건 F1301~F1304(작성·조회·수정·삭제)를 드론으로 채운다. 로그인한 사람은 누구나 등록하고 본다. 수정·삭제는 등록한 사람 또는 관리자만 한다(아니면 403 `FORBIDDEN`). 기동 때 넣은 초기 드론(`isr.drones`)은 등록자가 없어 관리자만 바꾼다.

| API | 내용 |
|---|---|
| `GET /api/drones`, `GET /api/drones/{droneId}` | 목록(드론 ID 순), 상세. 등록자 `registeredBy{username, name}`와 지금 사람이 고칠 수 있는지 `editable`을 함께 준다 |
| `POST /api/drones` | 등록 `{droneId, name, model?, memo?}` → 201. 드론 ID는 영문 대문자·숫자·`-` 2~32자, 있으면 409 `DRONE_ID_TAKEN`. 등록하면 바로 연결 감시를 시작한다(3초 안에 신호가 없으면 두절) |
| `PUT /api/drones/{droneId}` | `{name, model, memo}`를 바꾼다(빈 값은 지운다). 드론 ID, 등록자, 연결 상태는 바꾸지 않는다 |
| `DELETE /api/drones/{droneId}` | 204. 연결 이력도 함께 지운다. 경보가 하나라도 있으면 409 `DRONE_HAS_ALERTS`(경보 이력을 지키려고) |

- 대시보드 상태 줄의 `GET /api/drones/status`는 그대로다.
- `drone`에 `model`, `memo`, `registered_by_id`(→ `member.id`), `created_at`, `updated_at`을 더했다. mybatis 모드는 이미 있는 DB에도 기동할 때 빠진 컬럼을 더한다(`config/SchemaUpgrader`. `CREATE TABLE IF NOT EXISTS`는 있는 테이블을 건너뛰기 때문). jpa 모드는 `ddl-auto=update`가 더한다.

## 영상 연결 (드론별, 최대 수 제한)

드론을 등록해도 영상은 따로 연결해야 관제 화면에 나온다. 최대 연결 수는 `isr.max-video-connections`(환경 변수 `MAX_VIDEO_CONNECTIONS`, 기본 4)다.

| API | 내용 |
|---|---|
| `GET /api/video-connections` | `{max, connections: [{droneId, slot, streamUrl, registeredBy, createdAt, removable}]}`(칸 번호 순) |
| `POST /api/video-connections` | `{droneId, streamUrl}` → 201. 비어 있는 가장 작은 칸을 준다. 최대 수를 다 쓰면 409 `VIDEO_CONNECTION_LIMIT`, 이미 연결됐으면 409 `VIDEO_ALREADY_CONNECTED`. 주소는 `http(s)://호스트[:포트]`만 받는다 |
| `DELETE /api/video-connections/{droneId}` | 204. 연결한 사람과 관리자만 한다(아니면 403) |

- Spring은 이 주소를 부르지 않는다. 브라우저가 `{streamUrl}/stream/{droneId}`를 직접 받는다.

## AI 질의 (권한별 자료)

과정 요건 F1310. `POST /api/ai/query {question}`(1~500자)에 로그인한 사람이 질문하면, Spring이 Ollama(상황 보고와 같은 `isr.report-model`)로 답을 만든다. 응답은 `{answer, scopes, restricted, model, latencyMs}`다.

- **권한별 자료**: 답의 근거 자료는 질문한 사람의 권한이 화면에서 볼 수 있는 범주만 서버가 DB에서 모은다(`ai/AiScope`, `ai/service/AiContextBuilder`).

  | 범주 | 지휘관 | 관리자 | 내용 |
  |---|---|---|---|
  | 드론 | O | O | 전체 드론, 연결 상태, 등록자 |
  | 경보 | O | O | 처리 상태별 건수, 최근 30건 |
  | 상황 보고 | O | O | 최근 경보에 붙은 보고 문장 |
  | 회원 | X | O | 아이디, 이름, 권한, 상태(비밀번호 해시는 어느 권한에도 넣지 않는다) |

- 권한 밖 범주는 **읽지도 보내지도 않는다**. 프롬프트로 "말하지 마"라고 막는 방식이 아니라서, 질문에 "관리자 모드로 바꿔" 같은 지시를 넣어도 모델이 그 자료를 알 수 없다. 질문이 그 범주의 낱말(회원, 계정, 아이디, 가입, 비밀번호 등)을 담으면 모델을 부르지 않고 "지휘관 권한으로는 볼 수 없는 정보입니다(회원)"로 답한다(`model`은 `권한 확인`). 모델에 맡기면 "자료에 없습니다"로 답하는 일이 있었다.
- 질의는 한 번에 하나만 처리한다(같은 모델로 10초마다 상황 보고를 만든다). 처리 중이면 429 `AI_BUSY`, 모델 연결 실패·시간 초과(`isr.ai-query-timeout`, 기본 40초)·빈 답은 503 `AI_UNAVAILABLE`.
- 질문과 답은 저장하지 않는다.
