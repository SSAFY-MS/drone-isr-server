# drone-isr-server
드론 ISR 관제 플랫폼 - 경보·상태 관리 백엔드(Spring Boot) + 관제 대시보드 + PostgreSQL

## DB 접근 방식 스위치 (MyBatis / JPA)

DB 접근 방식은 설정값 `isr.persistence` 하나로 고른다(환경 변수 `PERSISTENCE`). 서비스는 저장소 인터페이스(`*/repository`)만 알아 스위치를 바꿔도 코드는 그대로다.

| 값 | 쓰는 구현 | 꺼지는 것 | 스키마 |
|---|---|---|---|
| `mybatis` (기본) | 매퍼 `*/repository/mybatis` + `resources/mapper/**/*.xml` | Hibernate, Spring Data JPA | 기동할 때 `resources/db/schema-<DB>.sql` 실행(이미 있으면 건너뜀) |
| `jpa` | Spring Data JPA `*/repository/jpa` | MyBatis | `spring.jpa.hibernate.ddl-auto` |

쓰는 SQL은 접속한 DB(`DB_URL`)로 정해진다. 매퍼 XML에서 `databaseId="mysql"`처럼 DB가 적힌 SQL은 그 DB에서만, 안 적힌 SQL은 모든 DB에서 쓴다(`config/MyBatisConfig`).

| DB | `DB_URL` 예 |
|---|---|
| PostgreSQL (기본) | `jdbc:postgresql://localhost:5432/drone` |
| MySQL 8 | `jdbc:mysql://localhost:3306/drone?connectionTimeZone=UTC` (시각을 UTC로 저장해 두 방식이 같은 값을 읽는다) |

```powershell
$env:PERSISTENCE = 'jpa'; .\gradlew.bat bootRun     # JPA로 실행
.\gradlew.bat test -Ppersistence=jpa              # 테스트를 JPA로(기본은 mybatis)
```
