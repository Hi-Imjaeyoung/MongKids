# DB 스키마

> 기준: [docs/requirements/requirement_homepage.md](../../docs/requirements/requirement_homepage.md) (2026-10-14 시점, FR-001~023).
> 네이밍·JPA 규칙은 [database.md](database.md)를 따른다. Entity는 `com.mongkids.domain.{member,consultation,post,review,attendance,content}.entity`에 있고, 스키마를 바꾸면 이 문서를 함께 갱신한다.

## 1. 공통 규칙

- PK: `id BIGINT AUTO_INCREMENT` (`@GeneratedValue(strategy = IDENTITY)`).
- 모든 테이블에 `created_at`, `updated_at` (`DATETIME(6)`, `BaseTimeEntity`). 아래 컬럼 표에서는 생략한다.
- enum은 `VARCHAR` + `@Enumerated(EnumType.STRING)`. DB enum 타입은 쓰지 않는다.
  - Hibernate 7은 enum 필드를 MariaDB 네이티브 `enum(...)`(H2는 CHECK 제약)으로 만들어 값 추가 때마다 DDL 변경이 필요하다. 그래서 `@Column(columnDefinition = "varchar(n)")`을 명시한다.
  - 같은 이유로 상속 판별 컬럼(`@DiscriminatorColumn`)도 쓰지 않는다 (`consultation.type` 참고).
- boolean은 Hibernate MariaDB 기본 매핑인 `BIT(1)`로 생성된다.
- 이미지·파일은 S3에 저장하고 DB에는 **객체 키**만 둔다 (`image_key`). URL은 CloudFront 도메인과 조합해 응답에서 만든다.
- 삭제 정책: 회원·게시물·댓글·후기는 soft delete(`deleted_at`). 공감, 이미지 행은 hard delete.
- 개수 제한(사진 20장, 10MB 등)은 DB 제약이 아니라 Service 검증으로 처리한다.

## 2. ERD

```mermaid
erDiagram
	member ||--o{ post : "작성(직원)"
	member ||--o{ post_comment : 작성
	member ||--o{ post_like : 공감
	member ||--o{ review : 작성
	post ||--o{ post_image : 포함
	post ||--o{ post_comment : 포함
	post ||--o{ post_like : 받음
	member ||--o{ lab_post : "작성(직원)"
	member ||--o{ lab_post_like : 공감
	lab_post ||--o{ lab_post_image : 포함
	lab_post ||--o{ lab_post_like : 받음
	review ||--o{ review_image : 포함
	consultation ||--o| institution_consultation : "type=INSTITUTION"
	consultation ||--o| personal_consultation : "type=PERSONAL"
	personal_consultation ||--|{ personal_consultation_child : "아이 1~3명"
	consultation ||--o| quote_consultation : "type=QUOTE"
	institution ||--o{ class_session : 열림
	institution ||--o{ class_series : 정기
	class_series ||--o{ class_session : "반복 등록 회차"
	institution ||--o{ travel_time : "이동 시간(출발·도착)"
	member ||--o{ private_lesson : "1:1 수업 담당 강사"
	member ||--o{ class_session : "할당(직원)"
	class_session ||--o| class_start : 기록
	class_session ||--o{ class_start_attempt : 시도
	class_session ||--o| class_end : 기록
	class_end ||--o{ class_end_image : 포함
	member ||--o{ day_start : "하루 시작(직원·날짜당 1)"
	member ||--o{ day_end : "하루 종료(직원·날짜당 1)"
	member ||--o{ day_check_attempt : 시도
	institution ||--o{ day_start : "첫 기관"
	institution ||--o{ day_end : "마지막 기관"
	day_end ||--o{ day_end_image : 포함
	day_end ||--o{ day_end_note : "기관별"
```

| 도메인 | 테이블 | 요구사항 |
|---|---|---|
| member | `member` | FR-018, FR-019, FR-022 |
| consultation | `consultation`, `institution_consultation`, `personal_consultation`, `personal_consultation_child`, `quote_consultation` | FR-001~004, FR-023, FR-031 |
| post | `post`, `post_image`, `post_comment`, `post_like` (수업 현장), `lab_post`, `lab_post_image`, `lab_post_like` (몽키즈 연구소) | FR-008~012 |
| review | `review`, `review_image`, `review_code` | FR-012~017, FR-021, FR-029 |
| attendance | `institution`, `class_series` (정기 수업), `class_session`, `travel_time` (기관 사이 이동 시간), `day_start`, `day_end`, `day_end_image`, `day_end_note`, `day_check_attempt` (근태 관리, 하루 단위), `class_start`, `class_start_attempt`, `class_end`, `class_end_image` (수업 단위, 보관만), `private_lesson` (1:1 수업 수업비) | EMP-FR-001~004, 010~015, 020~025, 028 |

