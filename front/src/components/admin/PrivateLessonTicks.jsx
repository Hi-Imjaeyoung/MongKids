import { privateLessonAdmin } from '../../data/attendanceAdminContent'
import { LESSONS_PER_CYCLE, countAfterTick, overCount } from './privateLessonFormat'
import './PrivateLessonTicks.css'

// 잔여 수업 체크 칸 4개 (EMP-SCR-010). 칸을 누르면 체크하고, 체크한 칸을 다시 누르면 지운다(휴강 등 보정).
// 4회를 넘기면 "+1"처럼 넘긴 수를 붙인다. onChange가 없으면 보기만 한다
function PrivateLessonTicks({ lesson, disabled = false, onChange }) {
  const text = privateLessonAdmin
  const count = lesson.lessonCount
  const over = overCount(lesson)
  return (
    <div className="lesson-ticks">
      <div className="lesson-ticks__row" role="group" aria-label={text.ticksLabel(count)}>
        {Array.from({ length: LESSONS_PER_CYCLE }, (_, i) => {
          const index = i + 1
          const on = index <= count
          return onChange ? (
            <button
              key={index}
              type="button"
              className={`lesson-ticks__tick ${on ? 'lesson-ticks__tick--on' : ''}`}
              aria-pressed={on}
              aria-label={text.tickLabel(lesson.childName, index)}
              disabled={disabled}
              onClick={() => onChange(countAfterTick(count, index))}
            >
              {on && <CheckIcon />}
            </button>
          ) : (
            <span key={index} className={`lesson-ticks__tick ${on ? 'lesson-ticks__tick--on' : ''}`} aria-hidden="true">
              {on && <CheckIcon />}
            </span>
          )
        })}
        {over > 0 && <span className="lesson-ticks__over">{text.overBadge(over)}</span>}
      </div>
      <span className={`lesson-ticks__text ${over > 0 ? 'lesson-ticks__text--over' : ''}`}>{text.countText(count)}</span>
    </div>
  )
}

function CheckIcon() {
  return (
    <svg width="14" height="14" viewBox="0 0 24 24" fill="none" aria-hidden="true">
      <path d="M5 12.5l4.5 4.5L19 7.5" stroke="currentColor" strokeWidth="3" strokeLinecap="round" strokeLinejoin="round" />
    </svg>
  )
}

export default PrivateLessonTicks
