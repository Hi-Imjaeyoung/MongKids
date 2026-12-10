import { useState } from 'react'
import { seriesAdmin, shortDateLabel } from '../../data/attendanceAdminContent'
import { formatTime } from '../attendance/attendanceFormat'
import { reasonDates, seriesDays, seriesTitle, timeRange } from './seriesFormat'
import './AdminForm.css'
import './SeriesSuggestion.css'

function NeighborLine({ position, neighbors, total }) {
  const label = seriesAdmin.position[position]
  const items = neighbors.filter((item) => item.position === position)
  if (items.length === 0) return <span className="series-suggestion__line">{seriesAdmin.noNeighbor(label)}</span>
  return items.map((item) => (
    <span key={`${item.institutionName}-${item.startTime}`} className="series-suggestion__line">
      {seriesAdmin.neighbor(label, item, timeRange(item), formatTime(item.arrivalTime), item.count < total)}
    </span>
  ))
}

// 배정 불가 사유 목록 (시간 겹침·이동 시간 부족·하루 시작 잠금, 회수·날짜)
function ReasonLines({ reasons }) {
  const text = seriesAdmin
  return reasons.map((reason) => {
    const { labels, rest } = reasonDates(reason.dates)
    return (
      <span key={reason.type} className="series-suggestion__reason">
        <strong className="series-suggestion__why">{text.reasons[reason.type](reason)}</strong>
        <span className="series-suggestion__line">
          {text.dates(labels, rest)} · {text.reasonDetail[reason.type](reason, timeRange(reason))}
        </span>
      </span>
    )
  })
}

// 하루 시작 기록이 있으면 경고를 확인해도 배정할 수 없다 (서버도 거절)
const isLocked = (staff) => staff.reasons.some((reason) => reason.type === 'DAY_LOCKED')

