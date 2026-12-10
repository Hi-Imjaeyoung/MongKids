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

// 시간이 겹치는 수업을 묶는다(사슬로 이어 겹치는 것도 한 묶음). 묶음 안에서는 시작 순서대로 위아래로 쌓는다
function clusterOf(entries) {
  const sorted = [...entries].sort((a, b) => a.start - b.start || a.end - b.end)
  const clusters = []
  sorted.forEach((entry) => {
    const last = clusters[clusters.length - 1]
    if (last && entry.start < last.end) {
      last.items.push(entry)
      last.end = Math.max(last.end, entry.end)
    } else {
      clusters.push({ start: entry.start, end: entry.end, items: [entry] })
    }
  })
  return clusters
}

// 시간 줄마다 높이: 그 시간에 걸친 묶음의 수업 수만큼 늘린다(사용자 결정 2026-12-10, 겹친 시간 줄을 늘려 쌓기).
// 돌려주는 y(분)는 하루 시작부터의 세로 위치(px)
function buildScale(range, clustersByDate) {
  const factors = []
  for (let hour = range.from; hour < range.to; hour += 1) {
    const rowStart = hour * 60
    const rowEnd = rowStart + 60
    let factor = 1
    clustersByDate.forEach((clusters) => {
      clusters.forEach((cluster) => {
        if (cluster.start < rowEnd && cluster.end > rowStart) factor = Math.max(factor, cluster.items.length)
      })
    })
    factors.push(factor)
  }
  const tops = [0]
  factors.forEach((factor, index) => tops.push(tops[index] + factor * HOUR_HEIGHT))
  const y = (minutes) => {
    const index = Math.min(Math.max(Math.floor(minutes / 60) - range.from, 0), factors.length - 1)
    const within = minutes - (range.from + index) * 60
    return tops[index] + (within / 60) * factors[index] * HOUR_HEIGHT
  }
  return { tops, height: tops[tops.length - 1], y }
}

// 직원별 주간 시간표 (EMP-SCR-008, EMP-FR-017, 사용자 결정 2026-12-10).
// 그 주 수업이 있는 직원 모두를 요일(월~일) × 시간 격자에 직원별 반투명 색으로 함께 보여 주고,
// 위쪽 체크를 끄면 그 직원 수업을 뺀다. 칸에는 기관·대상(반)과 유형 태그(정기 제외)만 두고,
// 직원은 색으로 구분해 이름을, 시각은 칸 위치로 보여 주므로 글자를 넣지 않는다(사용자 결정 2026-12-10).
// 시간이 겹치는 수업은 폭 전체를 쓰고 그 시간 줄을 늘려 위아래로 쌓는다(정확한 시각은 툴팁). 수업을 누르면 onSelect(staffId, date)로 그날 하루 근무 상세.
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
  const clustersByDate = new Map(dates.map((date) => [date, clusterOf(entriesByDate.get(date).filter(visible))]))
  const scale = buildScale(range, clustersByDate)
  const { height } = scale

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
              <span key={hour} className="work-timetable__hour" style={{ top: scale.tops[hour - range.from] }}>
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
                  <span key={hour} className="work-timetable__line" style={{ top: scale.tops[hour - range.from] }} />
                ))}
                {clustersByDate.get(date).flatMap((cluster) => {
                  const top = scale.y(cluster.start)
                  const slot = (scale.y(cluster.end) - top) / cluster.items.length
                  return cluster.items.map((entry, index) => ({ ...entry, top: top + index * slot, slot }))
                }).map(({ staff, dayClass, top, slot }) => {
                  const type = classTypeOf(dayClass.classType)
                  const time = `${formatTime(dayClass.startTime)} – ${formatTime(dayClass.endTime)}`
                  return (
                    <button
                      key={dayClass.id}
                      type="button"
                      className="work-timetable__class"
                      style={{
                        '--staff-color': colorOf(staff.staffId),
                        top: top + 1,
                        height: Math.max(slot - 2, 22),
                        left: 2,
                        right: 2,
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
                      {type.tone && <span className="work-timetable__type">{type.tag}</span>}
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
