import { daysOfWeek, privateLessonAdmin } from '../../data/attendanceAdminContent'
import { toTimeInput } from './attendanceAdminFormat'

// 한 주기 수업 수 (EMP-FR-028)
export const LESSONS_PER_CYCLE = 4

// "화·목 10:30–11:30"
export function scheduleLabel(lesson) {
  const days = daysOfWeek
    .filter((day) => lesson.daysOfWeek.includes(day.id))
    .map((day) => day.label)
    .join('·')
  return privateLessonAdmin.schedule(days, toTimeInput(lesson.startTime), toTimeInput(lesson.endTime))
}

// 4회를 넘긴 수
export const overCount = (lesson) => Math.max(0, lesson.lessonCount - LESSONS_PER_CYCLE)

// 체크 칸을 눌렀을 때 새 회차: 체크된 칸은 그 칸부터 지우고, 빈 칸은 그 칸까지 채운다
export function countAfterTick(count, index) {
  return index <= count ? index - 1 : index
}

// "2026-12-16T10:00:00" → "12/16"
export function monthDayLabel(dateTime) {
  const [, month, day] = dateTime.slice(0, 10).split('-').map(Number)
  return `${month}/${day}`
}
