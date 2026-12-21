// 관리자 화면(SCR-014) API. 모두 관리자(ADMIN)만 호출할 수 있다
import { request } from './client'

function jsonBody(body) {
  return { headers: { 'Content-Type': 'application/json' }, body: JSON.stringify(body) }
}

// 값이 없는 조건은 빼고 쿼리 문자열을 만든다
function query(params) {
  const search = new URLSearchParams()
  Object.entries(params).forEach(([key, value]) => {
    if (value !== undefined && value !== null && value !== '') search.set(key, value)
  })
  return search.toString()
}

// 상담 신청 (FR-004, FR-026). 최근 접수 순, type·status가 없으면 전체
export function getConsultations({ type, status, page = 0, size = 20 } = {}) {
  return request(`/api/v1/admin/consultations?${query({ type, status, page, size })}`)
}

export function getConsultation(consultationId) {
  return request(`/api/v1/admin/consultations/${consultationId}`)
}

// 처리 상태 변경. 바뀐 상세(ConsultationDetailResponse)를 돌려준다
export function changeConsultationStatus(consultationId, status) {
  return request(`/api/v1/admin/consultations/${consultationId}/status`, { method: 'PUT', ...jsonBody({ status }) })
}

// 신청 한 건을 완전히 지운다 (FR-035). 되돌릴 수 없다
export function deleteConsultation(consultationId) {
  return request(`/api/v1/admin/consultations/${consultationId}`, { method: 'DELETE' })
}

// 신규 상담 건수 실시간 구독 (FR-005, SSE). 연결하면 바로 현재 건수가 오고, 바뀔 때마다 다시 온다.
// 끊기면 EventSource가 알아서 다시 연결한다. 돌려준 함수를 부르면 구독을 닫는다
export function subscribeNewConsultationCount(onCount) {
  const source = new EventSource('/api/v1/admin/consultations/new-count/stream')
  source.addEventListener('new-count', (event) => onCount(Number(event.data)))
  return () => source.close()
}

// 후기 (FR-021). 숨긴 후기도 포함한다. 항목은 { review, hidden, hiddenAt }
export function getAdminReviews({ hiddenOnly = false, page = 0, size = 20 } = {}) {
  return request(`/api/v1/admin/reviews?${query({ hiddenOnly, page, size })}`)
}

export function changeReviewHidden(reviewId, hidden) {
  return request(`/api/v1/admin/reviews/${reviewId}/hidden`, { method: 'PUT', ...jsonBody({ hidden }) })
}

// 회원·직원 권한 (FR-022). keyword는 이름 또는 전화번호
export function getMembers({ role, keyword, includeNoPhone = false, page = 0, size = 20 } = {}) {
  return request(`/api/v1/admin/members?${query({ role, keyword, includeNoPhone, page, size })}`)
}

// role: 'STAFF'(지정) | 'MEMBER'(해제)
export function changeMemberRole(memberId, role) {
  return request(`/api/v1/admin/members/${memberId}/role`, { method: 'PUT', ...jsonBody({ role }) })
}

// 근태 관리 (EMP-SCR-006) ---------------------------------------------------------
// 수업 항목은 AdminClassSessionResponse { staffId, staffName, institutionId, classSession }

// 하루 단위 적용 전 수업 단위 기록의 남은 승인 대기, 먼저 등록한 순 (EMP-FR-011)
export function getPendingStarts() {
  return request('/api/v1/admin/attendance/pending-starts')
}

export function approveStart(classSessionId) {
  return request(`/api/v1/admin/attendance/classes/${classSessionId}/start/approve`, { method: 'POST' })
}

export function rejectStart(classSessionId, reason) {
  return request(`/api/v1/admin/attendance/classes/${classSessionId}/start/reject`, {
    method: 'POST',
    ...jsonBody({ reason }),
  })
}

// 하루 단위(EMP-FR-020) 항목은 AdminWorkDayResponse { staffId, staffName, day }. type은 'start' | 'end'

// 하루 시작이나 종료가 승인 대기인 하루, 먼저 등록한 순
export function getPendingDays() {
  return request('/api/v1/admin/attendance/pending-days')
}

// 기간(최대 31일)·직원·기관별 하루 기록 (EMP-FR-003, 007). 날짜는 'YYYY-MM-DD'
export function getAdminDays({ from, to, staffId, institutionId }) {
  return request(`/api/v1/admin/attendance/days?${query({ from, to, staffId, institutionId })}`)
}

function dayPath(staffId, date, type) {
  return `/api/v1/admin/attendance/staff/${staffId}/days/${date}/${type}`
}

export function approveDay(staffId, date, type) {
  return request(`${dayPath(staffId, date, type)}/approve`, { method: 'POST' })
}