## 3. 테이블 정의

### member — 회원 (FR-018, FR-019, FR-022, FR-028)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| provider | VARCHAR(10) | NOT NULL | `KAKAO`, `NAVER` |
| provider_id | VARCHAR(100) | NULL | 소셜 서비스의 사용자 식별자. 탈퇴하면 NULL |
| name | VARCHAR(50) | NOT NULL | 소셜 프로필 이름(닉네임). 후기 마스킹 표시 대상(FR-014) |
| email | VARCHAR(255) | NULL | 소셜에서 제공될 때만 |
| phone | VARCHAR(20) | NULL | 가입 정보 입력(FR-019) 전에는 NULL |
| sns_agreed | BIT(1) | NOT NULL, 기본 false | SNS 수신 동의 |
| sns_agreed_at | DATETIME(6) | NULL | 동의 시각 (동의 철회 시 NULL) |
| role | VARCHAR(10) | NOT NULL, 기본 `MEMBER` | `MEMBER`, `STAFF`, `ADMIN` |
| deleted_at | DATETIME(6) | NULL | 탈퇴 시각 |

- UNIQUE (`provider`, `provider_id`). NULL은 여러 행이 가질 수 있어 탈퇴 회원이 쌓여도 충돌하지 않는다.
- 기관/개인 회원 타입은 두지 않는다 (FR-020 폐기).
- 직원 권한 부여·회수(FR-022)는 `role`을 `MEMBER` ↔ `STAFF`로 바꾼다. `ADMIN`은 운영 DB에서 직접 지정한다.
- 탈퇴(FR-028) 시 `deleted_at`을 기록하고 개인정보를 바로 지운다: `name` = "탈퇴 회원", `provider_id`·`email`·`phone`·`sns_agreed_at` = NULL, `sns_agreed` = false. 행은 남겨 작성한 후기·게시물·댓글·공감을 유지하고 작성자를 "탈퇴 회원"으로 표시한다. 같은 소셜 계정으로 다시 로그인하면 새 행으로 가입된다.
- 운영 DDL: [sql/member-withdraw-ddl.sql](sql/member-withdraw-ddl.sql) (`provider_id` NULL 허용).

### consultation — 상담 신청 공통 (FR-003, FR-004, FR-023, FR-026)

기관·개인 폼의 항목이 크게 달라 JPA `@Inheritance(strategy = JOINED)`로 나눈다. 관리자 목록 조회(FR-004)는 부모 테이블 하나로 처리한다.

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| type | VARCHAR(20) | NOT NULL | `INSTITUTION`, `PERSONAL`, `QUOTE`(견적, FR-031) (일반 컬럼, 생성 후 변경 불가) |
| phone | VARCHAR(20) | NOT NULL | 연락받을 전화번호 (두 폼 공통, 숫자만. 기관은 유선번호 허용, 개인은 010 휴대전화만) |
| status | VARCHAR(20) | NOT NULL, 기본 `RECEIVED` | 처리 상태(FR-026): `RECEIVED`(신규), `CONTACTED`(연락 완료), `COMPLETED`(상담 완료) |
| privacy_agreed_at | DATETIME(6) | NOT NULL | 개인정보 수집 동의 시각 (필수) |
| completed_at | DATETIME(6) | NULL | 상담 완료로 바꾼 시각. 다른 상태로 되돌리면 NULL (2026-10-24 추가) |

