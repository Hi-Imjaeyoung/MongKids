# CLAUDE.md

이 파일은 Mongkids 프론트엔드에서 작업할 때 Claude Code(및 개발자)가 따라야 할 핵심 규칙을 담는다.
저장소 공통 규칙은 루트 [CLAUDE.md](../CLAUDE.md), 프론트엔드 상세 규칙은 `front/docs/` 아래 문서를 참고한다.

## 프로젝트 개요

- Mongkids 웹 프론트엔드 (Vite + React SPA)
- 현재 상태: 홈 화면(SCR-001)을 기획 v4 구성으로 정적 데이터 구현 (공통 푸터·모바일 하단 상담 바 포함). 소셜 로그인 모달(SCR-013, FR-018), 수업 현장(SCR-006, FR-008) 목록·상세·작성·수정·댓글(FR-010)·공감(FR-011) API 연동, 몽키즈 연구소(SCR-024) 목록·검색·상세·작성·수정·공감 API 연동(상세·작성은 수업 현장 화면 재사용), 기관 상담 신청 모달(SCR-009, FR-001), 개인 상담 신청 2단계 모달(SCR-010, FR-002), 운동회 견적 요청 모달(SCR-011, FR-031, 운동회·체육대회 상세에서 열림, 백엔드 API 구현 전), ABOUT 몽키즈(SCR-002)·체육/행사 프로그램 전체 안내·상세(SCR-003, SCR-016~020, 특수 체육 SCR-026)·자주 묻는 질문(SCR-022) 정적 화면, 수업 후기(SCR-012) `/reviews` 목록(무한 스크롤)·작성·수정·삭제·관리자 답글(FR-017) API 연동, 관리자 화면(SCR-014) `/admin` 상담 신청·후기 숨김·직원 권한·후기 작성 코드(FR-029: 발급·목록·폐기) API 연동, `/admin`은 사이트 헤더 대신 관리자 헤더(`layout/AdminHeader`: 로고 · 날짜 / 이름 / 로그아웃)·푸터 없음·본문 최대 폭 없음(#117), 데스크톱 105% 배율(`--admin-zoom`), 신규 상담 건수 배지(FR-005, `EventSource` SSE 구독). react-router-dom 라우팅. 근태 관리 하루 단위 수업 시작·종료 체크(EMP-SCR-001, EMP-FR-020, #94) `/attendance`: 오늘 하루 카드·기관별 수업(첫·마지막 기관), Geolocation 위치 확인(시작: 첫 기관, 종료: 마지막 기관)·실패·권한 안내, 시작·종료 수동 등록, 하루 사진 묶음·기관별 특이사항·당일 정정(공용 `common/PhotoUploader`), 날짜별 수업 기록(헤더 시계 버튼 → 주간 날짜 띠·월 달력, 지난 기록 읽기 전용·앞으로 `예정`, 하루 단위 적용 전 날짜는 수업별 기록 읽기 전용, EMP-FR-015). 직원·관리자에게만 헤더 "수업 체크" 링크, 고객용 푸터·빠른 상담 버튼 숨김. 근태 관리자 화면(EMP-SCR-006) `/admin` "근태 관리" 메뉴(지연 로딩): 근무 캘린더(EMP-FR-017, #95: 주간 표·월간 달력·직원별 합계, 칸 → 하루 근무 상세 ④)·수업 시작·종료 승인·수업 기록(하루 근무 상세 ④: 시작·종료 각각 승인·반려·직접 등록)·수업 할당(직원 미정 "나중에 배정"·고르기로 일괄 배정, 근무 캘린더 "미정" 줄, EMP-FR-021 #114, 수업 유형 정기/행사·"행사" 태그 #110, "전체 수업 / 미정 수업 배정" 전환: 정기 수업 묶음 담당 직원 추천·바로 배정 EMP-SCR-007 #125)·기관(표: 지역 탭·기관 이름 가나다순(EMP-FR-025, #137, `RegionTabs`, 주소로 지역 추천 `institutionRegion.js`), 앞으로 수업 요일·시간·다음 수업·남은 수업, 줄마다 수업 추가·수정·삭제, 삭제 확인에 지워질 수 표시. 등록·수정은 카카오맵 SDK, `VITE_KAKAO_MAP_KEY`). 관리자 메뉴는 직원 관리·근태 관리·수업 관리로 묶음(2026-12-17). 1:1 수업관리(EMP-SCR-010, EMP-FR-028, #158) "수업 관리" 메뉴: 목록 표(잔여 수업 초록 체크 칸 눌러 보정, 교구 대여·보강 사용 가능/사용함 배지, 입금 문자 "완료"·"완료 · N회 지남"), 아이 칸 → 정보 창(메모·교구 대여·보강 수정), 등록·수정 폼, 입금 완료 확인 창. 관리자 대시보드(EMP-SCR-011, #159) `/admin` 첫 메뉴(지연 로딩): 위에 할 일(EMP-FR-029: 입금 문자 "완료"·승인 대기 → 하루 근무 상세·새 상담 → 상담 신청 메뉴, 종류마다 2건 넘으면 칸 안 스크롤)·이번 주 현황(EMP-FR-030: 회원 수·게시물 좋아요·후기·홈페이지 방문자 2×2 칸, 요일별 막대, 방문자 값 없으면 안내)을 같은 높이(560px)로 나란히, 아래에 이번 주 시간표(`WorkTimetable` 재사용, 주 이동, 수업 → 하루 근무 상세 `DayDetailModal` 공용, 겹치면 길어져 맨 아래). 내 정보(SCR-025) `/me`: 헤더 "[이름]님"에서 진입, 정보 카드·SNS 수신 동의 스위치(FR-019, FR-027), 회원 탈퇴 확인 창(데스크톱 모달·모바일 전체 화면) → `/oauth2/authorization/{provider}-withdraw` 재로그인, 성공하면 홈 `/?withdrawn=true`에서 완료 모달, 실패하면 `/me?withdrawError=코드` 안내(FR-028). 개인정보처리방침(SCR-023) `/privacy`: 푸터 링크에서 진입, 정적 데이터(`privacyContent.js`, 시행일 `effectiveDate`), 목차·조항 10개. 강사 채용(SCR-007) `/recruit`: ABOUT 강사 소개 "강사 채용" 링크에서 진입(GNB 없음), 모집 요강·지원서 양식 내려받기(`recruitTemplate.href`, 파일 준비 전에는 안내 문구)·지원서 올리기(PDF·DOCX·HWP 1개, 10MB)·개인정보 동의·제출(FR-007, FR-023, 백엔드 API 구현 전). 수업 계획안(SCR-027) `/plans`: ABOUT 새로운 활동 경험 테마 예시 아래 "세부 수업 바로가기" 버튼에서 진입(#120), 계획안 API 연동(FR-032, #107), `pdfjs-dist`로 PDF 쪽을 캔버스에 그려 확대·축소(지연 로딩, 저장 메뉴·끌기 막음), 연간·월간 모두 관리자가 올린 블러 PDF를 보여 주고 판 위쪽에 한 줄 잠김 안내(PDF를 덮지 않음, 2026-11-26). 관리자는 같은 화면에서 계획안 추가·수정·삭제(연간·월간 모두 블러 PDF·원본 PDF)와 블러본/원본 전환(원본은 기관 인증 전까지 관리자만, ADR-009).
- 요구사항 (백엔드와 공유) → [../docs/requirements/requirement_homepage.md](../docs/requirements/requirement_homepage.md)
- 진행 사항 (백엔드와 공유) → [../docs/progress.md](../docs/progress.md)
- 디자인 시안 → [../docs/design/](../docs/design/)

## 기술 스택

| 구분 | 내용 |
|---|---|
| Language | JavaScript (JSX). TypeScript 미사용 |
| Framework | React 19, react-router-dom 7 |
| Editor | TipTap 3 (게시물 본문 HTML 편집기, 작성 화면만 지연 로딩), DOMPurify (본문 출력 전 정화) |
| PDF | pdf.js `pdfjs-dist` 6 (수업 계획안 보기, 처음 필요할 때 지연 로딩) |
| Build | Vite 8 (`@vitejs/plugin-react`) |
| Lint | ESLint 10 (react-hooks, react-refresh) |
| Style | 일반 CSS (컴포넌트별 파일) + `src/index.css` 디자인 토큰 |
| Font | Pretendard (CDN, `index.html`) |

## 자주 쓰는 명령 (`front/`에서)

```bash
npm install
npm run dev        # 개발 서버
npm run lint       # ESLint
npm run build      # 프로덕션 빌드 (dist/)
npm run preview    # 빌드 결과 미리보기
```

## 아키텍처 요약 → [docs/architecture.md](docs/architecture.md)

- `pages/`(화면 조립·API 호출) → `components/{layout,home,about,program,faq,auth,member,news,lab,review,consultation,admin,attendance,plan,common}/`(UI) ← `data/`(콘텐츠). 라우트는 `App.jsx`
- API 호출은 `src/api/`(`client.js`의 `request`가 `ApiResponse`를 풀어 `data`만 반환). 인증은 HttpOnly 쿠키라 토큰을 JS에서 다루지 않는다.
- 화면 문구·수치·목록은 컴포넌트에 하드코딩하지 않고 `src/data/`에 둔다. API 연동 시 이 데이터만 응답값으로 교체한다.

## 핵심 코딩 규칙 → [docs/coding-conventions.md](docs/coding-conventions.md)

- 함수 컴포넌트 + `export default`. 파일명은 PascalCase (`ServiceCards.jsx`).
- 컴포넌트 CSS는 같은 폴더에 같은 이름으로 두고 컴포넌트에서 import (`ServiceCards.css`).
- 클래스명은 BEM 형식 (`service-card__title`, `service-card--blue`).
- 색상·둥글기·그림자는 `src/index.css`의 CSS 변수를 사용한다. 값 직접 입력 지양.
- 버튼은 `common/Button`, 이미지 자리는 `common/ImagePlaceholder`를 재사용한다.

## Git → [../docs/git-workflow.md](../docs/git-workflow.md)

- 프론트엔드 커밋은 scope `front` 사용 (`feat(front): ...`, `fix(front): ...`)

## Claude 작업 원칙 (프론트엔드)

공통 원칙은 루트 [CLAUDE.md](../CLAUDE.md)를 따른다.

- 코드를 바꾼 뒤에는 `front/`에서 `npm run lint && npm run build`로 검증하고 결과를 그대로 보고한다.
- 화면 변경은 가능하면 실제로 띄워 데스크톱·모바일 폭에서 확인한다.
- 기존 코드의 스타일(들여쓰기: 공백 2칸, 세미콜론 없음, 작은따옴표)을 따른다.

## 알려진 이슈 / TODO

- [x] 소개 대표 사진, 운동회·공공기관 상세 사진 적용 (2026-11-05, 사용자 제공 그림. 나머지 사진·아이콘은 #64)
- [x] 라우팅 도입. 화면이 없는 메뉴는 아직 `#` 앵커
- [x] 운영 배포 시 SPA 딥링크 폴백: CloudFront Function `mongkiz-spa-router`로 적용 (2026-10-22) → [../docs/deploy-checklist.md](../docs/deploy-checklist.md) A
- [x] `vite.config.js`에 `/api`, `/oauth2`, `/login/oauth2` 프록시 설정 (`changeOrigin: false` 유지: OAuth redirect_uri가 프론트 주소로 만들어져야 함)
- [ ] 로그인·게시물·상담 신청 외 API 미연동
