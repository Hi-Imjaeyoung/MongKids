import { useCallback, useState } from 'react'
import { completePrivateLessonPayment, getDashboardStats, getDashboardTodos, getWorkCalendar } from '../../api/admin'
import AdminModal from '../../components/admin/AdminModal'
import AdminNotice from '../../components/admin/AdminNotice'
import DashboardStats from '../../components/admin/DashboardStats'
import DashboardTodos from '../../components/admin/DashboardTodos'
import DayDetailModal from '../../components/admin/DayDetailModal'
import PrivateLessonDoneConfirm from '../../components/admin/PrivateLessonDoneConfirm'
import WorkTimetable from '../../components/admin/WorkTimetable'
import { addDays, staffColor, startOfWeek, toIsoDate } from '../../components/admin/attendanceAdminFormat'
import { adminPage, dashboardAdmin } from '../../data/adminContent'
import { privateLessonAdmin, shortDateLabel, workCalendarAdmin } from '../../data/attendanceAdminContent'
import useAdminQuery from '../useAdminQuery'
import useAttendanceOptions from './useAttendanceOptions'
import '../../components/admin/AdminForm.css'
import '../../components/admin/WorkCalendarNav.css'
import './DashboardTab.css'

const NO_PARAMS = {}

function Chevron({ direction }) {
  return (
    <svg width="18" height="18" viewBox="0 0 24 24" fill="none" stroke="currentColor" strokeWidth="2" strokeLinecap="round" aria-hidden="true">
      <path d={direction === 'prev' ? 'M15 5l-7 7 7 7' : 'M9 5l7 7-7 7'} />
    </svg>
  )
}

// 불러오는 중·오류를 카드 안에 보여 주고, 데이터가 오면 children(data)
function QueryCard({ query, children }) {
  if (query.error && !query.loading) return <AdminNotice inline error message={query.error.message} />
  if (!query.data) return <AdminNotice inline message={adminPage.loading} />
  return children(query.data)
}

