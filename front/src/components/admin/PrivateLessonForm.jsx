import { useState } from 'react'
import { daysOfWeek, privateLessonAdmin } from '../../data/attendanceAdminContent'
import { toTimeInput } from './attendanceAdminFormat'
import './AdminForm.css'
import './PrivateLessonForm.css'

// 1:1 수업 등록·기본 정보 수정 (EMP-SCR-010 초안 ②, EMP-FR-028). lesson이 null이면 새 수업.
// 보호자 요청 사항·강사 참고 사항은 정보 창에서 고친다. 수정 때만 "수업 종료"를 둔다.
// 수정 때는 "삭제"도 둔다. onSave(body), onEnd(), onDelete(), onCancel(). 부모가 key로 폼을 새로 만든다
function PrivateLessonForm({ lesson, staffs, defaultDate, busy, onSave, onEnd, onDelete, onCancel }) {
  const text = privateLessonAdmin.form
  const [form, setForm] = useState(() => ({
    childName: lesson?.childName ?? '',
    staffId: lesson ? String(lesson.staffId) : '',
    days: lesson?.daysOfWeek ?? [],
    startTime: toTimeInput(lesson?.startTime),
    endTime: toTimeInput(lesson?.endTime),
    startDate: lesson?.startDate ?? defaultDate,
    monthlyFee: lesson ? String(lesson.monthlyFee) : '',
  }))
  const [error, setError] = useState('')
  const title = lesson ? text.editTitle(lesson.childName) : text.createTitle
  // 담당 강사가 직원 목록에 없으면(관리자가 맡은 수업 등) 지금 강사를 함께 보여 준다
  const staffOptions =
    lesson && !staffs.some((staff) => staff.id === lesson.staffId)
      ? [{ id: lesson.staffId, name: lesson.staffName }, ...staffs]
      : staffs

  const change = (patch) => {
    setForm((current) => ({ ...current, ...patch }))
    setError('')
  }

  const toggleDay = (id) =>
    change({ days: form.days.includes(id) ? form.days.filter((day) => day !== id) : [...form.days, id] })

  const submit = (event) => {
    event.preventDefault()
    if (form.days.length === 0) {
      setError(text.needDays)
      return
    }
    if (form.endTime <= form.startTime) {
      setError(text.badTime)
      return
    }
    onSave({
      childName: form.childName.trim(),
      staffId: Number(form.staffId),
      daysOfWeek: form.days,
      startTime: form.startTime,
      endTime: form.endTime,
      startDate: form.startDate,
      monthlyFee: Number(form.monthlyFee),
    })
  }

  return (
    <form className="admin-card lesson-form" aria-label={title} onSubmit={submit}>
      <h2 className="admin-card__title">{title}</h2>

      <div className="lesson-form__grid">
        <div className="admin-form__field">
          <label className="admin-form__label" htmlFor="lesson-child">
            {text.childName}
          </label>
          <input
            id="lesson-child"
            className="admin-form__input"
            required
            maxLength={50}
            placeholder={text.childPlaceholder}
            value={form.childName}
            onChange={(event) => change({ childName: event.target.value })}
          />
        </div>
        <div className="admin-form__field">
          <label className="admin-form__label" htmlFor="lesson-staff">
            {text.staff}
          </label>
          <select
            id="lesson-staff"
            className="admin-form__input"
            required
            value={form.staffId}
            onChange={(event) => change({ staffId: event.target.value })}
          >
            <option value="">{text.staffPlaceholder}</option>
            {staffOptions.map((staff) => (
              <option key={staff.id} value={staff.id}>
                {staff.name}
              </option>
            ))}
          </select>
        </div>
      </div>

      <fieldset className="lesson-form__group">
        <legend className="admin-form__label">{text.days}</legend>
        <div className="lesson-form__days">
          {daysOfWeek.map((day) => {
            const on = form.days.includes(day.id)
            return (
              <button
                key={day.id}
                type="button"
                className={`lesson-form__day ${on ? 'lesson-form__day--on' : ''}`}
                aria-pressed={on}
                onClick={() => toggleDay(day.id)}
              >
                {day.label}
              </button>
            )
          })}
        </div>
        <p className="admin-form__hint">{text.daysHint}</p>
      </fieldset>

      <fieldset className="lesson-form__group">
        <legend className="admin-form__label">{text.time}</legend>
        <div className="admin-form__pair">
          <input
            className="admin-form__input"
            type="time"
            required
            aria-label={text.startTime}
            value={form.startTime}
            onChange={(event) => change({ startTime: event.target.value })}
          />
          <input
            className="admin-form__input"
            type="time"
            required
            aria-label={text.endTime}
            value={form.endTime}
            onChange={(event) => change({ endTime: event.target.value })}
          />
        </div>
      </fieldset>

      <div className="lesson-form__grid">
        <div className="admin-form__field">
          <label className="admin-form__label" htmlFor="lesson-start">
            {text.startDate}
          </label>
          <input
            id="lesson-start"
            className="admin-form__input"
            type="date"
            required
            value={form.startDate}
            onChange={(event) => change({ startDate: event.target.value })}
          />
        </div>
        <div className="admin-form__field">
          <label className="admin-form__label" htmlFor="lesson-fee">
            {text.monthlyFee}
          </label>
          <input
            id="lesson-fee"
            className="admin-form__input"
            type="number"
            inputMode="numeric"
            required
            min={0}
            max={100000000}
            step={1000}
            value={form.monthlyFee}
            onChange={(event) => change({ monthlyFee: event.target.value })}
          />
        </div>
      </div>

      <p className="admin-callout admin-callout--plain">
        {text.autoHint}
        {'\n'}
        {text.memoHint}
      </p>

      {error && (
        <p className="admin-form__error" role="alert">
          {error}
        </p>
      )}

      <div className="admin-form__actions lesson-form__actions">
        {lesson && (
          <div className="lesson-form__danger">
            <button
              type="button"
              className="admin-form__button admin-form__button--danger"
              disabled={busy}
              onClick={onDelete}
            >
              {text.remove}
            </button>
            <button type="button" className="admin-form__button admin-form__button--danger" disabled={busy} onClick={onEnd}>
              {text.end}
            </button>
          </div>
        )}
        <button type="button" className="admin-form__button admin-form__button--ghost" onClick={onCancel}>
          {text.cancel}
        </button>
        <button type="submit" className="admin-form__button admin-form__button--dark" disabled={busy}>
          {busy ? text.saving : text.save}
        </button>
      </div>
    </form>
  )
}

export default PrivateLessonForm
