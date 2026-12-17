# CLAUDE.md

이 파일은 Mongkids 백엔드에서 작업할 때 Claude Code(및 개발자)가 따라야 할 핵심 규칙을 담는다.
저장소 공통 규칙은 루트 [CLAUDE.md](../CLAUDE.md), 백엔드 상세 규칙은 `back/docs/` 아래 문서를 참고한다.

## 프로젝트 개요

- Mongkids 백엔드 API 서버 (Spring Boot 기반 REST API)
- 현재 상태: Entity(member, consultation, post, review), `global` 공통 클래스, 소셜 로그인(FR-018: OAuth2 + JWT 쿠키)과 내 정보 API(FR-027, SNS 수신 동의 변경 FR-019), 회원 탈퇴(FR-028: `{kakao|naver}-withdraw` 재로그인 본인 확인 → 소셜 연결 끊기 → 개인정보 파기), 게시물 API(FR-008: S3 Presigned URL 사진 업로드)·댓글 API(FR-010)·공감 API(FR-011, 연구소 글 포함)와 몽키즈 연구소 글 API(`lab_post`, 공통 부모 `Article`), 기관·개인 상담·운동회 견적 신청 API(FR-001, FR-002, FR-031. 개인 상담은 아이 1~3명 `personal_consultation_child`·희망 수업 일정, #130), 수업 후기 API(FR-013~017, FR-025, 후기 유형 없음: 관리자 답글, 작성자 마스킹, 비로그인 4개 제한 FR-012), 관리자 API(`/api/v1/admin/**`: 상담 조회·처리 상태 FR-004·026, 후기 숨김 FR-021, 직원 권한 FR-022, 신규 상담 건수 SSE FR-005, 개인 상담 관리자 요약 메일 SES FR-005 #131, 후기 작성 코드 발급·목록·폐기 FR-029 `review_code` #117) 구현. 근태 관리 하루 단위 수업 시작·종료 API(`/api/v1/attendance/days/**`, `/api/v1/admin/attendance/**`, EMP-FR-020, #94: 첫 수업 기관에서 하루 시작·마지막 수업 기관에서 하루 종료 위치 반경 판정, 시작·종료 각각 수동 등록·승인, 하루 사진·기관별 특이사항, 당일 정정, 날짜별 내 하루 기록. 기존 수업 단위 기록은 읽기 전용 보관), 관리자 근무 캘린더 집계(`/api/v1/admin/attendance/calendar`, EMP-FR-017, #95: 직원별 날짜 칸·수업 수, 근무 시간 계산 없음)와 기관 위치·수업 할당 API(`/api/v1/admin/institutions`(기관 지역 `region` EMP-FR-025 #137), `/api/v1/admin/attendance/classes`, EMP-FR-004·012: 기간·요일 반복 등록, 직원 미정 수업·일괄 배정 EMP-FR-021 #114, 수업 유형 정기/행사 #110, 반복 등록 최대 1년). 정기 수업 묶음 담당 직원 추천·배정(`/api/v1/admin/attendance/series`, EMP-FR-022~024, #125: `class_series`, 기관 사이 이동 시간 `travel_time` 저장, 카카오모빌리티 길찾기 `global/map`), 정기 수업 묶음 수정(EMP-FR-026, #139: 종료일 늘리기·줄이기와 담당 직원 변경, 오늘 이후·기록 없는 회차만). 1:1 수업 수업비 관리(`/api/v1/admin/private-lessons`, EMP-FR-028, #158: `private_lesson`, 근태 수업 할당과 따로 등록, 고른 요일 수업 끝 시각이 지날 때마다 회차 자동 계산 + 체크 칸 보정, 4회 이상 입금 문자 필요, 입금 완료로 다음 주기). 관리자 대시보드 API(`/api/v1/admin/dashboard/{todos,stats}`, EMP-FR-029·030, #159: 할 일 모음, 이번 주 회원·공감·후기 요일별 증가, 방문자 수는 GA4 Data API `global/analytics`, 설정 없으면 `visitors: null`). 수업 계획안 API(`/api/v1/class-plans`, `/api/v1/admin/class-plans`, FR-032, #107: 연간·월간 모두 블러본/원본(연간 원본은 2026-11-26, 목록 `hasOriginal`), PDF는 `FileStorage.open`으로 서버가 전달, 원본은 관리자만). 운영 DDL·시드는 `docs/sql/`.
- 요구사항 (프론트와 공유) → [../docs/requirements/requirement_homepage.md](../docs/requirements/requirement_homepage.md)
- 진행 사항 (프론트와 공유) → [../docs/progress.md](../docs/progress.md)

## 기술 스택

| 구분 | 내용 |
|---|---|
| Language | Java 17 (Gradle toolchain) |
| Framework | Spring Boot 4.1.1 (Spring Framework 7) |
| Build | Gradle 9.7.1 (wrapper), Groovy DSL |
| Web | `spring-boot-starter-webmvc` (서블릿 기반 MVC) |
| Data | `spring-boot-starter-data-jpa` (Hibernate), `spring-boot-starter-jdbc` |
| DB | MariaDB (`mariadb-java-client`) |
| Security | `spring-boot-starter-security`, `spring-boot-starter-oauth2-client` (카카오·네이버), JWT `jjwt` 0.12 |
| Validation | `spring-boot-starter-validation` (Bean Validation) |
| Storage | AWS SDK for Java v2 `s3` (BOM 2.55.x) — 파일 저장소 → [docs/architecture.md](docs/architecture.md#8-파일-저장소-fr-008) |
| Mail | AWS SDK for Java v2 `sesv2` — 개인 상담 관리자 요약 메일(FR-005, ADR-003, #131) → [docs/architecture.md](docs/architecture.md#5-global-공통-구성) |
| HTML | jsoup — 게시물 본문 HTML 정화 (`PostContentSanitizer`) |
| 기타 | Actuator, Lombok |
| Test | JUnit 5, 각 starter의 `*-test` 모듈, H2 (테스트 DB) |

> Spring Boot 4는 auto-configuration·테스트 어노테이션이 모듈별로 분리되었다.
> 3.x 시절 예제 코드의 import 경로를 그대로 쓰지 말고 실제 의존성 기준으로 확인한다.

## 자주 쓰는 명령

```bash
./gradlew build                 # 컴파일 + 테스트 + 패키징 (Windows: gradlew.bat build)
./gradlew test                  # 전체 테스트
./gradlew test --tests "com.mongkids.SomeTest"            # 단일 테스트 클래스
./gradlew test --tests "com.mongkids.SomeTest.methodName" # 단일 테스트 메서드
./gradlew bootRun --args='--spring.profiles.active=local'     # 로컬 실행
```

## 아키텍처 요약 → [docs/architecture.md](docs/architecture.md)

- **도메인형 패키지 구조**: `domain/{기능}/{controller,service,repository,dto,entity}` + `global/{config,exception,common,security}`
- 파일: S3 Presigned URL로 클라이언트가 직접 업로드, DB에는 객체 키만 (`global/storage/FileStorage`)
- 인증: 소셜 로그인 → JWT HttpOnly 쿠키. Controller는 `@AuthenticationPrincipal Long memberId`로 회원 ID를 받는다 → [docs/architecture.md](docs/architecture.md#7-인증-fr-018)
- 의존 방향: `Controller → Service → Repository` (역방향·건너뛰기 금지)
- Controller는 Entity를 직접 받거나 반환하지 않는다. 항상 DTO를 사용한다.
- 다른 도메인의 Repository를 직접 호출하지 않는다. 해당 도메인의 Service를 통한다.

## 핵심 코딩 규칙 → [docs/coding-conventions.md](docs/coding-conventions.md)

- 의존성 주입은 **생성자 주입만** 사용 (`private final` + `@RequiredArgsConstructor`). `@Autowired` 필드 주입 금지.
- Service 클래스에 `@Transactional(readOnly = true)`, 쓰기 메서드에만 `@Transactional`.
- Entity
  - `@Setter`, `@Data` 금지. 상태 변경은 의미 있는 이름의 메서드로 (`changeName()`, `cancel()`).
  - `@NoArgsConstructor(access = AccessLevel.PROTECTED)`, 생성은 `@Builder` 또는 정적 팩토리.
  - 연관관계는 모두 `FetchType.LAZY`.
- DTO는 Java `record`, 요청은 `XxxRequest`, 응답은 `XxxResponse`. 입력 검증은 Bean Validation + `@Valid`.
- 비즈니스 예외는 `BusinessException(ErrorCode)`로 던지고 `@RestControllerAdvice`에서 일괄 처리.

## API 규칙 → [docs/api-guidelines.md](docs/api-guidelines.md)

- URL: `/api/v1/{복수명사}` , kebab-case. 동사 금지.
- 응답은 공통 래퍼 `ApiResponse<T>` 사용, 에러는 `ErrorCode` 기반 형식.

## DB 규칙 → [docs/database.md](docs/database.md)

- 테이블 정의(ERD·컬럼) → [docs/schema.md](docs/schema.md)
- 기본은 Spring Data JPA. 대량 배치·복잡한 통계 쿼리만 `JdbcClient` 허용.
- 테이블·컬럼은 snake_case. 모든 Entity는 `BaseTimeEntity`(생성/수정 시각) 상속.
- `spring.jpa.open-in-view=false`, 운영 환경 `ddl-auto`는 `validate` 또는 `none`.
- DB 접속 정보 등 **비밀값은 절대 커밋하지 않는다** (환경변수 / `application-local.yml`은 gitignore).

## 테스트 → [docs/testing.md](docs/testing.md)

- 새 기능·버그 수정에는 테스트를 함께 작성한다.
- Controller는 `@WebMvcTest`, Repository는 `@DataJpaTest`, 통합은 `@SpringBootTest`.
- given / when / then 구조, `@DisplayName`은 한글로 의도를 설명.

## Git → [../docs/git-workflow.md](../docs/git-workflow.md)

- 백엔드 커밋은 scope `back` 사용 (`feat(back): ...`, `fix(back): ...`)

## Claude 작업 원칙 (백엔드)

공통 원칙은 루트 [CLAUDE.md](../CLAUDE.md)를 따른다.

- 코드를 바꾼 뒤에는 `back/`에서 `./gradlew build`(최소 `test`)로 검증하고 결과를 그대로 보고한다.
- 기존 코드의 스타일(들여쓰기: 탭, 네이밍, 주석 밀도)을 따른다.

## 알려진 이슈 / TODO

- [x] DataSource 설정 검증: `local` profile은 로컬 MariaDB(`mongkids`)로 기동 확인, 테스트는 `test` profile의 H2로 통과. `prod` profile은 운영 EC2 + RDS에서 `validate`로 기동 확인 (2026-10-22). → [docs/database.md](docs/database.md)
- 운영 서버 설정 원본은 `deploy/`(Caddyfile, systemd 유닛, `load-env.sh`, `deploy.sh`). 자동 배포는 jar만 바꾸므로 이 파일을 고치면 서버에 직접 반영한다 → [../docs/deploy-checklist.md](../docs/deploy-checklist.md)
- [x] `global/` 공통 클래스(`ApiResponse`, `ErrorCode`, `BusinessException`, `GlobalExceptionHandler`) 구현
- [x] 소셜 로그인 실제 키로 카카오·네이버 로그인 확인 (로컬). `.env`에 `KAKAO_*`, `NAVER_*`, `JWT_SECRET` 없으면 기동 실패
- [ ] S3 버킷 구성 후 사진 업로드 로컬 확인. `.env`에 `AWS_S3_BUCKET`, `STORAGE_PUBLIC_BASE_URL`(+ 로컬 IAM 키) 없으면 기동 실패
- [x] 게시물 쓰기 직원 권한(FR-009): `ArticleWriteSupport`가 DB의 현재 역할로 검사 (게시물·연구소 글 공통)
- [x] 직원 권한 부여·회수(FR-022): 관리자 화면 API로 처리. 관리자(`ADMIN`) 지정만 DB에서 직접: `UPDATE member SET role = 'ADMIN' WHERE id = ?`
- [x] 운영 CloudFront 뒤에서 OAuth redirect_uri가 `https://mongkiz.com/...`으로 만들어짐 (2026-10-22, prod `forward-headers-strategy: framework` + Caddy가 `X-Forwarded-*` 고정) → [../docs/deploy-checklist.md](../docs/deploy-checklist.md) B
- [ ] 운영 브라우저 소셜 로그인 점검: 카카오 완료(2026-10-22), 네이버 남음 → [../docs/deploy-checklist.md](../docs/deploy-checklist.md) G
- [ ] 비로그인 상담 신청 API(FR-001, FR-002) 요청 제한: 지금은 rate limit·봇 방지가 없어 스팸 신청이 쌓이고 관리자 SSE 알림(FR-005)도 울린다. CloudFront WAF rate-based rule 또는 앱 레벨 IP당 제한(bucket4j 등)·honeypot 중 선택 (2026-10-27 보안 점검)
- 문서의 아키텍처 결정은 초기 권장안이며, 변경 시 이 파일과 `back/docs/`를 함께 갱신한다.
