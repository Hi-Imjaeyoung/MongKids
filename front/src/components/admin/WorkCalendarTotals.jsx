import { workCalendarAdmin } from '../../data/attendanceAdminContent'
import './ClassSessionTable.css'
import './WorkCalendarTotals.css'

// 유형별 수. 이전 응답(typeCounts 없음)은 행사 수로 정기 = 할당 - 행사
// 직원별 합계에 나누어 보여 줄 유형. 교구 대여는 직원이 없어 빠진다
const TYPE_COLUMNS = ['REGULAR', 'EVENT', 'MAKEUP', 'DEMO']

const typeCount = (summary, type) =>
  summary.typeCounts
    ? (summary.typeCounts[type] ?? 0)
    : { REGULAR: summary.assignedClasses - summary.eventClasses, EVENT: summary.eventClasses }[type] ?? 0

// 월간 직원별 합계 표 (EMP-FR-017): 할당(정기 / 행사·특별활동 / 보강 / 수업 시연)·수업 종료 수업 수, 승인 대기·반려 건수. staffs: WorkCalendarResponse.staffs
function WorkCalendarTotals({ title, staffs }) {
  const { totalsColumns: columns } = workCalendarAdmin
  return (
    <>
      <h2 className="work-calendar-totals__title">{title}</h2>
      <div
        className="class-session-table work-calendar-totals"
        role="region"
        aria-label={workCalendarAdmin.totalsLabel}
        tabIndex={0}
      >
        <table>
          <thead>
            <tr>
              <th scope="col">{columns.staff}</th>
              <th scope="col" className="work-calendar-totals__num">
                {columns.assigned}
              </th>
              <th scope="col" className="work-calendar-totals__num">
                {columns.regular}
              </th>
              <th scope="col" className="work-calendar-totals__num">
                {columns.events}
              </th>
              <th scope="col" className="work-calendar-totals__num">
                {columns.makeups}
              </th>
              <th scope="col" className="work-calendar-totals__num">
                {columns.demos}
              </th>
              <th scope="col" className="work-calendar-totals__num">
                {columns.completed}
              </th>
              <th scope="col" className="work-calendar-totals__num">
                {columns.pending}
              </th>
              <th scope="col" className="work-calendar-totals__num">
                {columns.rejected}
              </th>
            </tr>
          </thead>
          <tbody>
            {staffs.map(({ staffId, staffName, summary }) => (
              <tr key={staffId}>
                <th scope="row" className="work-calendar-totals__staff">
                  {staffName}
                </th>
                <td className="work-calendar-totals__num">{workCalendarAdmin.classes(summary.assignedClasses)}</td>
                {TYPE_COLUMNS.map((type) => (
                  <td key={type} className="work-calendar-totals__num">
                    {workCalendarAdmin.classes(typeCount(summary, type))}
                  </td>
                ))}
                <td className="work-calendar-totals__num">{workCalendarAdmin.classes(summary.completedClasses)}</td>
                <td className="work-calendar-totals__num">{workCalendarAdmin.cases(summary.pendingChecks)}</td>
                <td className="work-calendar-totals__num">{workCalendarAdmin.cases(summary.rejectedChecks)}</td>
              </tr>
            ))}
          </tbody>
        </table>
      </div>
    </>
  )
}

export default WorkCalendarTotals
