import { classSessionAdmin, classTypeOf, longDateLabel, seriesAdmin } from '../../data/attendanceAdminContent'
import { seriesTitle } from './seriesFormat'
import './AdminForm.css'
import './SeriesEditConfirm.css'

// 정기 수업 묶음 수정 확인 (EMP-FR-026). 미리보기(SeriesEditResponse)로 새로 만들·지울·직원 바뀌는·그대로 두는
// 수업 수를 보여 주고 onConfirm()으로 적용, onBack()으로 폼에 돌아간다
function SeriesEditConfirm({ series, preview, busy, onConfirm, onBack }) {
  const text = seriesAdmin.edit
  const title = text.confirmTitle(seriesTitle(series))
  // 교구 대여는 담당 직원이 없다 (EMP-FR-004)
  const staffName =
    preview.staffName ?? (classTypeOf(series.classType).noStaff ? classSessionAdmin.noStaffLabel : text.staffNone)
  const rows = [
    preview.createCount > 0 && { key: 'create', label: text.rows.create, count: preview.createCount },
    preview.deleteCount > 0 && { key: 'delete', label: text.rows.delete, count: preview.deleteCount, danger: true },
    preview.staffChangeCount > 0 && { key: 'staff', label: text.rows.staff(staffName), count: preview.staffChangeCount },
    preview.skippedCount > 0 && {
      key: 'skipped',
      label: text.rows.skipped,
      count: preview.skippedCount,
      hint: text.skippedHint,
      muted: true,
    },
  ].filter(Boolean)
  const changed = preview.createCount + preview.deleteCount + preview.staffChangeCount > 0

  return (
    <div className="admin-card series-edit-confirm" role="group" aria-label={title}>
      <h2 className="admin-card__title">{title}</h2>
      <p className="series-edit-confirm__lead">{text.confirmLead(longDateLabel(preview.lastDate), staffName)}</p>
      {!changed && <p className="admin-callout admin-callout--info">{text.noChange}</p>}
      {rows.length > 0 && (
        <ul className="series-edit-confirm__list">
          {rows.map((row) => (
            <li
              key={row.key}
              className={`series-edit-confirm__item${row.danger ? ' series-edit-confirm__item--danger' : ''}${
                row.muted ? ' series-edit-confirm__item--muted' : ''
              }`}
            >
              <span>
                {row.label}
                {row.hint && <span className="series-edit-confirm__hint">{row.hint}</span>}
              </span>
              <strong>{text.count(row.count)}</strong>
            </li>
          ))}
        </ul>
      )}
      <div className="admin-form__actions">
        <button type="button" className="admin-form__button admin-form__button--ghost" onClick={onBack}>
          {text.back}
        </button>
        <button type="button" className="admin-form__button admin-form__button--dark" disabled={busy} onClick={onConfirm}>
          {busy ? text.saving : text.submit}
        </button>
      </div>
    </div>
  )
}

export default SeriesEditConfirm