- INDEX (`status`, `created_at`) — 관리자 목록 필터
- 비회원 신청(FR-003)이므로 `member` FK를 두지 않는다.
- 보관 기간(FR-023, 상담 완료 후 3년)이 지나면 행을 삭제하는 배치가 필요하다 (`completed_at` 기준, 미구현).
- 운영 DB(`validate`)에는 배포 전에 `ALTER TABLE consultation ADD COLUMN completed_at DATETIME(6) NULL;`을 적용해야 한다 ([database.md](database.md#ddl-auto-정책)).

### institution_consultation — 기관 상담 신청 (FR-001)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK, FK → consultation.id | |
| institution_name | VARCHAR(100) | NOT NULL | 기관명 |
| preferred_schedule | VARCHAR(255) | NOT NULL | 희망 수업 일정. 요일 선택지 + 시간대를 합친 문자열 (`월·수 오전 10시`) |
| child_age_range | VARCHAR(50) | NOT NULL | 원아 연령. 연령 선택지 라벨을 합친 문자열 (`만 3세, 만 4세`) |
| child_count | INT | NOT NULL | 원아 인원 |
| note | TEXT | NULL | 특이사항 |

### personal_consultation — 개인 상담 신청 (FR-002)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK, FK → consultation.id | |
| guardian_name | VARCHAR(50) | NOT NULL | 보호자 이름 |
| address | VARCHAR(255) | NOT NULL | 수업받을 주소 |
| preferred_schedule | VARCHAR(255) | NULL | 희망 수업 일정. 기관 상담과 같은 형태로 요일(월~일)과 시간 글을 합침(`월·일 오후 4시 이후`). 2026-12-03 이전 신청은 NULL |
| temperament | TEXT | NULL | 아이 성향 |
| favorite_play | TEXT | NULL | 좋아하는 놀이·장난감 |
| favorite_character | TEXT | NULL | 좋아하는 캐릭터·노래 |
| health_note | TEXT | NULL | 건강·알레르기·주의사항 |
| health_agreed_at | DATETIME(6) | NULL | 건강정보 별도 동의 시각. `health_note`가 있을 때만 저장(동의 필수), 없으면 NULL |
| motivation | TEXT | NULL | 신청 이유·기대하는 점 |

- 아이 정보는 `personal_consultation_child`에 둔다(#130). 예전 `child_*`·`attends_daycare` 컬럼은 운영 DDL로 옮긴 뒤 지운다: [sql/2026-12-personal-consultation-children-ddl.sql](sql/2026-12-personal-consultation-children-ddl.sql)

### personal_consultation_child — 개인 상담 신청의 아이 (FR-002, #130)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| consultation_id | BIGINT | NOT NULL, FK → personal_consultation.id (ON DELETE CASCADE) | |
| sort_order | INT | NOT NULL | 입력 순서(0부터) |
| name | VARCHAR(50) | NOT NULL | 아이 이름 |
| gender | VARCHAR(10) | NOT NULL | `MALE`, `FEMALE` |
| birth_date | DATE | NULL | 생년월일 |
| age_months | INT | NULL | 개월 수 (생년월일과 둘 중 정확히 하나만 저장, Service 검증) |
| attends_daycare | BIT(1) | NOT NULL | 어린이집·유치원 이용 여부 |

- 신청 1건에 1~3명(요청 검증). 2026-12-03 이전 신청은 아이 1명을 `sort_order` 0으로 옮겨 담았다.

### quote_consultation — 운동회 견적 신청 (FR-031)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK, FK → consultation.id | |
| institution_name | VARCHAR(100) | NOT NULL | 기관·단체명 |
| schedule_undecided | BIT(1) | NOT NULL | 일정 미정 |
| event_date | DATE | NULL | 희망 행사 날짜. 일정 미정이면 NULL, 아니면 필수(오늘 이후, Service 검증) |
| event_time | TIME | NULL | 희망 시작 시간. 일정 미정이면 NULL |
| venue_type | VARCHAR(20) | NOT NULL | `INDOOR`(실내), `OUTDOOR`(실외), `UNDECIDED`(장소 미정) |
| address | VARCHAR(255) | NULL | 행사 주소. 실내·실외면 필수, 장소 미정이면 NULL |
| participant_groups | VARCHAR(100) | NOT NULL | 참여 대상 enum 이름을 쉼표로 이은 값 (`PRESCHOOL,ELEMENTARY,SECONDARY,ADULT` 중 1개 이상) |
| child_count | INT | NULL | 아동 인원 (보호자 인원과 둘 중 하나 이상, Service 검증) |
| guardian_count | INT | NULL | 보호자 인원 |
| programs | VARCHAR(100) | NULL | 희망 프로그램 (`SPORTS_DAY,WORKSHOP,TO_BE_DISCUSSED`, 선택). 고르지 않으면 NULL |
| note | TEXT | NULL | 추가 요청사항 |

- 여러 개 고르는 값은 조회 조건으로 쓰지 않아 별도 테이블 대신 한 컬럼에 둔다 (`EnumListConverter`).
- 운영 DDL: [sql/2026-11-05-homepage-ddl.sql](sql/2026-11-05-homepage-ddl.sql).

### post — 게시물 (FR-008, FR-009)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| member_id | BIGINT | NOT NULL, FK → member.id | 작성 직원 |
| category | VARCHAR(20) | NOT NULL | SCR-006 탭: `GENERAL`(게시글), `NEWS`(소식). 현장 사진(`EVENT`)은 2026-11-05 삭제, 기존 게시물은 `GENERAL`로 옮김 |
| title | VARCHAR(100) | NOT NULL | 제목 |
| content | TEXT | NOT NULL | 본문 HTML. 서버가 허용 목록으로 정화해 저장하고, 사진은 `src` 없이 `<img data-image-key>`로만 둔다 (응답 때 URL을 채움) |
| like_count | INT | NOT NULL, 기본 0 | 공감 수 (목록 조회용 비정규화) |
| comment_count | INT | NOT NULL, 기본 0 | 댓글 수 (목록 조회용 비정규화) |
| deleted_at | DATETIME(6) | NULL | |

- INDEX (`category`, `created_at`) — 탭별 최신순 목록
- 비로그인 열람 제한(FR-012)은 스키마가 아닌 조회 로직(최신 4개)으로 처리한다.

### post_image — 게시물 사진 (FR-008)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| post_id | BIGINT | NOT NULL, FK → post.id | |
| image_key | VARCHAR(255) | NOT NULL | S3 객체 키 |
| sort_order | INT | NOT NULL | 본문에 나온 순서 (0번이 대표 이미지) |

- 본문(`post.content`) 속 사진 키의 색인이다. 저장·수정 때 본문에서 추출해 통째로 바꾸며, 목록 썸네일·사진 검증·S3 정리에 쓴다.

### post_comment — 게시물 댓글 (FR-010)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| post_id | BIGINT | NOT NULL, FK → post.id | |
| member_id | BIGINT | NOT NULL, FK → member.id | |
| content | VARCHAR(1000) | NOT NULL | |
| deleted_at | DATETIME(6) | NULL | |

- INDEX (`post_id`, `created_at`)

### post_like — 게시물 공감 (FR-011)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| post_id | BIGINT | NOT NULL, FK → post.id | |
| member_id | BIGINT | NOT NULL, FK → member.id | |

- UNIQUE (`post_id`, `member_id`) — 회원당 1회. 취소 시 행 삭제.

### lab_post — 몽키즈 연구소 글 (FR-008, SCR-024)

`post`와 같은 공통 컬럼(`member_id`, `title`, `content`, `like_count`, `deleted_at`, 생성·수정 시각)을 쓰고 `comment_count`는 없다 (연구소 글은 댓글 없음). Entity는 공통 부모 `Article`(`@MappedSuperclass`)을 상속한다.

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| member_id | BIGINT | NOT NULL, FK → member.id | 작성 직원 |
| category | VARCHAR(20) | NOT NULL | SCR-024 탭: `PARENT_QA`(부모님 궁금증), `GROWTH`(움직임과 성장), `EQUIPMENT`(교구 이야기) |
| title | VARCHAR(100) | NOT NULL | 제목 |
| content | TEXT | NOT NULL | 본문 HTML. 형식은 `post.content`와 같다 |
| like_count | INT | NOT NULL, 기본 0 | 공감 수 (목록 조회용 비정규화) |
| deleted_at | DATETIME(6) | NULL | |

- INDEX (`category`, `created_at`) — 탭별 최신순 목록

### lab_post_image — 연구소 글 사진 (FR-008)

`post_image`와 같은 구조이고 FK만 `lab_post_id` → lab_post.id다. Entity는 공통 부모 `ArticleImage`를 상속한다. 사진 키는 `lab/` 아래에 둔다. 2026-10-24 이전에 올린 연구소 사진은 `posts/` 키일 수 있다.

### lab_post_like — 연구소 글 공감 (FR-011)

`post_like`와 같은 구조이고 FK만 `lab_post_id` → lab_post.id다. UNIQUE (`lab_post_id`, `member_id`).

### review — 수업 후기 (FR-013~017, FR-021)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| member_id | BIGINT | NOT NULL, FK → member.id | 작성자 |
| satisfaction | TINYINT | NOT NULL | 바나나 만족도 1~5 (FR-016) |
| content | TEXT | NOT NULL | |
| reply_content | TEXT | NULL | 관리자 답글 (FR-017) |
| replied_at | DATETIME(6) | NULL | 답글 작성·수정 시각 |
| hidden_at | DATETIME(6) | NULL | 관리자 숨김 시각 (FR-021). NULL이면 노출 |
| deleted_at | DATETIME(6) | NULL | 작성자 삭제 |

- 작성 즉시 노출(FR-013)이므로 승인 상태 컬럼은 두지 않는다.
- 답글은 후기당 1개로 보고 `review`에 컬럼으로 둔다. 여러 개가 필요해지면 `review_reply` 테이블로 분리한다.
- 작성자 마스킹(FR-014)은 응답 DTO에서 처리하고 DB에는 원본을 둔다.
- INDEX (`created_at`) — 최신순 목록
- 후기 유형(`type`: 무료체험·수업)은 2026-11-05 삭제했다(FR-013). 운영 DB는 기존 무료체험 후기를 수업 후기로 바꾼 뒤 배포 확인 후 컬럼을 지운다 ([sql/2026-11-05-homepage-ddl.sql](sql/2026-11-05-homepage-ddl.sql)).

### review_image — 후기 사진 (FR-015)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| review_id | BIGINT | NOT NULL, FK → review.id | |
| image_key | VARCHAR(255) | NOT NULL | S3 객체 키 |
| sort_order | INT | NOT NULL | 표시 순서 |

### review_code — 후기 작성 코드 (FR-029, [ADR-005](../../docs/adr/ADR-005-review-author-eligibility.md))

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| code | VARCHAR(20) | NOT NULL, UNIQUE | `MK-XXXX-XXXX` |
| kind | VARCHAR(10) | NOT NULL | `SINGLE`(1회용) / `BUNDLE`(묶음) |
| max_uses | INT | NOT NULL | 사용 횟수 한도. 1회용은 1 |
| used_count | INT | NOT NULL | 쓴 횟수. 후기 작성(FR-030)에서 늘린다 |
| expires_on | DATE | NOT NULL | 이날까지 사용 가능 |
| memo | VARCHAR(50) | NULL | 묶음 코드 배포처 메모. 개인정보는 적지 않는다 |
| revoked_at | DATETIME(6) | NULL | 관리자 폐기 시각 |

- 상태(사용 가능·다 씀·만료·폐기)는 저장하지 않고 위 컬럼과 오늘 날짜로 계산한다.
- 아직 후기와 연결하지 않는다. 어느 후기가 어느 코드로 쓰였는지 남길지는 FR-030에서 정한다.
- 운영 DDL: `back/docs/sql/2026-11-review-code-ddl.sql`.

### institution — 기관 (EMP-FR-012, EMP-FR-025)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| name | VARCHAR(100) | NOT NULL | |
| address | VARCHAR(255) | NOT NULL | |
| latitude | DOUBLE | NOT NULL | 수업 시작 판정 기준 좌표 |
| longitude | DOUBLE | NOT NULL | |
| region | VARCHAR(20) | NOT NULL, DEFAULT 'OTHER' | 지역(EMP-FR-025): `CHEOIN`·`SUJI`·`GIHEUNG`(용인시 구)·`YONGIN`(용인시, 구 미확인)·`SUWON`·`SEONGNAM`·`HWASEONG`(동탄 포함)·`OSAN`·`PYEONGTAEK`·`GWANGJU`(경기 광주시)·`OTHER`. 화면이 주소로 추천하고 관리자가 확인. 운영 DDL `back/docs/sql/2026-12-institution-region-ddl.sql`(기존 기관은 주소로 채움), 용인 구 분류 `2026-12-yongin-district-update.sql` |

- 관리자 화면(EMP-SCR-006)에서 등록·수정한다. 좌표를 바꿔도 `class_start.distance_meters`는 다시 계산하지 않는다.
- 삭제하면 한 트랜잭션에서 함께 지운다(EMP-FR-012, #109): 이 기관의 `class_session`과 수업 단위 기록(`class_start`·`class_start_attempt`·`class_end`·`class_end_image`), 이 기관을 대조한 `day_start`·`day_end`가 있는 직원·날짜의 하루 기록 전체(`day_start`·`day_end`·`day_end_image`·`day_end_note`·`day_check_attempt`), 남는 하루의 이 기관 `day_end_note`·`day_check_attempt`. 사진 S3 객체는 커밋 뒤 지우고, 다른 행이 아직 쓰는 키는 남긴다.

### class_session — 날짜별 수업 (EMP-FR-004)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| institution_id | BIGINT | NOT NULL, FK → institution.id | |
| staff_id | BIGINT | NULL, FK → member.id | 담당 직원. NULL이면 직원 미정(EMP-FR-021): 직원 화면·하루 시작·종료 판정에 들어가지 않는다. 교구 대여(`class_type = 'RENTAL'`)는 늘 NULL이고 미정이 아니다. 운영 DDL `back/docs/sql/2026-11-unassigned-class-session-ddl.sql` |
| class_date | DATE | NOT NULL | |
| start_time | TIME | NOT NULL | |
| end_time | TIME | NOT NULL | |
| target | VARCHAR(50) | NULL | 대상(반) |
| class_type | VARCHAR(20) | NOT NULL, DEFAULT 'REGULAR' | `REGULAR`(정기 수업)·`EVENT`(행사·특별활동)·`MAKEUP`(보강)·`DEMO`(수업 시연)·`RENTAL`(교구 대여, `staff_id` NULL, #138) (EMP-FR-004). 값 추가는 DDL 없음. 행사 장소는 `institution`에 기관처럼 등록. 운영 DDL `back/docs/sql/2026-11-class-type-ddl.sql` |
| series_id | BIGINT | NULL, FK → class_series.id | 반복 등록한 정기 수업(EMP-FR-024). 정기 수업 도입 전에 등록한 수업은 NULL(옮기지 않음). 운영 DDL `back/docs/sql/2026-11-class-series-ddl.sql` |

- 수업 1행 = 한 날짜의 한 회. 관리자가 기간(최대 2년)·요일로 반복 등록하면 `class_series` 1행과 날짜마다 수업 행을 만든다(EMP-FR-004·024). 한 회 수정은 그 행만 바꾸고 `class_series`는 그대로 둔다. 수업 단위 시작·종료 기록이나 시도 로그가 있는 행은 수정·삭제하지 않고, 그 직원·날짜에 `day_start`가 있으면 그날 수업은 추가·수정·삭제하지 않는다(첫·마지막 기관이 바뀌지 않게).
- INDEX (`staff_id`, `class_date`)

### class_series — 정기 수업(수업 묶음) (EMP-FR-024)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| institution_id | BIGINT | NOT NULL, FK → institution.id | |
| staff_id | BIGINT | NULL, FK → member.id | 담당 직원. NULL이면 미정. 묶음 단위 배정(EMP-FR-022)·묶음 수정(EMP-FR-026) 때 바뀐다 |
| target | VARCHAR(50) | NULL | 대상(반) |
| class_type | VARCHAR(20) | NOT NULL | `REGULAR`·`EVENT`·`MAKEUP`·`DEMO`·`RENTAL` |
| days_of_week | VARCHAR(70) | NOT NULL | 요일 이름을 쉼표로 이은 값 (`MONDAY,WEDNESDAY`) |
| start_time, end_time | TIME | NOT NULL | |
| first_date, last_date | DATE | NOT NULL | 반복 등록 기간. `last_date`는 묶음 수정(EMP-FR-026)으로 늘리거나 줄인다(시작일부터 최대 2년) |

- 반복 등록 한 건 = 1행. 기관을 지우면 그 기관의 회차를 지운 뒤 함께 지운다.

### travel_time — 기관 사이 차량 이동 시간 (EMP-FR-023)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| from_institution_id | BIGINT | NOT NULL, FK → institution.id | 출발 기관 |
| to_institution_id | BIGINT | NOT NULL, FK → institution.id | 도착 기관 |
| duration_seconds | INT | NOT NULL | 카카오모빌리티 자동차 길찾기(추천 경로, 교통 미반영) 소요 시간 |
| distance_meters | INT | NOT NULL | 거리 |

- UNIQUE (`from_institution_id`, `to_institution_id`). 방향별로 따로 저장한다. 같은 기관끼리는 저장하지 않고 0분으로 본다.
- 한 번 조회한 값을 계속 쓴다. 기관 좌표를 바꾸거나 기관을 지우면 그 기관이 들어간 행을 지운다.

### private_lesson — 1:1 수업 수업비 관리 (EMP-FR-028)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| child_name | VARCHAR(50) | NOT NULL | 아이 이름 |
| staff_id | BIGINT | NOT NULL, FK → member.id | 담당 강사 (STAFF·ADMIN) |
| days_of_week | VARCHAR(70) | NOT NULL | 정규 수업 요일을 쉼표로 이은 값 (`TUESDAY,THURSDAY`). 주 2회 이상 가능 |
| start_time, end_time | TIME | NOT NULL | 정규 수업 시간 (요일마다 같음) |
| start_date | DATE | NOT NULL | 시작일. 유지 기간(다닌 개월 수)은 이 값으로 계산하고 저장하지 않는다 |
| monthly_fee | INT | NOT NULL | 월 교육비(원) |
| parent_request, instructor_note | VARCHAR(1000) | NULL | 보호자 요청 사항, 강사 참고 사항 |
| cycle_number | INT | NOT NULL | 이번 회차: 4주 단위 입금 주기 번호. 처음 1, 입금 완료마다 +1 |
| cycle_started_at | DATETIME(6) | NOT NULL | 이번 주기 시작. 처음은 시작일 0시, 입금 완료 뒤에는 완료 시각 |
| count_adjustment | INT | NOT NULL | 체크 칸을 눌러 고친 회차(자동으로 센 값과의 차이). 입금 완료 때 0 |
| material_rental_used, makeup_used | BIT | NOT NULL | 이번 주기 교구 대여·보강 사용. 입금 완료 때 false |
| last_paid_at | DATETIME(6) | NULL | 마지막 입금 문자 완료 시각 |
| ended_at | DATETIME(6) | NULL | 수업 종료 시각. NULL이면 진행 중 |

- 근태 수업 할당(`class_session`)·출결과 연결하지 않는다. 진행 회차 = `cycle_started_at` 뒤로 고른 요일의 `end_time`이 지난 횟수 + `count_adjustment`(0 미만이면 0). 4회 이상이면 입금 문자 필요.
- 운영 DDL `back/docs/sql/2026-12-private-lesson-ddl.sql`

### day_start, day_end — 하루 시작·종료 기록 (EMP-FR-020)

두 테이블은 같은 컬럼을 쓰고(`DayCheck` 공통 부모), `day_end`에만 `corrected_at`이 있다.

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| staff_id | BIGINT | NOT NULL, FK → member.id | 직원 |
| work_date | DATE | NOT NULL | 한국 시간 그날. UNIQUE (`staff_id`, `work_date`) |
| institution_id | BIGINT | NOT NULL, FK → institution.id | 대조한 기관(시작: 그날 첫 수업 기관, 종료: 마지막 수업 기관) |
| method | VARCHAR(20) | NOT NULL | `LOCATION`(자동 확정), `MANUAL`(수동 등록), `ADMIN`(관리자 직접 등록) |
| status | VARCHAR(20) | NOT NULL | `CONFIRMED`, `PENDING`, `REJECTED` |
| latitude, longitude, accuracy | DOUBLE | NULL | 기기가 보낸 위치 원본·정확도(m). 위치를 못 받았으면 NULL |
| distance_meters | INT | NULL | 기관 좌표까지 거리(m) |
| checked_at | DATETIME(6) | NOT NULL | 서버 시각. 정정해도 바뀌지 않는다 |
| reason | VARCHAR(200) | NULL | 수동·관리자 등록 사유 |
| reject_reason | VARCHAR(200) | NULL | |
| processed_by | BIGINT | NULL, FK → member.id | 승인·반려·직접 등록한 관리자 |
| processed_at | DATETIME(6) | NULL | |
| corrected_at | DATETIME(6) | NULL | (`day_end`만) 사진·특이사항 마지막 정정 시각. 이력은 두지 않는다 |

- 반려된 기록만 다시 확인해 덮어쓴다(처리 값도 지운다). `day_end`는 `day_start`가 확정·승인 대기일 때만 만들고, `day_start`가 나중에 반려돼도 지우지 않는다.
- `day_start`가 있는 직원·날짜의 `class_session`은 잠긴다.

### day_end_image — 하루 수업 사진 (EMP-FR-020)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| day_end_id | BIGINT | NOT NULL, FK → day_end.id | |
| image_key | VARCHAR(255) | NOT NULL | S3 객체 키 (`attendance/`) |
| sort_order | INT | NOT NULL | 표시 순서 |

### day_end_note — 기관별 특이사항 (EMP-FR-020)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| day_end_id | BIGINT | NOT NULL, FK → day_end.id | |
| institution_id | BIGINT | NOT NULL, FK → institution.id | 그날 수업한 기관 |
| note | TEXT | NOT NULL | 비어 있으면 행을 두지 않는다 |

- UNIQUE (`day_end_id`, `institution_id`): 기관마다 1건.

### day_check_attempt — 하루 시작·종료 위치 확인 시도 로그 (EMP-FR-020)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| staff_id | BIGINT | NOT NULL, FK → member.id | |
| work_date | DATE | NOT NULL | |
| type | VARCHAR(20) | NOT NULL | `START`, `END` |
| institution_id | BIGINT | NOT NULL, FK → institution.id | 대조한 기관 |
| latitude, longitude, accuracy | DOUBLE | NULL | |
| distance_meters | INT | NULL | |
| within_radius | BIT(1) | NOT NULL | 반경 안이면 1 |
| attempted_at | DATETIME(6) | NOT NULL | |

- 반경 재측정용(ADR-006). 하루 종료 전 위치 확인(저장 안 함)도 남긴다. 덮어쓰지 않는다. 보관 기간은 미정.
- INDEX (`staff_id`, `work_date`)
- 운영 DDL: `back/docs/sql/2026-11-day-attendance-ddl.sql`.

아래 수업 단위 기록(`class_start`·`class_start_attempt`·`class_end`·`class_end_image`)은 하루 단위 적용(#94) 전 기록이다. 새로 만들지 않고 보관·조회만 하며, 남은 승인 대기는 관리자가 처리할 수 있다.

### class_start — 수업 시작 기록 (EMP-FR-001, 002, 011)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| class_session_id | BIGINT | NOT NULL, UNIQUE, FK → class_session.id | 수업당 1건 |
| method | VARCHAR(20) | NOT NULL | `LOCATION`(자동 확정), `MANUAL`(수동 등록), `ADMIN`(관리자 직접 등록) |
| status | VARCHAR(20) | NOT NULL | `CONFIRMED`, `PENDING`, `REJECTED` |
| latitude, longitude, accuracy | DOUBLE | NULL | 기기가 보낸 위치 원본·정확도(m). 위치를 못 받았으면 NULL |
| distance_meters | INT | NULL | 기관 좌표까지 거리(m) |
| started_at | DATETIME(6) | NOT NULL | 서버 시각 |
| reason | VARCHAR(200) | NULL | 수동·관리자 등록 사유 |
| reject_reason | VARCHAR(200) | NULL | |
| note | VARCHAR(1000) | NULL | 수업 시작 특이사항 |
| processed_by | BIGINT | NULL, FK → member.id | 승인·반려·직접 등록한 관리자 |
| processed_at | DATETIME(6) | NULL | |

- 반려된 기록만 직원이 다시 확인해 덮어쓴다(처리 값·특이사항도 지운다).

### class_start_attempt — 수업 시작 확인 시도 로그 (EMP-FR-001)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| class_session_id | BIGINT | NOT NULL, FK → class_session.id | |
| member_id | BIGINT | NOT NULL, FK → member.id | |
| latitude, longitude, accuracy | DOUBLE | NULL | |
| distance_meters | INT | NULL | |
| within_radius | BIT(1) | NOT NULL | 반경 안이면 1 |
| attempted_at | DATETIME(6) | NOT NULL | |

- 반경 재측정용(ADR-006). 덮어쓰지 않는다. 보관 기간은 미정.
- INDEX (`class_session_id`)

### class_end — 수업 종료 기록 (EMP-FR-010, EMP-FR-014)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| class_session_id | BIGINT | NOT NULL, UNIQUE, FK → class_session.id | 수업당 1건 |
| writer_id | BIGINT | NOT NULL, FK → member.id | |
| ended_at | DATETIME(6) | NOT NULL | 서버 시각. 정정해도 바뀌지 않는다 |
| note | TEXT | NULL | 특이사항 |
| corrected_at | DATETIME(6) | NULL | 마지막 정정 시각. 이력은 두지 않는다 |

### class_end_image — 수업 사진 (EMP-FR-010)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| class_end_id | BIGINT | NOT NULL, FK → class_end.id | |
| image_key | VARCHAR(255) | NOT NULL | S3 객체 키 (`attendance/`) |
| sort_order | INT | NOT NULL | 표시 순서 |

- 운영 DDL: `back/docs/sql/attendance-ddl.sql` (로컬에서 Hibernate가 만든 DDL과 같다).

### about_curriculum_month — ABOUT 월별 커리큘럼 (FR-034)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| sort_order | INT | NOT NULL, UNIQUE | 줄 순서 1~3 |
| month_label | VARCHAR(10) | NOT NULL | 월 (`month`는 H2 예약어라 이름을 바꿈) |
| topic | VARCHAR(40) | NOT NULL | 활동 주제 |
| goal | VARCHAR(40) | NOT NULL, DEFAULT '' | 목표 (2026-11-19 추가. 추가 전에 저장된 줄은 빈 값) |

- 관리자가 저장한 값만 둔다(행 0개 또는 3개). 행이 없으면 화면은 `aboutContent.js`의 기본 문구를 쓴다 ([ADR-008](../../docs/adr/ADR-008-admin-static-content-editing.md)).
- 운영 DDL: `back/docs/sql/2026-11-about-curriculum-ddl.sql`, 목표 컬럼 추가 `back/docs/sql/2026-11-about-curriculum-goal-ddl.sql`.

### class_plan — 수업 계획안 (SCR-027, FR-032)

| 컬럼 | 타입 | 제약 | 설명 |
|---|---|---|---|
| id | BIGINT | PK | |
| kind | VARCHAR(10) | NOT NULL | `ANNUAL`(연간) / `MONTHLY`(월간) |
| title | VARCHAR(50) | NOT NULL | 제목 (예: 3월 계획안) |
| period | VARCHAR(100) | NOT NULL | 기간·대상 설명 (예: 2027.03 · 1~5주차 · 영아/유아) |
| file_key | VARCHAR(255) | NOT NULL | 공개 PDF S3 키(`plans/public/`). 관리자가 블러 처리한 PDF |
| original_file_key | VARCHAR(255) | NULL | 원본 PDF S3 키(`plans/original/`). 새 등록은 연간·월간 모두 필수(서비스 검증, 2026-11-26). 그 전에 올린 연간은 NULL일 수 있음 |

- PDF는 서버가 S3에서 읽어 전달하고, 원본은 기관 인증 방법이 정해지기 전까지 관리자만 받는다 ([ADR-009](../../docs/adr/ADR-009-monthly-plan-restricted-preview.md)).
- 운영 DDL: `back/docs/sql/2026-11-class-plan-ddl.sql`.

## 4. 테이블을 두지 않는 기능

| 기능 | 이유 |
|---|---|
| 상담 접수 메일 (FR-005) | 저장된 `consultation`을 읽어 발송만 한다 |
| 지원서 양식 다운로드 (FR-006) | 정적 파일 (프론트 또는 S3) |
| 지원서 업로드 (FR-007) | 관리자 메일로 전달만 하고 DB·S3에 남기지 않는다 |

## 5. 확인 필요

- 상담 신청 데이터 보관 기간(FR-023): 상담 완료 후 3년으로 결정(2026-10-15). 삭제 배치 주기는 미정.
- 인증 방식(JWT·세션)이 정해지면 리프레시 토큰 저장 테이블이 추가될 수 있다.
