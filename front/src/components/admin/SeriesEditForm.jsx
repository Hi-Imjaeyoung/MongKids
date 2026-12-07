import { useEffect, useState } from 'react'
import { getClassSeries, getSeriesEditPreview } from '../../api/admin'
import { classSessionAdmin, longDateLabel, seriesAdmin } from '../../data/attendanceAdminContent'
import { addDays, toIsoDate } from './attendanceAdminFormat'
import { seriesDays, seriesTitle, timeRange } from './seriesFormat'
import './AdminForm.css'

// 정기 수업 묶음 수정 폼 (EMP-FR-026). 마지막 날과 담당 직원(미정 포함)을 고르고, 바뀔 수업 수를 미리 받아
// onPreview({ series, body, preview })로 넘긴다(확인 창은 부모가 연다). initial이 있으면 돌아왔을 때 입력값이다
function SeriesEditForm({ seriesId, staffs, initial = null, onPreview, onCancel }) {
  const [series, setSeries] = useState({ status: 'loading', data: null, error: '' })
  const [form, setForm] = useState(null)
  const [previewing, setPreviewing] = useState(false)
  const [error, setError] = useState('')
  const text = seriesAdmin.edit

  useEffect(() => {
    let ignore = false
    getClassSeries(seriesId)
      .then((data) => {
        if (ignore) return
        setSeries({ status: 'ready', data, error: '' })
        setForm(
          initial
            ? { lastDate: initial.lastDate, staffId: initial.staffId ? String(initial.staffId) : '' }
            : { lastDate: data.lastDate, staffId: data.staffId ? String(data.staffId) : '' },
        )
      })
      .catch((loadError) => {
        if (!ignore) setSeries({ status: 'error', data: null, error: loadError.message })
      })
    return () => {
      ignore = true
    }
  }, [seriesId, initial])

  const data = series.data
  const title = data ? seriesTitle(data) : text.title
  // 어제보다 앞으로는 줄일 수 없다 (서버가 한국 시간으로 다시 확인)
  const yesterday = addDays(toIsoDate(new Date()), -1)
  const minDate = data && data.firstDate > yesterday ? data.firstDate : yesterday

  const change = (patch) => {
    setForm((current) => ({ ...current, ...patch }))
    setError('')
  }

  const submit = async (event) => {
    event.preventDefault()
    const body = { lastDate: form.lastDate, staffId: form.staffId ? Number(form.staffId) : null }
    setPreviewing(true)
    try {
      const preview = await getSeriesEditPreview(seriesId, body)
      onPreview({ series: data, body, preview })
    } catch (previewError) {
      setError(previewError.message)
    } finally {
      setPreviewing(false)
    }
  }

  return (
    <form className="admin-card" aria-label={text.title} onSubmit={submit}>
      <h2 className="admin-card__title">{title}</h2>
      {series.status === 'loading' && <p className="admin-callout admin-callout--info">{text.loading}</p>}
      {series.status === 'error' && (
        <p className="admin-form__error" role="alert">
          {series.error}
        </p>
      )}
      {data && form && (
        <>
          <dl className="admin-fields">
            <dt>{text.facts.schedule}</dt>
            <dd>
              {seriesDays(data.daysOfWeek)} {timeRange(data)}
            </dd>
            <dt>{text.facts.period}</dt>
            <dd>
              {longDateLabel(data.firstDate)} ~ {longDateLabel(data.lastDate)}
            </dd>
            <dt>{text.facts.staff}</dt>
            <dd>{data.staffName ?? text.staffNone}</dd>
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
              max={data.maxLastDate}
              value={form.lastDate}
              onChange={(event) => change({ lastDate: event.target.value })}
            />
            <span className="admin-form__hint">{text.lastDateHint(longDateLabel(data.maxLastDate))}</span>
          </div>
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
        </>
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
        <button
          type="submit"
          className="admin-form__button admin-form__button--dark"
          disabled={!form || previewing}
        >
          {previewing ? text.previewing : text.next}
        </button>
      </div>
    </form>
  )
}

export default SeriesEditForm
