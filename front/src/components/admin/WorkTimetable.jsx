import { classTypeOf, shortDateLabel, workCalendarAdmin } from '../../data/attendanceAdminContent'
import { formatTime } from '../attendance/attendanceFormat'
import './WorkTimetable.css'

// 한 시간 높이(px)와 기본 시간 범위(09~18시). 수업이 범위 밖에 있으면 그만큼 늘린다
const HOUR_HEIGHT = 56
const DEFAULT_RANGE = { from: 9, to: 18 }

const toMinutes = (time) => {
  const [hour, minute] = time.split(':').map(Number)
  return hour * 60 + minute
}

// 기본 09~18시에 그 주 수업이 모두 들어가도록 늘린 범위(정시 단위)
function hourRange(classes) {
  if (classes.length === 0) return DEFAULT_RANGE
  const from = Math.floor(Math.min(...classes.map((item) => toMinutes(item.startTime))) / 60)
  const to = Math.ceil(Math.max(...classes.map((item) => toMinutes(item.endTime))) / 60)
  return { from: Math.min(from, DEFAULT_RANGE.from), to: Math.max(to, DEFAULT_RANGE.to) }
}

// 시간이 겹치는 수업은 나란히 둔다: 앞에서부터 비어 있는 칸(lane)에 넣고, 겹치는 묶음의 칸 수로 폭을 나눈다
function layOut(entries) {
  const sorted = [...entries].sort((a, b) => a.start - b.start || a.end - b.end)
  const placed = []
  let group = []
  let groupEnd = -1
  const closeGroup = () => {
    const lanes = Math.max(...group.map((item) => item.lane)) + 1
    group.forEach((item) => placed.push({ ...item, lanes }))
    group = []
  }
  sorted.forEach((entry) => {
    if (group.length > 0 && entry.start >= groupEnd) closeGroup()
    const laneEnds = []
    group.forEach((item) => {
      laneEnds[item.lane] = Math.max(laneEnds[item.lane] ?? 0, item.end)
    })
    let lane = laneEnds.findIndex((laneEnd) => laneEnd <= entry.start)
    if (lane === -1) lane = laneEnds.length
    group.push({ ...entry, lane })
    groupEnd = Math.max(groupEnd, entry.end)
  })
  if (group.length > 0) closeGroup()
  return placed
}

// 직원별 주간 시간표 (EMP-SCR-008, EMP-FR-017, 사용자 결정 2026-12-10).
// 그 주 수업이 있는 직원 모두를 요일(월~일) × 시간 격자에 직원별 반투명 색으로 함께 보여 주고,
// 위쪽 체크를 끄면 그 직원 수업을 뺀다. 칸에는 기관·대상(반)·직원과 유형 태그(정기 제외), 시각 글자는 넣지 않는다.
// 같은 시간 수업은 나란히 둔다. 수업을 누르면 onSelect(staffId, date)로 그날 하루 근무 상세.
// staffs: WorkCalendarResponse.staffs, colorOf(staffId): 직원 색, hiddenIds: 체크를 끈 직원 id Set, onToggle(staffId)
function WorkTimetable({ dates, staffs, colorOf, hiddenIds, today, onToggle, onSelect }) {
  const text = workCalendarAdmin.timetable
  const entriesByDate = new Map(dates.map((date) => [date, []]))
  staffs.forEach((staff) => {
    staff.days.forEach((day) => {
      ;(day.classes ?? []).forEach((dayClass) => {
        entriesByDate.get(day.date)?.push({
          staff,
          dayClass,
          start: toMinutes(dayClass.startTime),
          end: toMinutes(dayClass.endTime),
        })
      })
    })
  })
  const visible = (entry) => !hiddenIds.has(entry.staff.staffId)
  const range = hourRange([...entriesByDate.values()].flat().map((entry) => entry.dayClass))
  const hours = Array.from({ length: range.to - range.from }, (_, index) => range.from + index)
  const height = hours.length * HOUR_HEIGHT

  return (
    <>
      <fieldset className="work-timetable__staffs">
        <legend className="admin-form__label">{text.staffsLegend}</legend>
        {staffs.map((staff) => (
          <label key={staff.staffId} className="work-timetable__staff">
            <input
              type="checkbox"
              checked={!hiddenIds.has(staff.staffId)}
              onChange={() => onToggle(staff.staffId)}
            />
            <span className="work-timetable__swatch" style={{ '--staff-color': colorOf(staff.staffId) }} />
            {staff.staffName}
            <span className="work-timetable__staff-count">{text.staffCount(staff.summary.assignedClasses)}</span>
          </label>
        ))}
      </fieldset>
      <div className="work-timetable" role="region" aria-label={text.label} tabIndex={0}>
        <div className="work-timetable__grid">
          <div className="work-timetable__corner" />
          {dates.map((date) => {
            const count = entriesByDate.get(date).filter(visible).length
            return (
              <div
                key={date}
                className={`work-timetable__head ${date === today ? 'work-timetable__head--today' : ''}`}
              >
                {workCalendarAdmin.dayColumn(shortDateLabel(date), date === today)}
                <span className="work-timetable__head-sub">
                  {count > 0 ? workCalendarAdmin.classCount(count) : text.noClass}
                </span>
              </div>
            )
          })}

          <div className="work-timetable__hours" style={{ height }}>
            {hours.map((hour) => (
              <span key={hour} className="work-timetable__hour" style={{ top: (hour - range.from) * HOUR_HEIGHT }}>
                {text.hour(hour)}
              </span>
            ))}
          </div>
          {dates.map((date, index) => {
            const columnClass = [
              'work-timetable__day',
              date === today && 'work-timetable__day--today',
              index >= 5 && 'work-timetable__day--weekend',
            ]
            return (
              <div key={date} className={columnClass.filter(Boolean).join(' ')} style={{ height }}>
                {hours.map((hour) => (
                  <span key={hour} className="work-timetable__line" style={{ top: (hour - range.from) * HOUR_HEIGHT }} />
                ))}
                {layOut(entriesByDate.get(date).filter(visible)).map(({ staff, dayClass, start, end, lane, lanes }) => {
                  const type = classTypeOf(dayClass.classType)
                  const time = `${formatTime(dayClass.startTime)} – ${formatTime(dayClass.endTime)}`
                  return (
                    <button
                      key={dayClass.id}
                      type="button"
                      className="work-timetable__class"
                      style={{
                        '--staff-color': colorOf(staff.staffId),
                        top: ((start - range.from * 60) / 60) * HOUR_HEIGHT,
                        height: Math.max(((end - start) / 60) * HOUR_HEIGHT, 22),
                        left: `calc(${(lane / lanes) * 100}% + 2px)`,
                        width: `calc(${100 / lanes}% - 4px)`,
                      }}
                      title={time}
                      aria-label={text.classLabel(
                        staff.staffName,
                        shortDateLabel(date),
                        time,
                        dayClass.institutionName,
                        type.label,
                      )}
                      onClick={() => onSelect(staff.staffId, date)}
                    >
                      <strong className="work-timetable__place">{dayClass.institutionName}</strong>
                      {dayClass.target && <span className="work-timetable__target">{dayClass.target}</span>}
                      <span className="work-timetable__who">
                        {staff.staffName}
                        {type.tone && <span className="work-timetable__type">{type.tag}</span>}
                      </span>
                    </button>
                  )
                })}
              </div>
            )
          })}
        </div>
      </div>
    </>
  )
}

export default WorkTimetable