export function rejectDay(staffId, date, type, reason) {
  return request(`${dayPath(staffId, date, type)}/reject`, { method: 'POST', ...jsonBody({ reason }) })
}

// 관리자 직접 등록. 기록이 없거나 반려된 경우만, 지난 날짜도 가능
export function registerDay(staffId, date, type, reason) {
  return request(dayPath(staffId, date, type), { method: 'POST', ...jsonBody({ reason }) })
}

// 기간(최대 31일)·직원·기관별 수업 (수업 할당 EMP-FR-004). 날짜는 'YYYY-MM-DD'
// unassigned면 직원 미정 수업만 (EMP-FR-021). 항목의 staffId·staffName이 null이면 미정
export function getClassRecords({ from, to, staffId, unassigned, institutionId }) {
  return request(
    `/api/v1/admin/attendance/classes?${query({ from, to, staffId, unassigned: unassigned || null, institutionId })}`,
  )
}

// 직원 미정 수업 여러 회에 직원 한 명을 한꺼번에 배정 (EMP-FR-021). 겹치거나 이미 배정된 수업이 있으면 하나도 배정하지 않는다
export function assignClassSessionsStaff(classSessionIds, staffId) {
  return request('/api/v1/admin/attendance/classes/staff', {
    method: 'PUT',
    ...jsonBody({ classSessionIds, staffId }),
  })
}

// 수업 반복 등록 (EMP-FR-004). { institutionId, staffId, firstDate, lastDate, daysOfWeek, startTime, endTime, target }
export function createClassSessions(body) {
  return request('/api/v1/admin/attendance/classes', { method: 'POST', ...jsonBody(body) })
}

// { institutionId, staffId, classDate, startTime, endTime, target }
export function updateClassSession(classSessionId, body) {
  return request(`/api/v1/admin/attendance/classes/${classSessionId}`, { method: 'PUT', ...jsonBody(body) })
}

export function deleteClassSession(classSessionId) {
  return request(`/api/v1/admin/attendance/classes/${classSessionId}`, { method: 'DELETE' })
}

// 오늘 이후 직원 미정 회차가 남은 정기 수업 (EMP-SCR-007) → UnassignedSeriesResponse[]
export function getUnassignedSeries() {
  return request('/api/v1/admin/attendance/series/unassigned')
}

// 정기 수업 담당 직원 추천 (EMP-FR-022) → { series, weekCount, candidates, unavailable }
export function getSeriesStaffSuggestions(seriesId) {
  return request(`/api/v1/admin/attendance/series/${seriesId}/staff-suggestions`)
}

// 정기 수업의 오늘 이후 미정 회차를 직원 한 명에게 배정 → AdminClassSessionResponse[]
// warningsAcknowledged: 배정 불가 직원을 경고 확인 뒤 배정할 때 true (시간 겹침도 허용, EMP-FR-022)
export function assignSeriesStaff(seriesId, staffId, warningsAcknowledged = false) {
  return request(`/api/v1/admin/attendance/series/${seriesId}/staff`, {
    method: 'PUT',
    ...jsonBody({ staffId, warningsAcknowledged }),
  })
}

// 정기 수업 한 건 (EMP-FR-026 묶음 수정 초기값) → ClassSeriesResponse
export function getClassSeries(seriesId) {
  return request(`/api/v1/admin/attendance/series/${seriesId}`)
}

// 묶음 수정으로 바뀔 회차 수 { lastDate, staffId, staffName, staffChanged, createCount, deleteCount, staffChangeCount, skippedCount }
// staffId가 null이면 미정으로 바꾼다
export function getSeriesEditPreview(seriesId, { lastDate, staffId }) {
  return request(`/api/v1/admin/attendance/series/${seriesId}/edit-preview?${query({ lastDate, staffId })}`)
}

// 묶음 수정 { lastDate, staffId } → 미리보기와 같은 모양으로 실제 바뀐 회차 수
export function updateClassSeries(seriesId, body) {
  return request(`/api/v1/admin/attendance/series/${seriesId}`, { method: 'PUT', ...jsonBody(body) })
}

// 기관 위치 (EMP-FR-012). 항목은 { id, name, address, latitude, longitude, classSessionCount }
export function getInstitutions() {
  return request('/api/v1/admin/institutions')
}

// { name, address, latitude, longitude }
export function createInstitution(body) {
  return request('/api/v1/admin/institutions', { method: 'POST', ...jsonBody(body) })
}

export function updateInstitution(institutionId, body) {
  return request(`/api/v1/admin/institutions/${institutionId}`, { method: 'PUT', ...jsonBody(body) })
}

