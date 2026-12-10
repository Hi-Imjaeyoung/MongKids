import { classTypeOf, shortDateLabel, workCalendarAdmin } from '../../data/attendanceAdminContent'
import { formatTime } from '../attendance/attendanceFormat'
import './WorkTimetable.css'

// 한 시간 높이(px)와 수업이 없을 때 보여 줄 시간 범위
const HOUR_HEIGHT = 56
const DEFAULT_RANGE = { from: 9, to: 18 }

const toMinutes = (time) => {
  const [hour, minute] = time.split(':').map(Number)
  return hour * 60 + minute
}

// 그 주 수업이 모두 들어가는 시간 범위(정시 단위)
function hourRange(classes) {
  if (classes.length === 0) return DEFAULT_RANGE
  const from = Math.floor(Math.min(...classes.map((item) => toMinutes(item.startTime))) / 60)
  const to = Math.ceil(Math.max(...classes.map((item) => toMinutes(item.endTime))) / 60)
  return { from: Math.min(from, DEFAULT_RANGE.from), to: Math.max(to, from + 1) }
}

// 시간이 겹치는 수업은 나란히 둔다: 앞에서부터 비어 있는 칸(lane)에 넣고, 겹치는 묶음의 칸 수로 폭을 나눈다
function layOut(classes) {
  const sorted = [...classes].sort((a, b) => toMinutes(a.startTime) - toMinutes(b.startTime))
  const placed = []
  let group = []
  let groupEnd = -1
  const closeGroup = () => {
    const lanes = Math.max(...group.map((item) => item.lane)) + 1
    group.forEach((item) => placed.push({ ...item, lanes }))
    group = []
  }
  sorted.forEach((dayClass) => {
    const start = toMinutes(dayClass.startTime)
    const end = toMinutes(dayClass.endTime)
    if (group.length > 0 && start >= groupEnd) closeGroup()
    const laneEnds = []
    group.forEach((item) => {
      laneEnds[item.lane] = Math.max(laneEnds[item.lane] ?? 0, item.end)
    })
    let lane = laneEnds.findIndex((laneEnd) => laneEnd <= start)
    if (lane === -1) lane = laneEnds.length
    group.push({ dayClass, start, end, lane })
    groupEnd = Math.max(groupEnd, end)
  })
  if (group.length > 0) closeGroup()
  return placed
}

// 직원별 주간 시간표 (EMP-SCR-008, EMP-FR-017). 직원 한 명의 그 주를 요일(월~일) × 시간 격자로 보여 준다.
// 수업마다 기관·대상(반)·시작·종료 시각, 유형별 색(EMP-FR-004). 수업을 누르면 onSelect(date)로 그날 하루 근무 상세.
// dates: 월~일 'YYYY-MM-DD', staff: WorkCalendarResponse.staffs 가운데 그 직원(수업이 없으면 null), today: 오늘
function WorkTimetable({ dates, staff, today, onSelect }) {
  const text = workCalendarAdmin.timetable
  const days = new Map((staff?.days ?? []).map((day) => [day.date, day]))
  const allClasses = [...days.values()].flatMap((day) => day.classes ?? [])
  const range = hourRange(allClasses)
  const hours = Array.from({ length: range.to - range.from }, (_, index) => range.from + index)
  const height = hours.length * HOUR_HEIGHT

  return (
    <div className="work-timetable" role="region" aria-label={text.label(staff?.staffName ?? '')} tabIndex={0}>
      <div className="work-timetable__grid">
        <div className="work-timetable__corner" />
        {dates.map((date) => (
          <div
            key={date}
            className={`work-timetable__head ${date === today ? 'work-timetable__head--today' : ''}`}
          >
            {workCalendarAdmin.dayColumn(shortDateLabel(date), date === today)}
            <span className="work-timetable__head-sub">
              {days.get(date) ? workCalendarAdmin.classCount(days.get(date).classCount) : text.noClass}
            </span>
          </div>
        ))}

        <div className="work-timetable__hours" style={{ height }}>
          {hours.map((hour) => (
            <span key={hour} className="work-timetable__hour" style={{ top: (hour - range.from) * HOUR_HEIGHT }}>
              {text.hour(hour)}
            </span>
          ))}
        </div>
        {dates.map((date, index) => {
          const day = days.get(date)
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
              {layOut(day?.classes ?? []).map(({ dayClass, start, end, lane, lanes }) => {
                const type = classTypeOf(dayClass.classType)
                const time = `${formatTime(dayClass.startTime)} – ${formatTime(dayClass.endTime)}`
                return (
                  <button
                    key={dayClass.id}
                    type="button"
                    className={`work-timetable__class work-timetable__class--${type.id.toLowerCase()}`}
                    style={{
                      top: ((start - range.from * 60) / 60) * HOUR_HEIGHT,
                      height: Math.max(((end - start) / 60) * HOUR_HEIGHT, 22),
                      left: `calc(${(lane / lanes) * 100}% + 2px)`,
                      width: `calc(${100 / lanes}% - 4px)`,
                    }}
                    aria-label={text.classLabel(shortDateLabel(date), time, dayClass.institutionName, type.label)}
                    onClick={() => onSelect(date)}
                  >
                    <span className="work-timetable__time">{time}</span>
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
  )
}

export default WorkTimetable
