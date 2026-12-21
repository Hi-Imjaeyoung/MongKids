// 근태 관리자 화면(EMP-SCR-006) 날짜 계산. 날짜는 서버와 같은 'YYYY-MM-DD' 문자열로 다룬다
import { workCalendarAdmin } from '../../data/attendanceAdminContent'


// Date → '2026-10-30' (브라우저 현지 날짜)
export function toIsoDate(date) {
  const month = String(date.getMonth() + 1).padStart(2, '0')
  const day = String(date.getDate()).padStart(2, '0')
  return `${date.getFullYear()}-${month}-${day}`
}

export function parseIsoDate(isoDate) {
  const [year, month, day] = isoDate.split('-').map(Number)
  return new Date(year, month - 1, day)
}

export function addDays(isoDate, days) {
  const date = parseIsoDate(isoDate)
  date.setDate(date.getDate() + days)
  return toIsoDate(date)
}

// 반복 등록할 수 있는 마지막 날: 첫날부터 2년 (서버 ClassSessionService.MAX_REPEAT_MONTHS와 같은 값, EMP-FR-024).
// 2월 29일은 2년 뒤에 없으므로 서버처럼 2월 28일로 맞춘다
const MAX_REPEAT_YEARS = 2

export function maxRepeatDate(first) {
  const date = parseIsoDate(first)
  const month = date.getMonth()
  date.setFullYear(date.getFullYear() + MAX_REPEAT_YEARS)
  if (date.getMonth() !== month) date.setDate(0)
  return toIsoDate(date)
}

// first~last(포함) 가운데 요일 번호(일=0)가 dayIndexes에 든 날짜. 서버의 반복 등록과 같은 규칙이라 2년을 넘으면 없다
export function repeatDates(first, last, dayIndexes) {
  if (!first || !last || first > last || last > maxRepeatDate(first)) return []
  const dates = []
  for (let date = first; date <= last; date = addDays(date, 1)) {
    if (dayIndexes.includes(parseIsoDate(date).getDay())) dates.push(date)
  }
  return dates
}

// 하루 항목(AdminWorkDayResponse)의 키: 직원·날짜
export function dayKey(item) {
  return `${item.staffId}-${item.day.date}`
}

// 하루 시작·종료를 직접 등록할 수 있는지 (EMP-FR-020): 기록이 없거나 반려.
// 종료는 하루 시작이 확정·승인 대기여야 한다. 하루 단위 적용 전 날짜(legacyClasses)는 등록하지 않는다
export function canRegisterDay(day, type) {
  if (day.legacyClasses.length > 0) return false
  const check = day[type]
  const open = !check || check.status === 'REJECTED'
  if (type === 'end') return open && day.start != null && day.start.status !== 'REJECTED'
  return open
}

// 고치거나 지울 수 있는 수업: 수업 단위 시작·종료 기록이 없음.
// 하루 시작 기록이 있는 날(EMP-FR-020)과 시작 시도 로그는 서버가 다시 확인한다
export function isEditableSession(classSession) {
  return !classSession.start && !classSession.end
}

// "10:00:00" → "10:00"
export function toTimeInput(time) {
  return time?.slice(0, 5) ?? ''
}

// 근무 캘린더(EMP-FR-017)는 월요일부터 7일. 그 주 월요일
export function startOfWeek(isoDate) {
  const offset = (parseIsoDate(isoDate).getDay() + 6) % 7
  return addDays(isoDate, -offset)
}

export function startOfMonth(isoDate) {
  return `${isoDate.slice(0, 7)}-01`
}

export function endOfMonth(isoDate) {
  const date = parseIsoDate(startOfMonth(isoDate))
  date.setMonth(date.getMonth() + 1, 0)
  return toIsoDate(date)
}

// 그 달 1일에서 months달 옮긴 달의 1일
export function addMonths(isoDate, months) {
  const date = parseIsoDate(startOfMonth(isoDate))
  date.setMonth(date.getMonth() + months)
  return toIsoDate(date)
}

// 근무 캘린더 칸의 상태 표시 { label, short, tone }. 하루 단위 적용 전 날짜는 `이전 방식`, 앞으로 날짜의 시작 전은 `예정`
export function calendarStatus(day, today) {
  if (day.legacy) return workCalendarAdmin.legacy
  if (day.status === 'NOT_STARTED' && day.date > today) return workCalendarAdmin.scheduled
  return workCalendarAdmin.statuses[day.status]
}

// 직원별 주간 시간표(EMP-SCR-008)의 직원 색. 칸은 반투명으로 칠하고 테두리는 진하게 둔다
const STAFF_COLORS = ['#3a6fd8', '#e0782f', '#2e9d6a', '#b0438f', '#8a6d1f', '#5b3a99', '#d1453b', '#1f8fa6']

export const staffColor = (index) => STAFF_COLORS[index % STAFF_COLORS.length]
