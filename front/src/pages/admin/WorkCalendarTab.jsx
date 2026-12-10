import { useCallback, useState } from 'react'
import {
  approveDay,
  assignClassSessionsStaff,
  getAdminDays,
  getClassRecords,
  getWorkCalendar,
  registerDay,
  rejectDay,
} from '../../api/admin'
import AdminModal from '../../components/admin/AdminModal'
import AdminNotice from '../../components/admin/AdminNotice'
import AdminQueryBody from '../../components/admin/AdminQueryBody'
import AdminSection from '../../components/admin/AdminSection'
import DayDetail from '../../components/admin/DayDetail'
import DirectStartDialog from '../../components/admin/DirectStartDialog'
import UnassignedDayList from '../../components/admin/UnassignedDayList'
import WorkCalendarFootnotes from '../../components/admin/WorkCalendarFootnotes'
import WorkCalendarLegend from '../../components/admin/WorkCalendarLegend'
import WorkCalendarNav from '../../components/admin/WorkCalendarNav'
import WorkCalendarTotals from '../../components/admin/WorkCalendarTotals'
import WorkMonthCalendar from '../../components/admin/WorkMonthCalendar'
import WorkTimetable from '../../components/admin/WorkTimetable'
import WorkWeekTable from '../../components/admin/WorkWeekTable'
import {
  addDays,
  addMonths,
  endOfMonth,
  startOfMonth,
  staffColor,
  startOfWeek,
  toIsoDate,
} from '../../components/admin/attendanceAdminFormat'
import { formatRoute } from '../../components/attendance/attendanceFormat'
import { adminPage } from '../../data/adminContent'
import { dayRecordAdmin, longDateLabel, workCalendarAdmin } from '../../data/attendanceAdminContent'
import useAdminQuery from '../useAdminQuery'
import useAttendanceOptions from './useAttendanceOptions'

function weekDates(weekStart) {
  return Array.from({ length: 7 }, (_, index) => addDays(weekStart, index))
}

// 그 달이 든 주(월~일)를 모두. 앞뒤 달 날짜도 칸은 채운다
function monthWeeks(month) {
  const last = endOfMonth(month)
  const weeks = []
  for (let weekStart = startOfWeek(month); weekStart <= last; weekStart = addDays(weekStart, 7)) {
    weeks.push(weekDates(weekStart))
  }
  return weeks
}

// 직원별 시간표 본문 (EMP-SCR-008): 불러오는 중·오류, 수업 없음, 시간 격자
function TimetableBody({ query, ...props }) {
  if (query.error && !query.loading) return <AdminNotice inline error message={query.error.message} />
  if (!query.data || query.loading) return <AdminNotice inline message={adminPage.loading} />
  if (query.data.staffs.length === 0) return <AdminNotice inline message={workCalendarAdmin.empty} />
  return <WorkTimetable staffs={query.data.staffs} {...props} />
}

