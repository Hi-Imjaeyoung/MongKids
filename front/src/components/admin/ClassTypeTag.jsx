import { classTypeOf, classTypes, workCalendarAdmin } from '../../data/attendanceAdminContent'
import AdminBadge from './AdminBadge'

// 수업 유형 태그 (EMP-FR-004). 정기 수업은 태그 없이 showRegular면 글자로, 아니면 아무것도 그리지 않는다.
// short면 짧은 이름(행사·보강·시연), 아니면 전체 이름
export function ClassTypeTag({ classType, short = false, showRegular = false }) {
  const type = classTypeOf(classType)
  if (!type.tone) return showRegular ? type.label : null
  return (
    <AdminBadge tone={type.tone} shape="tag">
      {short ? type.tag : type.label}
    </AdminBadge>
  )
}

// 근무 캘린더 칸의 유형별 수 태그 (EMP-FR-017). typeCounts: { REGULAR: n, EVENT: n, ... }. 정기 수업은 빼고 0개도 뺀다.
// 이전 응답(typeCounts 없음)은 eventCount로 행사만 보여 준다
export function ClassTypeCounts({ day }) {
  const counts = day.typeCounts ?? { EVENT: day.eventCount ?? 0 }
  const items = classTypes.filter((type) => type.tone && counts[type.id] > 0)
  if (items.length === 0) return null
  return items.map((type) => (
    <AdminBadge key={type.id} tone={type.tone} shape="tag">
      {workCalendarAdmin.typeCount(type.tag, counts[type.id])}
    </AdminBadge>
  ))
}
