import { useCallback, useState } from 'react'
import {
  changePrivateLessonDetails,
  completePrivateLessonPayment,
  correctPrivateLessonCount,
  createPrivateLesson,
  deletePrivateLesson,
  endPrivateLesson,
  getPrivateLessons,
  updatePrivateLesson,
} from '../../api/admin'
import AdminModal from '../../components/admin/AdminModal'
import AdminQueryBody from '../../components/admin/AdminQueryBody'
import AdminSection from '../../components/admin/AdminSection'
import FilterChips from '../../components/admin/FilterChips'
import PrivateLessonDoneConfirm from '../../components/admin/PrivateLessonDoneConfirm'
import PrivateLessonForm from '../../components/admin/PrivateLessonForm'
import PrivateLessonInfo from '../../components/admin/PrivateLessonInfo'
import PrivateLessonTable from '../../components/admin/PrivateLessonTable'
import { toIsoDate } from '../../components/admin/attendanceAdminFormat'
import { privateLessonAdmin } from '../../data/attendanceAdminContent'
import useAdminQuery from '../useAdminQuery'
import useAttendanceOptions from './useAttendanceOptions'
import '../../components/admin/AdminForm.css'
import './PrivateLessonsTab.css'

const NO_PARAMS = {}
const CLOSED = { type: null, id: null }

// 1:1 수업관리 (EMP-SCR-010 12-17 초안, EMP-FR-028). 근태 수업 할당과 따로 등록한다.
// 모달: 'new'(등록) · 'edit'(기본 정보 수정) · 'info'(아이 정보, 메모·교구 대여·보강) · 'pay'(입금 문자 완료 확인).
// 입력이 있는 모달은 배경을 눌러도 닫히지 않는다. 고친 결과는 서버 목록 순서(입금 필요 먼저)를 따르려고 다시 불러온다
function PrivateLessonsTab() {
  const text = privateLessonAdmin
  const lessons = useAdminQuery(getPrivateLessons, NO_PARAMS)
  const { staffs } = useAttendanceOptions()
  const [modal, setModal] = useState(CLOSED)
  const [busy, setBusy] = useState(false)
  // 체크 칸으로 회차를 고치는 중인 수업
  const [countingId, setCountingId] = useState(null)

  const target = lessons.data?.find((lesson) => lesson.id === modal.id) ?? null
  const close = useCallback(() => setModal(CLOSED), [])
  const openModal = (type, lesson = null) => setModal({ type, id: lesson?.id ?? null })

  const run = async (action) => {
    setBusy(true)
    try {
      await action()
      close()
      lessons.reload()
    } catch (error) {
      window.alert(error.message)
    } finally {
      setBusy(false)
    }
  }

  const save = (body) => run(() => (target ? updatePrivateLesson(target.id, body) : createPrivateLesson(body)))
  const saveDetails = (body) => run(() => changePrivateLessonDetails(target.id, body))
  const pay = () => run(() => completePrivateLessonPayment(target.id))
  const remove = () => {
    if (!window.confirm(text.form.removeConfirm(target.childName))) return
    run(() => deletePrivateLesson(target.id))
  }
  const end = () => {
    if (!window.confirm(text.form.endConfirm(target.childName))) return
    run(() => endPrivateLesson(target.id))
  }

  const correctCount = async (lesson, count) => {
    setCountingId(lesson.id)
    try {
      const saved = await correctPrivateLessonCount(lesson.id, count)
      lessons.setData((current) => current.map((item) => (item.id === saved.id ? saved : item)))
    } catch (error) {
      window.alert(error.message)
    } finally {
      setCountingId(null)
    }
  }

  const open = modal.type === 'new' || target !== null
  const labels = {
    new: text.form.createTitle,
    edit: target && text.form.editTitle(target.childName),
    info: target && text.info.title(target.childName),
    pay: target && text.done.title(target.childName),
  }

  return (
    <AdminSection
      title={text.title}
      toolbar={
        <div className="private-lessons__bar">
          <div className="private-lessons__filter">
            {/* 분류 탭은 지금 "전체" 하나. 입금 문자 필요는 목록 맨 위로 정렬해 따로 거르지 않는다 (2026-12-17) */}
            <FilterChips
              label={text.filterLabel}
              options={[{ id: 'ALL', label: text.all(lessons.data?.length ?? 0) }]}
              value="ALL"
              onChange={() => {}}
            />
            <span className="private-lessons__hint">{text.sortHint}</span>
          </div>
          <button type="button" className="admin-form__button admin-form__button--dark" onClick={() => openModal('new')}>
            {text.add}
          </button>
        </div>
      }
    >
      <AdminQueryBody query={lessons} empty={text.empty}>
        {(items) => (
          <PrivateLessonTable
            lessons={items}
            busyId={countingId}
            onOpenInfo={(lesson) => openModal('info', lesson)}
            onCorrectCount={correctCount}
            onPay={(lesson) => openModal('pay', lesson)}
          />
        )}
      </AdminQueryBody>
      {open && (
        <AdminModal
          label={labels[modal.type]}
          closeLabel={text.close}
          closeOnBackdrop={modal.type === 'pay'}
          onClose={close}
        >
          {(modal.type === 'new' || modal.type === 'edit') && (
            <PrivateLessonForm
              key={modal.id ?? 'new'}
              lesson={target}
              staffs={staffs}
              defaultDate={toIsoDate(new Date())}
              busy={busy}
              onSave={save}
              onEnd={end}
              onDelete={remove}
              onCancel={target ? () => openModal('info', target) : close}
            />
          )}
          {modal.type === 'info' && (
            <PrivateLessonInfo
              key={target.id}
              lesson={target}
              busy={busy}
              onSave={saveDetails}
              onEdit={() => openModal('edit', target)}
              onClose={close}
            />
          )}
          {modal.type === 'pay' && (
            <PrivateLessonDoneConfirm lesson={target} busy={busy} onConfirm={pay} onCancel={close} />
          )}
        </AdminModal>
      )}
    </AdminSection>
  )
}

export default PrivateLessonsTab
