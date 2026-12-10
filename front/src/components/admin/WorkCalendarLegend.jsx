import { classTypes, workCalendarAdmin } from '../../data/attendanceAdminContent'
import AdminBadge from './AdminBadge'
import './WorkDayBadge.css'
import './WorkCalendarLegend.css'

// 근무 캘린더 상태 색 범례와 수업 유형 태그 범례 (EMP-FR-017, 유형별 색 2026-12-07)
function WorkCalendarLegend() {
  return (
    <div className="work-calendar-legend__wrap">
      <ul className="work-calendar-legend" aria-label={workCalendarAdmin.legendLabel}>
        {workCalendarAdmin.legend.map((item) => (
          <li key={item.label} className={`work-day-badge work-day-badge--${item.tone}`}>
            {item.label}
          </li>
        ))}
      </ul>
      <ul className="work-calendar-legend" aria-label={workCalendarAdmin.typeLegendLabel}>
        {classTypes
          .filter((type) => type.tone)
          .map((type) => (
            <li key={type.id}>
              <AdminBadge tone={type.tone} shape="tag">
                {type.label}
              </AdminBadge>
            </li>
          ))}
      </ul>
    </div>
  )
}

export default WorkCalendarLegend
