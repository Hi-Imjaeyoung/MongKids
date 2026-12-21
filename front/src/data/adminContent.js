// 관리자 화면(SCR-014) 문구

import {
  participantGroups,
  quotePrograms,
  venueTypes,
} from './consultationContent'

export const adminPage = {
  eyebrow: 'MONGKIZ ADMIN',
  title: '관리자',
  menuLabel: '관리 메뉴',
  checking: '로그인 상태를 확인하는 중이에요.',
  loginRequired: '관리자 계정으로 로그인해 주세요.',
  login: '로그인',
  notAdmin: '관리자만 볼 수 있는 화면이에요.',
  goHome: '홈으로',
  loading: '불러오는 중이에요.',
}

// 헤더 이름 옆 진입 링크 (ADMIN만)
export const headerAdminLink = '관리자'

// 관리자 화면 전용 헤더: 로고 | 오늘 날짜 / [이름]님 / 로그아웃 (2026-11-24, #117)
export const adminHeader = {
  homeLabel: '몽키즈 홈',
  today: (date) => `${date.getMonth() + 1}월 ${date.getDate()}일`,
  memberSuffix: '님',
  logout: '로그아웃',
}

// 처리하지 않은(신규) 상담 건수 배지 (FR-005). 화면에는 숫자만 보이고 화면 읽기 프로그램에는 이 문구를 읽어 준다
export const newConsultationCountLabel = (count) => `신규 상담 ${count}건`

// group이 있으면 메뉴에서 그 이름 아래에 모은다. 근태 관리 메뉴(EMP-SCR-006) 문구는 attendanceAdminContent.js
// 묶음: 직원 관리 · 근태 관리 · 수업 관리 (사용자 결정 2026-12-17, #158).
// 맨 앞 대시보드(EMP-SCR-011, #159)가 /admin 첫 화면
export const adminTabs = [
  { id: 'dashboard', label: '대시보드' },
  { id: 'consultations', label: '상담 신청' },
  { id: 'reviews', label: '후기 관리' },
  { id: 'review-codes', label: '후기 작성 코드' },
  { id: 'members', label: '회원 · 직원 권한', group: '직원 관리' },
  { id: 'work-calendar', label: '근무 캘린더', group: '근태 관리' },
  { id: 'class-starts', label: '수업 시작·종료 승인', group: '근태 관리' },
  { id: 'class-records', label: '수업 기록', group: '근태 관리' },
  { id: 'class-sessions', label: '수업 할당', group: '수업 관리' },
  { id: 'institutions', label: '기관', group: '수업 관리' },
  { id: 'private-lessons', label: '1:1 수업관리', group: '수업 관리' },
]

// 상담 신청 (FR-004, FR-026)
export const consultationTypes = [
  { id: 'ALL', label: '전체' },
  { id: 'INSTITUTION', label: '기관', tone: 'blue' },
  { id: 'PERSONAL', label: '개인', tone: 'yellow' },
  // 견적 신청 (FR-031, 2026-11-05). 백엔드 구현 전이라 이 유형으로 거르면 아직 결과가 없다
  { id: 'QUOTE', label: '견적', tone: 'green' },
]

export const consultationStatuses = [
  { id: 'RECEIVED', label: '신규', tone: 'yellow' },
  { id: 'CONTACTED', label: '연락 완료', tone: 'blue' },
  { id: 'COMPLETED', label: '상담 완료', tone: 'green' },
]

export const consultationAdmin = {
  title: '상담 신청',
  description: '홈페이지로 들어온 기관·개인 상담과 견적 신청이에요. 최근 접수 순으로 보여요.',
  allStatuses: '모든 상태',
  listLabel: '상담 신청 목록',
  columns: { createdAt: '접수일', type: '유형', title: '신청자', phone: '연락처', status: '상태' },
  empty: '조건에 맞는 상담 신청이 없어요.',
  detailLabel: '상담 신청 상세',
  selectHint: '목록에서 신청자를 고르면 상세 내용이 여기에 보여요.',
  call: '전화 걸기',
  statusLabel: '처리 상태',
  receivedAt: '접수',
  completedAt: '상담 완료',
  privacyAgreedAt: '개인정보 수집 동의',
  healthAgreedAt: '건강정보 수집 동의',
  typeSuffix: ' 상담',
  delete: '신청 삭제',
  // 삭제 확인 창 (FR-035)
  deleteDialog: {
    title: '이 상담 신청을 삭제할까요?',
    closeLabel: '닫기',
    warning: '신청 내용이 모두 지워지고 되돌릴 수 없어요.',
    cancel: '취소',
    submit: '삭제',
    deleting: '삭제하는 중…',
  },
}

// 신청자 이름 (기관·단체명 또는 보호자 이름)
export const consultationTitle = (detail) =>
  detail.institution?.institutionName ?? detail.personal?.guardianName ?? detail.quote?.institutionName

// 유형별 상세 항목. format이 없으면 값을 그대로 보여 준다
export const institutionFields = [
  { key: 'institutionName', label: '기관명' },
  { key: 'preferredSchedule', label: '희망 일정' },
  { key: 'childAgeRange', label: '원아 연령' },
  { key: 'childCount', label: '원아 인원', format: (count) => `${count}명` },
  { key: 'note', label: '특이사항' },
]

