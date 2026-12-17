# 디자인 시안

화면 디자인 시안과 관리 규칙을 둔다. 화면 ID는 [requirement_homepage.md](../requirements/requirement_homepage.md)를 따른다.

## 관리 규칙

초안은 아티팩트에서 작업하고, 확정되면 PNG를 이 폴더에 커밋한다.

- **초안 단계**: 아티팩트에서 작업·수정하고 코멘트로 의견을 받는다. 요구사항 표의 `디자인` 칸에는 `[초안](아티팩트 링크)`를 적고, 상태는 "디자인 초안, 확정 필요"로 둔다.
- **확정 시점**: 화면을 PNG로 내보내 `docs/design/{화면명}.png`로 커밋한다. `디자인` 칸은 `[recruit.png](design/recruit.png) · [편집 원본](아티팩트 링크)` 형식으로 바꾼다.
- **기준**: 구현·리뷰의 기준은 이 폴더의 PNG다. 아티팩트는 편집 원본이며, 확정 후 아티팩트를 고치면 PNG를 다시 내보내 함께 갱신한다.
- **공유**: 아티팩트는 기본 비공개다. 팀원에게 보여줄 때는 아티팩트의 Share 메뉴에서 공유한다.
- **파일명**: 소문자 영문, 화면 단위로 짓는다. 모바일은 `{화면명}-mobile.png`.

## 시안 목록

