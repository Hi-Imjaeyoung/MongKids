import { useState } from 'react'
import { getSeriesEditPreview } from '../../api/admin'
import { classSessionAdmin, classTypeOf, longDateLabel, seriesAdmin } from '../../data/attendanceAdminContent'
import { addDays, toIsoDate } from './attendanceAdminFormat'
import { seriesDays, seriesTitle, timeRange } from './seriesFormat'
import './AdminForm.css'

// 정기 수업 수정 폼 (EMP-FR-026). series는 ClassSeriesResponse. 마지막 날과 담당 직원(미정 포함)을 고르고,
// 바뀔 수업 수를 미리 받아 onPreview({ body, preview })로 넘긴다(확인 창은 부모가 연다).
// initial이 있으면 확인 창에서 돌아왔을 때의 입력값이다. 교구 대여는 담당 직원 칸 없이 기간만 고친다 (EMP-FR-004)
function SeriesEditForm({ series, staffs, initial = null, onPreview, onCancel }) {
  const [form, setForm] = useState(() =>
    initial
      ? { lastDate: initial.lastDate, staffId: initial.staffId ? String(initial.staffId) : '' }
      : { lastDate: series.lastDate, staffId: series.staffId ? String(series.staffId) : '' },
  )
  const [previewing, setPreviewing] = useState(false)
  const [error, setError] = useState('')
  const text = seriesAdmin.edit
  const noStaff = Boolean(classTypeOf(series.classType).noStaff)
  // 어제보다 앞으로는 줄일 수 없다 (서버가 한국 시간으로 다시 확인)
  const yesterday = addDays(toIsoDate(new Date()), -1)
  const minDate = series.firstDate > yesterday ? series.firstDate : yesterday

  const change = (patch) => {
    setForm((current) => ({ ...current, ...patch }))
    setError('')
  }

  const submit = async (event) => {
    event.preventDefault()
    const body = { lastDate: form.lastDate, staffId: form.staffId ? Number(form.staffId) : null }
    setPreviewing(true)
    try {
      const preview = await getSeriesEditPreview(series.seriesId, body)
      onPreview({ body, preview })
    } catch (previewError) {
      setError(previewError.message)
    } finally {
      setPreviewing(false)
    }
  }

  return (
    <form className="admin-card" aria-label={text.title} onSubmit={submit}>
      <h2 className="admin-card__title">{seriesTitle(series)}</h2>
      <dl className="admin-fields">
        <dt>{text.facts.schedule}</dt>
        <dd>
          {seriesDays(series.daysOfWeek)} {timeRange(series)}
        </dd>
        <dt>{text.facts.period}</dt>
        <dd>
          {longDateLabel(series.firstDate)} ~ {longDateLabel(series.lastDate)}
        </dd>
        <dt>{text.facts.staff}</dt>
        <dd>{series.staffName ?? (noStaff ? classSessionAdmin.noStaffLabel : text.staffNone)}</dd>
      </dl>
      <p className="admin-callout admin-callout--plain">{text.scope}</p>

      <div className="admin-form__field">
        <label className="admin-form__label" htmlFor="series-last-date">
          {text.lastDate}
        </label>
        <input
          id="series-last-date"
          className="admin-form__input"
          type="date"
          required
          min={minDate}
          max={series.maxLastDate}
          value={form.lastDate}
          onChange={(event) => change({ lastDate: event.target.value })}
        />
        <span className="admin-form__hint">{text.lastDateHint(longDateLabel(series.maxLastDate))}</span>
      </div>
      {!noStaff && (
        <div className="admin-form__field">
          <label className="admin-form__label" htmlFor="series-staff">
            {text.staff}
          </label>
          <select
            id="series-staff"
            className="admin-form__input"
            value={form.staffId}
            onChange={(event) => change({ staffId: event.target.value })}
          >
            <option value="">{classSessionAdmin.staffNone}</option>
            {staffs.map((staff) => (
              <option key={staff.id} value={staff.id}>
                {staff.name}
              </option>
            ))}
          </select>
          <span className="admin-form__hint">{text.staffHint}</span>
        </div>
      )}
      {error && (
        <p className="admin-form__error" role="alert">
          {error}
        </p>
      )}

      <div className="admin-form__actions">
        <button type="button" className="admin-form__button admin-form__button--ghost" onClick={onCancel}>
          {text.cancel}
        </button>
        <button type="submit" className="admin-form__button admin-form__button--dark" disabled={previewing}>
          {previewing ? text.previewing : text.next}
        </button>
      </div>
    </form>
  )
}

export default SeriesEditForm