// 정기 수업 담당 직원 추천 (EMP-SCR-007, EMP-FR-022). suggestion은 SeriesStaffSuggestionResponse. 모달 안에 들어간다.
// 추천 직원을 순위대로 고르기(기본 1순위)로 보여 주고, 위쪽 배정 버튼 onAssign(staffId, name, warningsAcknowledged)로 배정한다.
// 배정 불가 직원도 사유를 경고로 보여 주고 고를 수 있으며, 고르면 경고를 다시 보여 주는 확인 단계를 거친다(사용자 결정 2026-12-07)
function SeriesSuggestion({ suggestion, busy, onAssign }) {
  const { series, candidates, unavailable } = suggestion
  const [staffId, setStaffId] = useState(candidates[0]?.staffId ?? null)
  const [confirming, setConfirming] = useState(false)
  const text = seriesAdmin
  const title = seriesTitle(series)
  const total = series.unassignedCount
  const picked = candidates.find((candidate) => candidate.staffId === staffId)
  const warned = unavailable.find((staff) => staff.staffId === staffId)

  const submit = (event) => {
    event.preventDefault()
    if (picked) onAssign(picked.staffId, picked.staffName, false)
    else if (warned) setConfirming(true)
  }

  if (confirming && warned) {
    return (
      <div className="series-suggestion" role="group" aria-label={text.warning.title(warned.staffName)}>
        <h2 className="series-suggestion__title">{text.warning.title(warned.staffName)}</h2>
        <p className="admin-callout admin-callout--warn">{text.warning.lead(title, total)}</p>
        <div className="series-suggestion__unavailable">
          <ReasonLines reasons={warned.reasons} />
        </div>
        <p className="admin-form__hint">{text.warning.note}</p>
        <div className="admin-form__actions">
          <button
            type="button"
            className="admin-form__button admin-form__button--ghost"
            onClick={() => setConfirming(false)}
          >
            {text.warning.back}
          </button>
          <button
            type="button"
            className="admin-form__button admin-form__button--danger"
            disabled={busy}
            onClick={() => onAssign(warned.staffId, warned.staffName, true)}
          >
            {text.warning.submit(warned.staffName, total)}
          </button>
        </div>
      </div>
    )
  }

  return (
    <form className="series-suggestion" aria-label={text.panelLabel(title)} onSubmit={submit}>
      <div className="series-suggestion__head">
        <h2 className="series-suggestion__title">{title}</h2>
        <dl className="admin-fields">
          <dt>{text.facts.schedule}</dt>
          <dd>
            {seriesDays(series.daysOfWeek)} {timeRange(series)}
          </dd>
          <dt>{text.facts.period}</dt>
          <dd>
            {series.firstDate} ~ {series.lastDate}
          </dd>
          <dt>{text.facts.target}</dt>
          <dd>
            {text.target(total, shortDateLabel(series.nextDate), shortDateLabel(series.lastUnassignedDate))}
          </dd>
        </dl>
      </div>
      <p className="series-suggestion__rule">
        <strong>{text.ruleTitle}</strong> {text.rule}
      </p>
      {/* 11-26 초안 수정: 배정 버튼을 추천 목록 위에 둔다 */}
      {(picked || warned) && (
        <div className="series-suggestion__actions">
          <button type="submit" className="admin-form__button admin-form__button--dark" disabled={busy}>
            {picked ? text.submit(picked.staffName, total) : text.submitWarned(warned.staffName, total)}
          </button>
        </div>
      )}

      {candidates.length === 0 ? (
        <p className="admin-callout admin-callout--warn">{text.noCandidates}</p>
      ) : (
        <fieldset className="series-suggestion__group">
          <legend className="admin-form__label">{text.candidatesLegend(candidates.length)}</legend>
          <ul className="series-suggestion__list">
            {candidates.map((candidate) => {
              const checked = candidate.staffId === staffId
              return (
                <li key={candidate.staffId}>
                  <label className={`series-suggestion__option ${checked ? 'series-suggestion__option--on' : ''}`}>
                    <input
                      type="radio"
                      name="series-staff"
                      className="series-suggestion__radio"
                      checked={checked}
                      onChange={() => setStaffId(candidate.staffId)}
                    />
                    <span className="series-suggestion__rank" aria-hidden="true">
                      {candidate.rank}
                    </span>
                    <span className="series-suggestion__body">
                      <span className="series-suggestion__name">{candidate.staffName}</span>
                      <NeighborLine position="BEFORE" neighbors={candidate.neighbors} total={total} />
                      <NeighborLine position="AFTER" neighbors={candidate.neighbors} total={total} />
                    </span>
                    <span className="series-suggestion__stats">
                      <strong>{text.weekly(candidate.weeklyAverage)}</strong>
                      <span>{text.extraAverage(candidate.extraTravelAverage)}</span>
                      <span>{text.extraMax(candidate.extraTravelMax)}</span>
                    </span>
                  </label>
                </li>
              )
            })}
          </ul>
        </fieldset>
      )}

      {unavailable.length > 0 && (
        <fieldset className="series-suggestion__group">
          <legend className="admin-form__label">{text.unavailableTitle(unavailable.length)}</legend>
          <p className="admin-form__hint">{text.unavailableHint}</p>
          <ul className="series-suggestion__list">
            {unavailable.map((staff) => {
              const checked = staff.staffId === staffId
              const locked = isLocked(staff)
              return (
                <li key={staff.staffId}>
                  <label
                    className={`series-suggestion__option series-suggestion__option--warn ${
                      checked ? 'series-suggestion__option--on' : ''
                    } ${locked ? 'series-suggestion__option--disabled' : ''}`}
                  >
                    <input
                      type="radio"
                      name="series-staff"
                      className="series-suggestion__radio"
                      checked={checked}
                      disabled={locked}
                      onChange={() => setStaffId(staff.staffId)}
                    />
                    <span className="series-suggestion__rank series-suggestion__rank--warn" aria-hidden="true">
                      !
                    </span>
                    <span className="series-suggestion__body">
                      <span className="series-suggestion__name">{staff.staffName}</span>
                      <ReasonLines reasons={staff.reasons} />
                    </span>
                  </label>
                </li>
              )
            })}
          </ul>
        </fieldset>
      )}

      <p className="admin-form__hint">{text.travelNote}</p>
    </form>
  )
}

export default SeriesSuggestion
