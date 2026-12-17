import { privateLessonAdmin } from '../../data/attendanceAdminContent'
import PrivateLessonUsage from './PrivateLessonUsage'
import './AdminForm.css'

// 입금 문자 완료 확인 (EMP-SCR-010 초안 ③). 완료하면 잔여 수업·교구 대여·보강이 처음으로 돌아가고 다음 회차가 된다
function PrivateLessonDoneConfirm({ lesson, busy, onConfirm, onCancel }) {
  const text = privateLessonAdmin.done
  return (
    <div className="admin-card">
      <h2 className="admin-card__title">{text.title(lesson.childName)}</h2>
      <dl className="admin-fields">
        <dt>{text.count}</dt>
        <dd>{privateLessonAdmin.countText(lesson.lessonCount)}</dd>
        <dt>{text.rental}</dt>
        <dd>
          <PrivateLessonUsage used={lesson.materialRentalUsed} />
        </dd>
        <dt>{text.makeup}</dt>
        <dd>
          <PrivateLessonUsage used={lesson.makeupUsed} />
        </dd>
        <dt>{text.monthlyFee}</dt>
        <dd>{privateLessonAdmin.won(lesson.monthlyFee)}</dd>
      </dl>
      <p className="admin-callout admin-callout--info">
        <strong>{text.resetTitle}</strong>
        <br />
        {text.resets.join(' · ')}
        <br />
        {text.next(lesson.cycleNumber + 1)}
      </p>
      <div className="admin-form__actions">
        <button type="button" className="admin-form__button admin-form__button--ghost" onClick={onCancel}>
          {text.cancel}
        </button>
        <button type="button" className="admin-form__button admin-form__button--blue" disabled={busy} onClick={onConfirm}>
          {busy ? text.saving : text.confirm}
        </button>
      </div>
    </div>
  )
}

export default PrivateLessonDoneConfirm
