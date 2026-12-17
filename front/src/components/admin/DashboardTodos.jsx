import { consultationTypes, dashboardAdmin } from '../../data/adminContent'
import { classStartAdmin, privateLessonAdmin, shortDateLabel } from '../../data/attendanceAdminContent'
import AdminBadge from './AdminBadge'
import { monthDayLabel, overCount, scheduleLabel } from './privateLessonFormat'
import './DashboardTodos.css'

const text = dashboardAdmin.todos

function Chevron() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2.4" strokeLinecap="round" aria-hidden="true">
      <path d="M9 5l7 7-7 7" />
    </svg>
  )
}

// 할 일 한 종류: 제목·건수와 줄 목록. 줄이 2건을 넘으면 칸 안에서 스크롤한다(사용자 결정 2026-12-17)
function TodoGroup({ title, rule, count, children }) {
  return (
    <div className="dashboard-todos__group">
      <p className="dashboard-todos__group-head">
        {title}
        <span className="dashboard-todos__group-count">{text.count(count)}</span>
        {rule && <span className="dashboard-todos__group-rule">{rule}</span>}
      </p>
      {/* 스크롤 영역은 키보드로도 내릴 수 있게 포커스를 받는다 */}
      <ul className="dashboard-todos__rows" tabIndex={0} aria-label={text.scrollLabel(title)}>
        {children}
      </ul>
    </div>
  )
}

const pendingTypes = (day) => ['start', 'end'].filter((type) => day[type]?.status === 'PENDING')

// 대시보드 할 일 목록 (EMP-FR-029). todos: DashboardTodoResponse.
// 입금 문자는 줄 안 "완료"로 onPay(lesson), 승인 대기 하루는 onOpenDay({ staffId, date }), 새 상담은 onOpenConsultations()
function DashboardTodos({ todos, onPay, onOpenDay, onOpenConsultations }) {
  const { payments, pendingDays, consultations } = todos
  if (payments.length + pendingDays.length + consultations.length === 0) {
    return <p className="dashboard-todos__empty">{text.empty}</p>
  }
  return (
    <div className="dashboard-todos">
      {payments.length > 0 && (
        <TodoGroup title={text.payments.title} rule={text.payments.rule} count={payments.length}>
          {payments.map((lesson) => {
            const over = overCount(lesson)
            return (
              <li key={lesson.id} className="dashboard-todos__row">
                <span className="dashboard-todos__main">
                  <strong>{text.payments.name(lesson.childName, lesson.cycleNumber)}</strong>
                  <span className="dashboard-todos__sub">
                    {text.payments.sub(lesson.staffName, scheduleLabel(lesson), lesson.lessonCount)}
                  </span>
                </span>
                <button
                  type="button"
                  className={`dashboard-todos__pay ${over > 0 ? 'dashboard-todos__pay--late' : ''}`}
                  onClick={() => onPay(lesson)}
                >
                  {/* 4회를 넘기면 빨간 "완료 · N회 지남" (1:1 수업관리와 같음) */}
                  {over > 0 ? privateLessonAdmin.payLate(over) : privateLessonAdmin.pay}
                </button>
              </li>
            )
          })}
        </TodoGroup>
      )}
      {pendingDays.length > 0 && (
        <TodoGroup title={text.pendingDays.title} count={pendingDays.length}>
          {pendingDays.map(({ staffId, staffName, day }) => {
            const types = pendingTypes(day)
            return (
              <li key={`${staffId}-${day.date}`}>
                <button
                  type="button"
                  className="dashboard-todos__row dashboard-todos__row--link"
                  onClick={() => onOpenDay({ staffId, date: day.date })}
                >
                  <span className="dashboard-todos__main">
                    <strong>
                      {types.map((type) => (
                        <AdminBadge key={type} tone="yellow" shape="tag">
                          {classStartAdmin.pendingParts[type]}
                        </AdminBadge>
                      ))}
                      {text.pendingDays.name(staffName, shortDateLabel(day.date))}
                    </strong>
                    <span className="dashboard-todos__sub">
                      {classStartAdmin.pendingOf(types.map((type) => classStartAdmin.pendingParts[type]))}
                    </span>
                  </span>
                  <span className="dashboard-todos__go">
                    {text.pendingDays.go}
                    <Chevron />
                  </span>
                </button>
              </li>
            )
          })}
        </TodoGroup>
      )}
      {consultations.length > 0 && (
        <TodoGroup title={text.consultations.title} count={consultations.length}>
          {consultations.map((consultation) => {
            const type = consultationTypes.find((item) => item.id === consultation.type)
            return (
              <li key={consultation.id}>
                <button
                  type="button"
                  className="dashboard-todos__row dashboard-todos__row--link"
                  onClick={onOpenConsultations}
                >
                  <span className="dashboard-todos__main">
                    <strong>
                      {type && (
                        <AdminBadge tone={type.tone} shape="tag">
                          {type.label}
                        </AdminBadge>
                      )}
                      {consultation.title}
                    </strong>
                    <span className="dashboard-todos__sub">
                      {text.consultations.sub(type?.label ?? '', monthDayLabel(consultation.createdAt))}
                    </span>
                  </span>
                  <span className="dashboard-todos__go">
                    {text.consultations.go}
                    <Chevron />
                  </span>
                </button>
              </li>
            )
          })}
        </TodoGroup>
      )}
    </div>
  )
}

export default DashboardTodos
