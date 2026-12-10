import { classSessionAdmin, classTypeOf, longDateLabel, seriesAdmin } from '../../data/attendanceAdminContent'
import { seriesDays, seriesTitle, timeRange } from './seriesFormat'
import './AdminForm.css'


// 정기 수업 정보 (EMP-FR-024, EMP-SCR-006 기관 표). series는 ClassSeriesResponse.
// onEdit()으로 정기 수업 수정(EMP-FR-026), onClose()로 닫는다
function SeriesDetail({ series, onEdit, onClose }) {
  const text = seriesAdmin.detail
  return (
    <div className="admin-card" role="group" aria-label={text.title}>
      <h2 className="admin-card__title">{seriesTitle(series)}</h2>
      <dl className="admin-fields">
        <dt>{text.fields.id}</dt>
        <dd>{text.id(series.seriesId)}</dd>
        <dt>{text.fields.institution}</dt>
        <dd>{series.institutionName}</dd>
        <dt>{text.fields.target}</dt>
        <dd>{series.target ?? text.none}</dd>
        <dt>{text.fields.classType}</dt>
        <dd>{classTypeOf(series.classType).label}</dd>
        <dt>{text.fields.schedule}</dt>
        <dd>
          {seriesDays(series.daysOfWeek)} {timeRange(series)}
        </dd>
        <dt>{text.fields.period}</dt>
        <dd>
          {longDateLabel(series.firstDate)} ~ {longDateLabel(series.lastDate)}
        </dd>
        <dt>{text.fields.staff}</dt>
        <dd>
          {series.staffName ??
            (classTypeOf(series.classType).noStaff ? classSessionAdmin.noStaffLabel : seriesAdmin.edit.staffNone)}
        </dd>
        <dt>{text.fields.upcoming}</dt>
        <dd>{text.upcoming(series.upcomingCount, series.unassignedUpcomingCount)}</dd>
      </dl>
      <div className="admin-form__actions">
        <button type="button" className="admin-form__button admin-form__button--ghost" onClick={onClose}>
          {text.close}
        </button>
        <button type="button" className="admin-form__button admin-form__button--dark" onClick={onEdit}>
          {text.edit}
        </button>
      </div>
    </div>
  )
}

export default SeriesDetail