// 아이 한 명을 한 줄로: "아이 1 · 김하늘 · 남아 · 2022-03-01 · 어린이집 이용 중"
const formatChild = (child, index) => [
  `아이 ${index + 1}`,
  child.name,
  child.gender === 'MALE' ? '남아' : '여아',
  child.birthDate ?? `${child.ageMonths}개월`,
  child.attendsDaycare ? '어린이집 이용 중' : '어린이집 이용하지 않음',
].join(' · ')

const labelsIn = (options) => (values) =>
  values.map((value) => options.find((option) => option.value === value)?.label ?? value).join(', ')

// 희망 일정은 2026-12-03 이전 신청이면 비어 있어 줄이 빠진다
export const personalFields = [
  { key: 'guardianName', label: '보호자 이름' },
  { key: 'children', label: '아이', format: (children) => children.map(formatChild).join('\n') },
  { key: 'address', label: '수업 주소' },
  { key: 'preferredSchedule', label: '희망 일정' },
  { key: 'temperament', label: '아이 성향' },
  { key: 'favoritePlay', label: '좋아하는 놀이' },
  { key: 'favoriteCharacter', label: '좋아하는 캐릭터' },
  { key: 'healthNote', label: '건강 · 주의사항' },
  { key: 'motivation', label: '신청 이유' },
]

// 견적 신청 (FR-031). 응답은 견적 신청 요청(createQuoteConsultation)과 같은 이름으로 받는다

export const quoteFields = [
  { key: 'institutionName', label: '기관·단체명' },
  { key: 'eventDate', label: '행사 날짜' },
  // 서버는 'HH:mm:ss'로 준다
  { key: 'eventTime', label: '시작 시간', format: (time) => time.slice(0, 5) },
  { key: 'scheduleUndecided', label: '행사 일정', format: (undecided) => (undecided ? '일정 미정' : null) },
  { key: 'venueType', label: '행사 장소', format: (value) => labelsIn(venueTypes)([value]) },
  { key: 'address', label: '행사 주소' },
  { key: 'participantGroups', label: '참여 대상', format: labelsIn(participantGroups) },
  { key: 'childCount', label: '아동 인원', format: (count) => `${count}명` },
  { key: 'guardianCount', label: '보호자 인원', format: (count) => `${count}명` },
  { key: 'programs', label: '희망 프로그램', format: labelsIn(quotePrograms) },
  { key: 'note', label: '추가 요청사항' },
]

// 후기 관리 (FR-021)
export const reviewAdmin = {
  title: '후기 관리',
  description: '부적절한 후기는 숨기면 후기 페이지에서 보이지 않아요. 숨긴 후기는 언제든 다시 공개할 수 있어요.',
  hiddenOnly: '숨긴 후기만 보기',
  hiddenBadge: '숨김',
  hide: '숨기기',
  unhide: '다시 공개',
  photos: (count) => `사진 ${count}장`,
  replied: '관리자 답글 있음',
  noReply: '답글 없음',
  viewOnPage: '후기 페이지에서 답글 달기',
  empty: '조건에 맞는 후기가 없어요.',
}

// 회원 · 직원 권한 (FR-022)
export const memberRoles = [
  { id: 'ALL', label: '전체' },
  { id: 'STAFF', label: '직원', tone: 'blue' },
  { id: 'MEMBER', label: '일반 회원', tone: 'gray' },
  { id: 'ADMIN', label: '관리자', tone: 'dark', hidden: true },
]

export const memberProviders = {
  KAKAO: '카카오',
  NAVER: '네이버',
}

export const memberAdmin = {
  title: '회원 · 직원 권한',
  description: '직원으로 지정한 회원은 수업 현장·연구소 게시물을 쓰고, 자기 글을 수정·삭제할 수 있어요.',
  searchLabel: '회원 검색',
  searchPlaceholder: '이름 또는 전화번호',
  search: '검색',
  listLabel: '회원 목록',
  columns: { name: '이름', phone: '전화번호', provider: '가입 경로', createdAt: '가입일', role: '권한' },
  empty: '조건에 맞는 회원이 없어요.',
  includeNoPhone: '전화번호 없는 회원도 보기',
  grant: '직원으로 지정',
  revoke: '직원 해제',
  grantConfirm: (name) => `${name} 님을 직원으로 지정할까요?\n수업 현장·연구소 게시물을 쓰고 자기 글을 수정·삭제할 수 있게 됩니다.`,
  revokeConfirm: (name) =>
    `${name} 님의 직원 권한을 해제할까요?\n이미 쓴 게시물은 남지만, 새 글 작성과 자기 글 수정·삭제는 할 수 없게 됩니다.`,
}

// 후기 작성 코드 (FR-029, ADR-005). 후기 작성 때 코드 확인(FR-030)은 따로 만든다
export const reviewCodeKinds = [
  { id: 'SINGLE', label: '1회용', description: '1:1 고객에게 줘요. 한 번 쓰면 끝나요.', tone: 'yellow' },
  { id: 'BUNDLE', label: '묶음', description: '기관을 통해 보호자에게 나눠 줘요. 사용 횟수를 정해요.', tone: 'blue' },
]