| 화면 | PNG (확정본) | 편집 원본 | 상태 |
|---|---|---|---|
| SCR-001 홈 | - | [아티팩트](https://claude.ai/artifact/JDRpMgxehzpa1g9cRtztPy) | 기획 v4 반영해 수정 (2026-10-18, 데스크톱). 확정 PNG 다시 내보내기 필요 |
| SCR-002 ABOUT 몽키즈 | - | [아티팩트](https://claude.ai/artifact/JDRpMgxehzpa1g9cRtztPy) | 초안 승인 (2026-10-20, 데스크톱·모바일). 사용자 수정 반영해 다시 정리(2026-11-19, 연령별 카드 3개, WHY 카드 4개). 빈칸 문구 채운 뒤 확정 PNG 내보내기 필요 |
| SCR-003 체육/행사 프로그램 | - | [아티팩트](https://claude.ai/artifact/JDRpMgxehzpa1g9cRtztPy) | 초안 (2026-10-20, 기획 v4 기준, 데스크톱·모바일). 확정 필요 |
| SCR-016~020 프로그램 상세 | - | [아티팩트](https://claude.ai/artifact/JDRpMgxehzpa1g9cRtztPy) | 초안 (2026-10-20, 기획 v4 기준, 데스크톱 5종 + 모바일은 SCR-016 대표). 확정 필요 |
| SCR-012 수업 후기 | - | [아티팩트](https://claude.ai/artifact/JDRpMgxehzpa1g9cRtztPy) | 초안 승인 (2026-10-20, 목록·작성, 데스크톱·모바일). 확정 PNG 내보내기 필요 |
| SCR-022 자주 묻는 질문 | - | [아티팩트](https://claude.ai/artifact/JDRpMgxehzpa1g9cRtztPy) | 초안 승인 (2026-10-20, 데스크톱·모바일, 탭·펼치기 동작, 분류별 질문은 기획 v4 문구). 확정 PNG 내보내기 필요 |
| SCR-024 몽키즈 연구소 | - | [아티팩트](https://claude.ai/artifact/JDRpMgxehzpa1g9cRtztPy) | 초안 (확정 필요, 데스크톱·모바일, 검색창 포함) |
| SCR-006 수업 현장 | - | [아티팩트](https://claude.ai/artifact/JDRpMgxehzpa1g9cRtztPy) | 초안 (확정 필요) |
| SCR-009 기관 상담 신청 | - | [아티팩트](https://claude.ai/artifact/JDRpMgxehzpa1g9cRtztPy) | 초안 (확정 필요) |
| SCR-010 개인 상담 신청 | - | [아티팩트](https://claude.ai/artifact/JDRpMgxehzpa1g9cRtztPy) | 초안 (확정 필요) |
| SCR-007 강사 채용 | - | [아티팩트](https://claude.ai/artifact/JDRpMgxehzpa1g9cRtztPy) | 간소화안 초안 승인 (2026-11-19, 페이지 `SCR-007 강사 채용`의 "간소화안" 데스크톱·모바일, 양식 내려받기·지원서 올리기·동의·접수 완료). 같은 페이지의 기존 초안은 참고용. `/recruit`로 구현(#103). 확정 PNG 내보내기 필요 |
| SCR-015 게시물 작성·수정 | - | [아티팩트](https://claude.ai/artifact/JDRpMgxehzpa1g9cRtztPy) | 초안 (확정 필요) |
| SCR-023 개인정보처리방침 | - | [아티팩트](https://claude.ai/artifact/JDRpMgxehzpa1g9cRtztPy) | 초안 (2026-11-03, 페이지 `SCR-023 개인정보처리방침`, 데스크톱·모바일). 확인 항목·시행일 사용자 결정 반영(2026-11-03), 첫 판은 최종 개정일·이전 방침 보기 없음. `/privacy`로 구현. 법률 검토 후 확정 필요 |
| SCR-027 수업 계획안 | - | [아티팩트](https://claude.ai/artifact/JDRpMgxehzpa1g9cRtztPy) | 초안 (2026-11-19, 페이지 `SCR-027 수업 계획안`, 데스크톱·모바일, 열람 상태 4종 비로그인·인증 전·인증 확인 중·인증 회원). 연간 계획안은 공개, 월간 계획안은 인증 회원만(사용자 결정 2026-11-19). PDF는 화면 안 보기만(내려받기·인쇄 없음), 인증 회원 워터마크 제안. PDF 영역은 자리 표시. 확정 필요 |
| EMP-SCR-001 수업 시작·종료 체크 (근태 관리) | - | [아티팩트](https://claude.ai/artifact/JDRpMgxehzpa1g9cRtztPy) | 시안 확정 (2026-10-29, 페이지 `EMP-SCR-001 수업 시작·종료 체크`, 모바일 390, 7화면: 오늘 수업·위치 확인 실패·위치 권한 안내·수동 등록·시작 확정·수업 종료·기록 정정). 확정 PNG 내보내기 필요. 날짜별 수업 기록 4화면 추가 초안 승인(2026-11-02, ⑧ 지난 날짜·⑨ 기록 보기·⑩ 앞으로 날짜·⑪ 달력, 구현 #71) |
| EMP-SCR-006 근태 관리자 | - | [아티팩트](https://claude.ai/artifact/JDRpMgxehzpa1g9cRtztPy) | 초안 승인 (2026-10-30, 페이지 `EMP-SCR-006 근태 관리자`, 데스크톱 4화면: 수업 시작 승인·수업 기록·수업 할당·기관 위치 + 직접 등록 대화상자 + 모바일 수업 시작 승인). 구현에서 상세·승인·기관·수업 등록 폼을 오른쪽 칸 대신 모달로 바꿈(사용자 결정 2026-10-30, 시안에는 미반영). 확정 PNG 내보내기 필요 |
| EMP-SCR-008 직원별 주간 시간표 | - | [아티팩트](https://claude.ai/artifact/JDRpMgxehzpa1g9cRtztPy) | 코드 기준 시안 (2026-12-17, 페이지 `EMP 하루 근무 …`의 "직원별 시간표", 구현 #140을 옮김). 같은 날 관리자 시안 전체의 헤더·메뉴를 코드 기준(관리자 헤더, 직원 관리·근태 관리·수업 관리 묶음)으로 맞춤. 근태 관리 화면 본문은 이전 초안 그대로 |
| EMP-SCR-011 관리자 대시보드 | - | [아티팩트](https://claude.ai/artifact/JDRpMgxehzpa1g9cRtztPy) | 초안 (2026-12-17, 페이지 `EMP-SCR-011 관리자 대시보드`, 데스크톱 1280: 위 이번 주 시간표, 아래 할 일 목록(입금 문자·하루 시작·종료 승인·새 상담) + 이번 주 현황 4칸(회원 수·게시물 좋아요·후기 요일별 추이, 방문자 수)). 미정 수업은 할 일에서 뺌(사용자 결정 2026-12-17). 할 일 이동 화면은 제안, 방문자 수 연동 방식 미결 (#159). 확정 필요 |

- 초안은 아티팩트 하나("MongKids 화면 초안")에 모으고, 화면마다 페이지(`SCR-006 수업 현장` 등)를 나눈다.