// 관리자 대시보드 (EMP-SCR-011, #159). /admin 첫 화면.
// 위: 할 일(EMP-FR-029, 종류마다 2건 넘으면 칸 안 스크롤) · 이번 주 현황(EMP-FR-030). 두 카드는 같은 높이로 끝을 맞춘다.
// 아래: 이번 주 전 직원 시간표(직원별 시간표 EMP-SCR-008 격자 재사용, 주 이동, 수업을 누르면 하루 근무 상세).
// 수업이 많이 겹치면 시간표가 길어지므로 맨 아래에 둔다(사용자 결정 2026-12-17)
// 입금 문자는 확인 창을 거쳐 그 자리에서 완료, 승인 대기는 하루 근무 상세 모달, 새 상담은 상담 신청 메뉴로 간다
function DashboardTab({ onNavigate }) {
  const text = dashboardAdmin
  const today = toIsoDate(new Date())
  const { staffs } = useAttendanceOptions()
  const [weekStart, setWeekStart] = useState(() => startOfWeek(today))
  const dates = Array.from({ length: 7 }, (_, index) => addDays(weekStart, index))
  const calendar = useAdminQuery(getWorkCalendar, { from: weekStart, to: dates[6], staffId: null })
  const todos = useAdminQuery(getDashboardTodos, NO_PARAMS)
  const stats = useAdminQuery(getDashboardStats, NO_PARAMS)

  const [hiddenIds, setHiddenIds] = useState(() => new Set())
  const toggleStaff = (id) =>
    setHiddenIds((current) => {
      const next = new Set(current)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })
  // 색은 근무 캘린더와 같이 직원 목록 순서로 정한다
  const colorOf = (id) => {
    const index = staffs.findIndex((staff) => staff.id === id)
    return staffColor(index === -1 ? id : index)
  }

  // opened: 하루 근무 상세를 연 { staffId, date }. paying: 입금 완료 확인 중인 1:1 수업
  const [opened, setOpened] = useState(null)
  const [paying, setPaying] = useState(null)
  const [busy, setBusy] = useState(false)
  const closeDetail = useCallback(() => setOpened(null), [setOpened])
  const closePay = useCallback(() => setPaying(null), [setPaying])
  const reloadAfterDay = () => {
    todos.reload()
    calendar.reload()
  }

  const pay = async () => {
    setBusy(true)
    try {
      await completePrivateLessonPayment(paying.id)
      setPaying(null)
      todos.reload()
    } catch (error) {
      window.alert(error.message)
    } finally {
      setBusy(false)
    }
  }

  const todoCount = todos.data
    ? todos.data.payments.length + todos.data.pendingDays.length + todos.data.consultations.length
    : 0

  return (
    <section className="dashboard" aria-labelledby="dashboard-title">
      <h1 id="dashboard-title" className="dashboard__title">
        {text.title}
      </h1>

      <div className="dashboard__summary">
        <section className="dashboard__card dashboard__card--fixed dashboard__todos" aria-labelledby="dashboard-todos">
          <div className="dashboard__card-head">
            <h2 id="dashboard-todos" className="dashboard__card-title">
              {text.todos.title}
              {todoCount > 0 && (
                <span className="dashboard__count" aria-label={text.todos.countLabel(todoCount)}>
                  {todoCount}
                </span>
              )}
            </h2>
            <span className="dashboard__hint">{text.todos.hint}</span>
          </div>
          <QueryCard query={todos}>
            {(data) => (
              <DashboardTodos
                todos={data}
                onPay={setPaying}
                onOpenDay={setOpened}
                onOpenConsultations={() => onNavigate('consultations')}
              />
            )}
          </QueryCard>
        </section>

        <section className="dashboard__card dashboard__card--fixed dashboard__stats" aria-labelledby="dashboard-stats">
          <div className="dashboard__card-head">
            <h2 id="dashboard-stats" className="dashboard__card-title">
              {text.stats.title}
            </h2>
            {stats.data && <span className="dashboard__hint">{text.stats.period(shortDateLabel(stats.data.weekStart))}</span>}
          </div>
          <QueryCard query={stats}>{(data) => <DashboardStats stats={data} />}</QueryCard>
        </section>
      </div>

      <section className="dashboard__card" aria-labelledby="dashboard-timetable">
        <div className="dashboard__card-head">
          <h2 id="dashboard-timetable" className="dashboard__card-title">
            {text.timetable.title}
          </h2>
          <div className="work-calendar-nav__period">
            <button
              type="button"
              className="work-calendar-nav__icon"
              aria-label={workCalendarAdmin.prev.timetable}
              onClick={() => setWeekStart(addDays(weekStart, -7))}
            >
              <Chevron direction="prev" />
            </button>
            <span className="work-calendar-nav__label" aria-live="polite">
              {workCalendarAdmin.weekRange(dates[0], dates[6])}
            </span>
            <button
              type="button"
              className="work-calendar-nav__icon"
              aria-label={workCalendarAdmin.next.timetable}
              onClick={() => setWeekStart(addDays(weekStart, 7))}
            >
              <Chevron direction="next" />
            </button>
            <button
              type="button"
              className="admin-form__button admin-form__button--ghost"
              onClick={() => setWeekStart(startOfWeek(today))}
            >
              {workCalendarAdmin.current.timetable}
            </button>
            <button type="button" className="dashboard__more" onClick={() => onNavigate('work-calendar')}>
              {text.timetable.more}
            </button>
          </div>
        </div>
        <QueryCard query={calendar}>
          {(data) =>
            data.staffs.length === 0 ? (
              <AdminNotice inline message={workCalendarAdmin.empty} />
            ) : (
              <WorkTimetable
                dates={dates}
                staffs={data.staffs}
                colorOf={colorOf}
                hiddenIds={hiddenIds}
                today={today}
                onToggle={toggleStaff}
                onSelect={(staffId, date) => setOpened({ staffId, date })}
              />
            )
          }
        </QueryCard>
      </section>

      {opened && (
        <DayDetailModal
          key={`${opened.staffId}-${opened.date}`}
          opened={opened}
          onClose={closeDetail}
          onChanged={reloadAfterDay}
        />
      )}
      {paying && (
        <AdminModal label={privateLessonAdmin.done.title(paying.childName)} closeLabel={privateLessonAdmin.close} onClose={closePay}>
          <PrivateLessonDoneConfirm lesson={paying} busy={busy} onConfirm={pay} onCancel={closePay} />
        </AdminModal>
      )}
    </section>
  )
}

export default DashboardTab
