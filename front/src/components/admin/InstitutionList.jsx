import { useState } from 'react'
import { institutionAdmin } from '../../data/attendanceAdminContent'
import RegionTabs from './RegionTabs'
import { ALL_REGIONS, regionLabel } from './institutionRegion'
import { seriesDays, timeRange } from './seriesFormat'
import './AdminForm.css'
import './InstitutionList.css'

// 정기 수업 { daysOfWeek: ['MONDAY', 'WEDNESDAY'], startTime, endTime, target } → "월 · 수 10:00–11:00 달님반"
function seriesLabel(series) {
  return [`${seriesDays(series.daysOfWeek)} ${timeRange(series)}`, series.target].filter(Boolean).join(' ')
}

function matches(institution, query) {
  return `${institution.name} ${institution.address}`.toLowerCase().includes(query)
}

// 기관 표 (EMP-FR-012, EMP-SCR-006 11-18 초안). 지역 탭(EMP-FR-025)과 기관 이름·주소로 찾고, 줄마다 수업 추가·수정·삭제.
// 순서는 서버가 준 기관 이름 가나다순. addButton(새 기관 등록)은 찾기 줄 오른쪽 끝에 둔다.
// 정기 수업 칸은 종료일이 오늘 이후인 정기 수업(EMP-FR-024)을 한 줄씩 보여 주고, 누르면 onOpenSeries(seriesId)로 정보 모달을 연다.
// onAddClass(institution), onEdit(institution), onDelete(institution). selectedId인 줄을 강조한다
function InstitutionList({ institutions, selectedId, addButton, onAddClass, onEdit, onDelete, onOpenSeries }) {
  const [query, setQuery] = useState('')
  const [region, setRegion] = useState(ALL_REGIONS)
  const text = institutionAdmin
  const { columns } = text
  const normalized = query.trim().toLowerCase()
  const inRegion =
    region === ALL_REGIONS ? institutions : institutions.filter((institution) => institution.region === region)
  const shown = normalized ? inRegion.filter((institution) => matches(institution, normalized)) : inRegion

  return (
    <div className="institution-list">
      <RegionTabs regions={institutions.map((institution) => institution.region)} value={region} onChange={setRegion} />
      <div className="institution-list__bar">
        <div className="admin-form__field institution-list__search">
          <label className="admin-form__label" htmlFor="institution-query">
            {text.searchLabel}
          </label>
          <input
            id="institution-query"
            className="admin-form__input"
            type="search"
            placeholder={text.searchPlaceholder}
            value={query}
            onChange={(event) => setQuery(event.target.value)}
          />
        </div>
        <div className="institution-list__bar-end">
          <p className="institution-list__count">{text.count(shown.length)}</p>
          {addButton}
        </div>
      </div>

      {shown.length === 0 ? (
        <p className="admin-callout admin-callout--plain">{text.noMatch}</p>
      ) : (
        <div className="institution-list__table" role="region" aria-label={text.listLabel} tabIndex={0}>
          <table>
            <thead>
              <tr>
                <th scope="col">{columns.name}</th>
                <th scope="col">{columns.series}</th>
                <th scope="col" className="institution-list__number">
                  {columns.upcoming}
                </th>
                <th scope="col">
                  <span className="institution-list__sr-only">{columns.actions}</span>
                </th>
              </tr>
            </thead>
            <tbody>
              {shown.map((institution) => {
                const selected = institution.id === selectedId
                const [firstSeries, ...otherSeries] = institution.series
                return (
                  <tr key={institution.id} className={selected ? 'institution-list__row--selected' : undefined}>
                    <td>
                      <button type="button" className="institution-list__name" onClick={() => onEdit(institution)}>
                        {institution.name}
                      </button>
                      <span className="institution-list__sub">
                        {regionLabel(institution.region)} · {institution.address}
                      </span>
                    </td>
                    <td>
                      {firstSeries ? (
                        <button
                          type="button"
                          className="institution-list__series"
                          aria-label={text.seriesOpen(seriesLabel(firstSeries))}
                          onClick={() => onOpenSeries(firstSeries.seriesId)}
                        >
                          {seriesLabel(firstSeries)}
                        </button>
                      ) : (
                        text.noSchedule
                      )}
                      {otherSeries.map((series) => (
                        <button
                          key={series.seriesId}
                          type="button"
                          className="institution-list__series institution-list__sub"
                          aria-label={text.seriesOpen(seriesLabel(series))}
                          onClick={() => onOpenSeries(series.seriesId)}
                        >
                          {seriesLabel(series)}
                        </button>
                      ))}
                    </td>
                    <td className="institution-list__number">
                      {text.upcomingCount(institution.upcomingClassCount)}
                      <span className="institution-list__sub">{text.totalCount(institution.classSessionCount)}</span>
                      {institution.unassignedUpcomingCount > 0 && (
                        <span className="institution-list__sub institution-list__sub--warn">
                          {text.unassignedCount(institution.unassignedUpcomingCount)}
                        </span>
                      )}
                    </td>
                    <td>
                      <div className="institution-list__actions">
                        <button
                          type="button"
                          className="admin-form__button admin-form__button--ghost admin-form__button--sm"
                          aria-label={`${institution.name} ${text.addClass}`}
                          onClick={() => onAddClass(institution)}
                        >
                          {text.addClass}
                        </button>
                        <button
                          type="button"
                          className="admin-form__button admin-form__button--ghost admin-form__button--sm"
                          aria-label={text.editTitle(institution.name)}
                          onClick={() => onEdit(institution)}
                        >
                          {text.edit}
                        </button>
                        <button
                          type="button"
                          className="admin-form__button admin-form__button--danger admin-form__button--sm"
                          aria-label={`${institution.name} ${text.delete}`}
                          onClick={() => onDelete(institution)}
                        >
                          {text.delete}
                        </button>
                      </div>
                    </td>
                  </tr>
                )
              })}
            </tbody>
          </table>
        </div>
      )}

      <ul className="institution-list__footnotes">
        {text.footnotes.map((note) => (
          <li key={note}>{note}</li>
        ))}
      </ul>
    </div>
  )
}

export default InstitutionList