// 기관을 지우면 함께 지워질 수 { classSessionCount, classRecordCount, workDayCount, noteCount, imageCount }
export function getInstitutionDeletePreview(institutionId) {
  return request(`/api/v1/admin/institutions/${institutionId}/delete-preview`)
}

// 기관과 그 기관의 수업·수업 기록·사진을 함께 지운다
export function deleteInstitution(institutionId) {
  return request(`/api/v1/admin/institutions/${institutionId}`, { method: 'DELETE' })
}

// 근무 캘린더 (EMP-FR-017). 기간(최대 31일) 안 수업 있는 직원별 하루 상태·수업 수와 기간 합계 → WorkCalendarResponse
// { from, to, staffs: [{ staffId, staffName, days: [{ date, status, legacy, classCount, firstClassTime, start, end,
// institutionNames }], summary: { assignedClasses, completedClasses, pendingChecks, rejectedChecks } }] }
export function getWorkCalendar({ from, to, staffId }) {
  return request(`/api/v1/admin/attendance/calendar?${query({ from, to, staffId })}`)
}

// 후기 작성 코드 (FR-029) ---------------------------------------------------------
// 항목은 ReviewCodeResponse { id, code, kind, maxUses, usedCount, expiresOn, memo, status, revokedAt, createdAt }

// active: true(사용 가능만) | false(끝난 코드만) | undefined(전체). 최근 발급 순
export function getReviewCodes({ active, page = 0, size = 20 } = {}) {
  return request(`/api/v1/admin/review-codes?${query({ active, page, size })}`)
}

// { kind: 'SINGLE' | 'BUNDLE', maxUses?(묶음만), expiresOn: 'YYYY-MM-DD', memo?(묶음만) }
export function createReviewCode(body) {
  return request('/api/v1/admin/review-codes', { method: 'POST', ...jsonBody(body) })
}

export function revokeReviewCode(reviewCodeId) {
  return request(`/api/v1/admin/review-codes/${reviewCodeId}/revoke`, { method: 'POST' })
}

// 1:1 수업 수업비 관리 (EMP-FR-028) --------------------------------------------------
// 항목은 PrivateLessonResponse { id, childName, staffId, staffName, daysOfWeek, startTime, endTime, startDate,
// monthlyFee, parentRequest, instructorNote, cycleNumber, lessonCount, paymentNeeded, materialRentalUsed, makeupUsed,
// monthsKept, lastPaidAt, ended }

// 진행 중인 수업. 입금 문자 필요한 수업이 위로
export function getPrivateLessons() {
  return request('/api/v1/admin/private-lessons')
}

// { childName, staffId, daysOfWeek: ['TUESDAY', ...], startTime, endTime, startDate, monthlyFee }
export function createPrivateLesson(body) {
  return request('/api/v1/admin/private-lessons', { method: 'POST', ...jsonBody(body) })
}

export function updatePrivateLesson(lessonId, body) {
  return request(`/api/v1/admin/private-lessons/${lessonId}`, { method: 'PUT', ...jsonBody(body) })
}

// { parentRequest, instructorNote, materialRentalUsed, makeupUsed }
export function changePrivateLessonDetails(lessonId, body) {
  return request(`/api/v1/admin/private-lessons/${lessonId}/details`, { method: 'PUT', ...jsonBody(body) })
}

// 체크 칸을 눌러 고친 이번 주기 진행 회차
export function correctPrivateLessonCount(lessonId, count) {
  return request(`/api/v1/admin/private-lessons/${lessonId}/lesson-count`, { method: 'PUT', ...jsonBody({ count }) })
}

// 입금 문자 완료
export function completePrivateLessonPayment(lessonId) {
  return request(`/api/v1/admin/private-lessons/${lessonId}/payments`, { method: 'POST' })
}

// 완전히 지운다
export function deletePrivateLesson(lessonId) {
  return request(`/api/v1/admin/private-lessons/${lessonId}`, { method: 'DELETE' })
}

export function endPrivateLesson(lessonId) {
  return request(`/api/v1/admin/private-lessons/${lessonId}/end`, { method: 'POST' })
}

// 관리자 대시보드 (EMP-SCR-011) ------------------------------------------------------

// 할 일 목록 (EMP-FR-029): { payments: PrivateLessonResponse[], pendingDays: AdminWorkDayResponse[],
// consultations: ConsultationSummaryResponse[] }. 원래 일이 처리되면 빠진다
export function getDashboardTodos() {
  return request('/api/v1/admin/dashboard/todos')
}

// 이번 주 현황 (EMP-FR-030): { weekStart, today, members, likes, reviews: { total, weekTotal, daily[7] },
// visitors: { total, previousTotal, daily[7] } | null }
export function getDashboardStats() {
  return request('/api/v1/admin/dashboard/stats')
}