export const reviewCodeStatuses = {
  ACTIVE: { label: '사용 가능', tone: 'green' },
  USED_UP: { label: '다 씀', tone: 'gray' },
  EXPIRED: { label: '만료', tone: 'gray' },
  REVOKED: { label: '폐기', tone: 'red' },
}

// active 조건: ALL은 전체, ACTIVE는 사용 가능한 코드만, ENDED는 끝난 코드(다 씀·만료·폐기)만
export const reviewCodeFilters = [
  { id: 'ALL', label: '전체' },
  { id: 'ACTIVE', label: '사용 가능' },
  { id: 'ENDED', label: '끝난 코드' },
]

export const reviewCodeAdmin = {
  title: '후기 작성 코드',
  description:
    '후기는 코드를 받은 회원만 쓸 수 있어요. 1:1 고객에게는 1회용 코드를, 기관에는 보호자에게 나눠 줄 묶음 코드를 발급해요.',
  formTitle: '새 코드 발급',
  kind: '종류',
  maxUses: '사용 횟수',
  expiresOn: '만료일',
  expiresHint: '만료일까지 쓸 수 있어요. 오늘부터 1년 안으로 정해요.',
  memo: '배포처 메모 (선택)',
  memoPlaceholder: '예: 햇살어린이집 11월 수업',
  memoHint: '어디에 나눠 준 코드인지 적어 두세요. 보호자 이름 같은 개인정보는 적지 않아요.',
  issue: '코드 발급',
  issuing: '발급하는 중…',
  issued: '코드를 발급했어요. 고객이나 기관에 전달해 주세요.',
  copy: '복사',
  copied: '복사됨',
  // 처음 열 때 기본값 (사용자 결정 2026-11-24: 만료 30일 뒤, 묶음 30회)
  defaultExpiryDays: 30,
  defaultMaxUses: 30,
  maxMaxUses: 500,
  maxExpiryDays: 365,
  memoMaxLength: 50,
  filterLabel: '코드 상태',
  listLabel: '발급한 코드 목록',
  columns: { code: '코드', kind: '종류', usage: '사용', expiresOn: '만료일', status: '상태' },
  issuedAt: '발급',
  bundleUsage: (used, max) => `${used} / ${max}회`,
  singleUsed: '사용함',
  singleUnused: '안 씀',
  empty: '조건에 맞는 코드가 없어요.',
  revoke: '폐기',
  revokeLabel: (code) => `${code} 폐기`,
  revokeConfirm: (code) => `${code} 코드를 폐기할까요?\n폐기하면 이 코드로 더는 후기를 쓸 수 없어요. 이미 쓴 후기는 그대로 남아요.`,
}

// 관리자 대시보드 (EMP-SCR-011): 이번 주 시간표(EMP-SCR-008 격자) · 할 일(EMP-FR-029) · 이번 주 현황(EMP-FR-030)
export const dashboardAdmin = {
  title: '대시보드',
  timetable: {
    title: '이번 주 시간표',
    more: '근무 캘린더에서 보기',
  },
  todos: {
    title: '할 일',
    countLabel: (count) => `할 일 ${count}건`,
    hint: '처리하면 목록에서 빠져요',
    done: '할 일을 다 했어요!',
    count: (count) => `${count}건`,
    payments: {
      title: '입금 문자',
      rule: '"완료"를 누르면 입금 완료로 처리',
      name: (child, cycle) => `${child} · ${cycle}회차`,
      sub: (staff, schedule, count) => `${staff} · ${schedule} · 잔여 수업 ${count}/4`,
    },
    pendingDays: {
      title: '하루 시작·종료 승인',
      name: (staff, date) => `${staff} · ${date}`,
      go: '하루 근무 상세',
    },
    consultations: {
      title: '새 상담 신청',
      sub: (type, received) => `${type} · ${received} 접수`,
      go: '상담 신청',
    },
    scrollLabel: (title) => `${title} 할 일`,
  },
  stats: {
    title: '이번 주 현황',
    period: (from) => `${from} ~ 오늘`,
    members: { label: '회원 수', unit: '명', sub: '이번 주 가입' },
    likes: { label: '게시물 좋아요', unit: '개', sub: '이번 주' },
    reviews: { label: '후기', unit: '개', sub: '이번 주 작성' },
    visitors: {
      label: '홈페이지 방문자',
      unit: '명',
      sub: '지난주 같은 기간보다',
      source: 'Google Analytics 기준',
      unavailable: 'Google Analytics 연동 전이거나 불러오지 못했어요.',
    },
    plus: (count) => `+${count.toLocaleString()}`,
    change: (current, previous) => {
      if (previous === 0) return current > 0 ? '+100%' : '0%'
      const rate = Math.round(((current - previous) / previous) * 100)
      return rate > 0 ? `+${rate}%` : `${rate}%`
    },
    barsLabel: (label, values) => `${label} 요일별 ${values}`,
    weekdays: ['월', '화', '수', '목', '금', '토', '일'],
  },
}
