import { useState } from 'react'
import { privateLessonAdmin } from '../../data/attendanceAdminContent'
import PrivateLessonTicks from './PrivateLessonTicks'
import { scheduleLabel } from './privateLessonFormat'
import './AdminForm.css'
import './PrivateLessonInfo.css'

// 아이 정보 창 (EMP-SCR-010 초안 ④). 월 교육비·유지 기간·잔여 수업을 보고,
// 이번 주기 교구 대여·보강(사용 가능 / 사용함)과 보호자 요청 사항·강사 참고 사항을 고쳐 함께 저장한다.
// onSave(body), onEdit()(기본 정보 수정 폼으로), onClose()
function PrivateLessonInfo({ lesson, busy, onSave, onEdit, onClose }) {
  const text = privateLessonAdmin.info
  const [form, setForm] = useState(() => ({
    materialRentalUsed: lesson.materialRentalUsed,
    makeupUsed: lesson.makeupUsed,
    parentRequest: lesson.parentRequest ?? '',
    instructorNote: lesson.instructorNote ?? '',
  }))
  const change = (patch) => setForm((current) => ({ ...current, ...patch }))

  const submit = (event) => {
    event.preventDefault()
    onSave(form)
  }

  return (
    <form className="admin-card lesson-info" aria-label={text.title(lesson.childName)} onSubmit={submit}>
      <div>
        <h2 className="admin-card__title">
          {lesson.childName} <span className="lesson-info__cycle">{privateLessonAdmin.cycle(lesson.cycleNumber)}</span>
        </h2>
        <p className="admin-card__sub">
          {lesson.staffName} · {scheduleLabel(lesson)}
        </p>
      </div>

      <dl className="lesson-info__facts">
        <div className="lesson-info__fact">
          <dt>{text.monthlyFee}</dt>
          <dd>{privateLessonAdmin.won(lesson.monthlyFee)}</dd>
        </div>
        <div className="lesson-info__fact">
          <dt>{text.kept}</dt>
          <dd>
            {text.keptValue(lesson.monthsKept)}
            <span className="lesson-info__sub">{text.since(lesson.startDate)}</span>
          </dd>
        </div>
        <div className="lesson-info__fact lesson-info__fact--wide">
          <dt>{text.count}</dt>
          <dd>
            <PrivateLessonTicks lesson={lesson} />
          </dd>
        </div>
      </dl>

      <fieldset className="lesson-info__usage">
        <legend className="lesson-info__legend">{text.usage}</legend>
        <UsageToggle
          label={text.rental}
          used={form.materialRentalUsed}
          onChange={(used) => change({ materialRentalUsed: used })}
        />
        <UsageToggle label={text.makeup} used={form.makeupUsed} onChange={(used) => change({ makeupUsed: used })} />
      </fieldset>

      <div className="admin-form__field">
        <label className="admin-form__label" htmlFor="lesson-parent">
          {text.parentRequest}
        </label>
        <textarea
          id="lesson-parent"
          className="admin-form__input"
          maxLength={1000}
          value={form.parentRequest}
          onChange={(event) => change({ parentRequest: event.target.value })}
        />
      </div>
      <div className="admin-form__field">
        <label className="admin-form__label" htmlFor="lesson-note">
          {text.instructorNote}
        </label>
        <textarea
          id="lesson-note"
          className="admin-form__input"
          maxLength={1000}
          value={form.instructorNote}
          onChange={(event) => change({ instructorNote: event.target.value })}
        />
      </div>

      <div className="admin-form__actions">
        <button type="button" className="admin-form__button admin-form__button--ghost lesson-info__edit" onClick={onEdit}>
          {text.edit}
        </button>
        <button type="button" className="admin-form__button admin-form__button--ghost" onClick={onClose}>
          {privateLessonAdmin.close}
        </button>
        <button type="submit" className="admin-form__button admin-form__button--dark" disabled={busy}>
          {busy ? text.saving : text.save}
        </button>
      </div>
    </form>
  )
}

// 사용 가능 / 사용함 두 버튼
function UsageToggle({ label, used, onChange }) {
  return (
    <div className="lesson-info__use-row" role="group" aria-label={label}>
      <span className="lesson-info__use-label">{label}</span>
      <div className="lesson-info__seg">
        <button
          type="button"
          className={`lesson-info__seg-button ${!used ? 'lesson-info__seg-button--available' : ''}`}
          aria-pressed={!used}
          onClick={() => onChange(false)}
        >
          {privateLessonAdmin.available}
        </button>
        <button
          type="button"
          className={`lesson-info__seg-button ${used ? 'lesson-info__seg-button--used' : ''}`}
          aria-pressed={used}
          onClick={() => onChange(true)}
        >
          {privateLessonAdmin.used}
        </button>
      </div>
    </div>
  )
}

export default PrivateLessonInfo
