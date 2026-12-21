import { consultationAdmin, consultationTitle, consultationTypes } from '../../data/adminContent'
import { formatDateTime } from './adminFormat'
import './AdminForm.css'
import './ConsultationDeleteConfirm.css'

// 상담 신청 삭제 확인 (FR-035). 어떤 신청인지와 되돌릴 수 없다는 안내를 보여 준다. onConfirm(), onCancel()
function ConsultationDeleteConfirm({ detail, busy, onConfirm, onCancel }) {
  const text = consultationAdmin.deleteDialog
  const type = consultationTypes.find((item) => item.id === detail.type)

  return (
    <div className="admin-card">
      <h2 className="admin-card__title">{text.title}</h2>
      <p className="consultation-delete__target">
        <strong>{consultationTitle(detail)}</strong>
        <span>
          {type.label}
          {consultationAdmin.typeSuffix} · {consultationAdmin.receivedAt} {formatDateTime(detail.createdAt)}
        </span>
      </p>
      <p className="consultation-delete__warning">{text.warning}</p>
      <div className="admin-form__actions">
        <button type="button" className="admin-form__button admin-form__button--ghost" onClick={onCancel}>
          {text.cancel}
        </button>
        <button
          type="button"
          className="admin-form__button consultation-delete__submit"
          disabled={busy}
          onClick={onConfirm}
        >
          {busy ? text.deleting : text.submit}
        </button>
      </div>
    </div>
  )
}

export default ConsultationDeleteConfirm
