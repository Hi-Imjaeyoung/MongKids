import { privateLessonAdmin } from '../../data/attendanceAdminContent'
import PrivateLessonTicks from './PrivateLessonTicks'
import PrivateLessonUsage from './PrivateLessonUsage'
import { monthDayLabel, overCount, scheduleLabel } from './privateLessonFormat'
import './PrivateLessonTable.css'

// 1:1 수업 목록 표 (EMP-SCR-010 12-17 초안 ①). 아이 칸을 누르면 정보 창, 체크 칸을 누르면 회차 보정,
// 입금 문자 칸의 "완료"는 입금 완료 확인 창을 연다. busyId: 회차를 고치는 중인 수업
function PrivateLessonTable({ lessons, busyId, onOpenInfo, onCorrectCount, onPay }) {
  const text = privateLessonAdmin
  const columns = text.columns
  return (
    <div className="lesson-table">
      <table aria-label={text.listLabel}>
        <thead>
          <tr>
            <th scope="col">{columns.child}</th>
            <th scope="col">{columns.staff}</th>
            <th scope="col">{columns.schedule}</th>
            <th scope="col">{columns.count}</th>
            <th scope="col" className="lesson-table__center">
              {columns.rental}
              <span className="lesson-table__sub">{columns.monthly}</span>
            </th>
            <th scope="col" className="lesson-table__center">
              {columns.makeup}
              <span className="lesson-table__sub">{columns.monthly}</span>
            </th>
            <th scope="col">{columns.payment}</th>
          </tr>
        </thead>
        <tbody>
          {lessons.map((lesson) => {
            const over = overCount(lesson)
            return (
              <tr key={lesson.id} className={lesson.paymentNeeded ? 'lesson-table__row--due' : ''}>
                <td className="lesson-table__link-cell">
                  <button
                    type="button"
                    className="lesson-table__link"
                    aria-label={text.openInfo(lesson.childName)}
                    onClick={() => onOpenInfo(lesson)}
                  >
                    <span className="lesson-table__name">{lesson.childName}</span>
                    <span className="lesson-table__sub">{text.cycle(lesson.cycleNumber)}</span>
                  </button>
                </td>
                <td>{lesson.staffName}</td>
                <td className="lesson-table__nowrap">{scheduleLabel(lesson)}</td>
                <td>
                  <PrivateLessonTicks
                    lesson={lesson}
                    disabled={busyId === lesson.id}
                    onChange={(count) => onCorrectCount(lesson, count)}
                  />
                </td>
                <td className="lesson-table__center">
                  <PrivateLessonUsage used={lesson.materialRentalUsed} />
                </td>
                <td className="lesson-table__center">
                  <PrivateLessonUsage used={lesson.makeupUsed} />
                </td>
                <td>
                  {lesson.paymentNeeded ? (
                    <button
                      type="button"
                      className={`lesson-table__pay ${over > 0 ? 'lesson-table__pay--late' : ''}`}
                      onClick={() => onPay(lesson)}
                    >
                      {over > 0 ? text.payLate(over) : text.pay}
                    </button>
                  ) : lesson.lastPaidAt ? (
                    <span className="lesson-table__paid">{text.paidOn(monthDayLabel(lesson.lastPaidAt))}</span>
                  ) : (
                    <span className="lesson-table__none">{text.none}</span>
                  )}
                </td>
              </tr>
            )
          })}
        </tbody>
      </table>
    </div>
  )
}

export default PrivateLessonTable