// 근무 캘린더 (EMP-SCR-006 ③⑤, EMP-FR-017). 주간 표(직원 × 7일)와 월간 달력·직원별 합계. 근무 시간은 계산하지 않는다.
// 주간 칸을 누르면 하루 근무 상세(④) 모달에서 승인·반려·직접 등록하고, 월간 날짜를 누르면 그 주 주간 보기로 간다.
// "직원별 시간표"(EMP-SCR-008)는 그 주 모든 직원 수업을 요일 × 시간 격자에 직원별 색으로 겹쳐 보여 주고,
// 체크를 끈 직원은 빼며, 수업을 누르면 하루 근무 상세를 연다 (사용자 결정 2026-12-10)
function WorkCalendarTab() {
  const today = toIsoDate(new Date())
  const { staffs } = useAttendanceOptions()
  const [view, setView] = useState('week')
  // anchor: 보고 있는 기간 안의 아무 날짜
  const [anchor, setAnchor] = useState(today)
  const [staffId, setStaffId] = useState(null)
  const weekStart = startOfWeek(anchor)
  const month = startOfMonth(anchor)
  const weekly = view !== 'month'
  const period = weekly ? { from: weekStart, to: addDays(weekStart, 6) } : { from: month, to: endOfMonth(month) }
  // 직원별 시간표는 직원 필터 없이 모든 직원을 불러와 체크로 거른다
  const timetable = view === 'timetable'
  const calendar = useAdminQuery(getWorkCalendar, { ...period, staffId: timetable ? null : staffId })
  // 체크를 끈 직원 (주를 옮겨도 유지). 색은 직원 목록 순서로 정해 주가 바뀌어도 같은 색
  const [hiddenIds, setHiddenIds] = useState(() => new Set())
  const toggleStaff = (id) =>
    setHiddenIds((current) => {
      const next = new Set(current)
      if (next.has(id)) next.delete(id)
      else next.add(id)
      return next
    })
  const colorOf = (id) => {
    const index = staffs.findIndex((staff) => staff.id === id)
    return staffColor(index === -1 ? id : index)
  }

  // opened: 상세를 연 칸 { staffId, date }. registering: 직접 등록할 'start' | 'end'
  const [opened, setOpened] = useState(null)
  const detail = useAdminQuery(getAdminDays, opened ? { from: opened.date, to: opened.date, staffId: opened.staffId } : null)
  const selected = detail.loading ? null : detail.data?.[0]
  const [registering, setRegistering] = useState(null)
  const [busy, setBusy] = useState(false)
  const closeDetail = useCallback(() => setOpened(null), [setOpened])
  const closeRegister = useCallback(() => setRegistering(null), [setRegistering])

  // 직원 미정 수업 (EMP-FR-021): 미정 칸을 누른 날짜와 그날 미정 수업
  const [unassignedDate, setUnassignedDate] = useState(null)
  const unassignedClasses = useAdminQuery(
    getClassRecords,
    unassignedDate ? { from: unassignedDate, to: unassignedDate, unassigned: true } : null,
  )
  const [assigningId, setAssigningId] = useState(null)
  const closeUnassigned = useCallback(() => setUnassignedDate(null), [setUnassignedDate])
  const assignOne = async (classSessionId, assigneeId) => {
    setAssigningId(classSessionId)
    try {
      await assignClassSessionsStaff([classSessionId], assigneeId)
      unassignedClasses.setData((current) => current.filter((row) => row.classSession.id !== classSessionId))
      calendar.reload()
    } catch (error) {
      window.alert(error.message)
    } finally {
      setAssigningId(null)
    }
  }
  const unassignedDays = calendar.data?.unassigned ?? []
  // 교구 대여 (EMP-FR-004·017): 직원이 없어 날짜 칸에만 센다
  const rentalDays = calendar.data?.rentals ?? []
  // 직원 줄이나 미정·교구 대여 줄이 하나라도 있으면 표를 그린다
  const hasRows = Boolean(
    calendar.data && (calendar.data.staffs.length > 0 || unassignedDays.length > 0 || rentalDays.length > 0),
  )
  const rows = hasRows ? calendar.data.staffs : []

  const move = (step) => {
    setAnchor(weekly ? addDays(weekStart, step * 7) : addMonths(month, step))
  }

  const changeView = (next) => {
    setView(next)
    // 이번 달을 보다가 주로 바꾸면 오늘이 든 주, 다른 달이면 그 달 첫 주
    if (next !== 'month' && view === 'month' && month === startOfMonth(today)) setAnchor(today)
  }

  const showWeek = (date) => {
    setView('week')
    setAnchor(date)
  }

  const process = async (task) => {
    setBusy(true)
    try {
      const updated = await task()
      detail.setData(() => [updated])
      setRegistering(null)
      calendar.reload()
    } catch (error) {
      window.alert(error.message)
    } finally {
      setBusy(false)
    }
  }

  const label = weekly ? workCalendarAdmin.weekRange(period.from, period.to) : workCalendarAdmin.monthLabel(month)

  return (
    <AdminSection
      title={workCalendarAdmin.title}
      description={workCalendarAdmin.descriptions[view]}
      toolbar={
        <WorkCalendarNav
          view={view}
          label={label}
          staffs={staffs}
          staffId={staffId}
          onViewChange={changeView}
          onMove={move}
          onCurrent={() => setAnchor(today)}
          onStaffChange={setStaffId}
        />
      }
    >
      <WorkCalendarLegend />
      {view === 'timetable' ? (
        <TimetableBody
          query={calendar}
          dates={weekDates(weekStart)}
          colorOf={colorOf}
          hiddenIds={hiddenIds}
          today={today}
          onToggle={toggleStaff}
          onSelect={(id, date) => setOpened({ staffId: id, date })}
        />
      ) : (
        <AdminQueryBody
          query={calendar}
          items={hasRows ? [rows] : []}
          empty={workCalendarAdmin.empty}
        >
          {() =>
            view === 'week' ? (
              <WorkWeekTable
                dates={weekDates(weekStart)}
                staffs={rows}
                unassigned={unassignedDays}
                rentals={rentalDays}
                today={today}
                onSelect={(id, date) => setOpened({ staffId: id, date })}
                onSelectUnassigned={setUnassignedDate}
              />
            ) : (
              <>
                <WorkMonthCalendar
                  weeks={monthWeeks(month)}
                  month={month}
                  staffs={rows}
                  unassigned={unassignedDays}
                  rentals={rentalDays}
                  today={today}
                  onSelectDate={showWeek}
                />
                <WorkCalendarTotals title={workCalendarAdmin.totalsTitle(month)} staffs={rows} />
              </>
            )
          }
        </AdminQueryBody>
      )}
      <WorkCalendarFootnotes notes={workCalendarAdmin.footnotes[view]} />
      {opened && !registering && (
        <AdminModal label={workCalendarAdmin.detailLabel} closeLabel={workCalendarAdmin.close} onClose={closeDetail}>
          {selected ? (
            <DayDetail
              key={`${opened.staffId}-${opened.date}-${selected.day.status}`}
              item={selected}
              busy={busy}
              onApprove={(type) => process(() => approveDay(selected.staffId, selected.day.date, type))}
              onReject={(type, reason) => process(() => rejectDay(selected.staffId, selected.day.date, type, reason))}
              onRegister={setRegistering}
            />
          ) : (
            <AdminNotice inline error={Boolean(detail.error)} message={detail.error?.message ?? adminPage.loading} />
          )}
        </AdminModal>
      )}
      {unassignedDate && (
        <AdminModal
          label={workCalendarAdmin.unassignedTitle(longDateLabel(unassignedDate))}
          closeLabel={workCalendarAdmin.close}
          onClose={closeUnassigned}
        >
          {unassignedClasses.data && !unassignedClasses.loading ? (
            <UnassignedDayList
              date={unassignedDate}
              items={unassignedClasses.data}
              staffs={staffs}
              busyId={assigningId}
              onAssign={assignOne}
            />
          ) : (
            <AdminNotice
              inline
              error={Boolean(unassignedClasses.error)}
              message={unassignedClasses.error?.message ?? adminPage.loading}
            />
          )}
        </AdminModal>
      )}
      {selected && registering && (
        <DirectStartDialog
          type={registering}
          item={selected}
          summary={dayRecordAdmin.route(formatRoute(selected.day), selected.day.classes.length)}
          busy={busy}
          onSubmit={(reason) => process(() => registerDay(selected.staffId, selected.day.date, registering, reason))}
          onClose={closeRegister}
        />
      )}
    </AdminSection>
  )
}

export default WorkCalendarTab
