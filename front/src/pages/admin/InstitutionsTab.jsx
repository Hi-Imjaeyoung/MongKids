import { useCallback, useState } from 'react'
import {
  createClassSessions,
  createInstitution,
  deleteInstitution,
  getInstitutions,
  updateInstitution,
} from '../../api/admin'
import AdminModal from '../../components/admin/AdminModal'
import AdminQueryBody from '../../components/admin/AdminQueryBody'
import AdminSection from '../../components/admin/AdminSection'
import ClassSessionForm from '../../components/admin/ClassSessionForm'
import InstitutionDeleteConfirm from '../../components/admin/InstitutionDeleteConfirm'
import InstitutionForm from '../../components/admin/InstitutionForm'
import InstitutionList from '../../components/admin/InstitutionList'
import SeriesDialog from '../../components/admin/SeriesDialog'
import { toIsoDate } from '../../components/admin/attendanceAdminFormat'
import { classSessionAdmin, institutionAdmin, seriesAdmin } from '../../data/attendanceAdminContent'
import useAdminQuery from '../useAdminQuery'
import useAttendanceOptions from './useAttendanceOptions'
import '../../components/admin/AdminForm.css'

const NO_PARAMS = {}
const CLOSED = { type: null, id: null }

const sortByName = (items) => [...items].sort((a, b) => a.name.localeCompare(b.name, 'ko') || a.id - b.id)

// 기관 (EMP-FR-012, EMP-SCR-006 11-18 초안 "기관 (표 형태 목록)"). 표의 줄마다 수업 추가·수정·삭제를 모달로 연다.
// 모달은 입력 중 실수로 닫히지 않게 배경을 눌러도 닫히지 않는다(닫기·취소 버튼과 Esc만).
// 수정 폼에서 삭제를 누르면 같은 모달이 삭제 확인으로 바뀌고 "돌아가기"로 폼에 돌아간다.
// 정기 수업 칸을 누르면 정기 수업 정보 모달을 열고, 그 안에서 기간·담당 직원을 고친다 (EMP-FR-026)
function InstitutionsTab() {
  const today = toIsoDate(new Date())
  const institutions = useAdminQuery(getInstitutions, NO_PARAMS)
  const { staffs } = useAttendanceOptions()
  // type: 'new'(새 기관) · 'edit'(수정) · 'delete'(삭제 확인) · 'addClass'(수업 추가). fromForm: 수정 폼에서 삭제로 넘어옴
  const [modal, setModal] = useState(CLOSED)
  const [busy, setBusy] = useState(false)
  const [message, setMessage] = useState('')
  // 정기 수업 정보 모달(EMP-SCR-006)을 연 정기 수업 id
  const [seriesId, setSeriesId] = useState(null)
  const closeSeries = useCallback(() => setSeriesId(null), [])
  const openSeries = (id) => {
    setMessage('')
    setSeriesId(id)
  }
  const seriesApplied = (result) => {
    setSeriesId(null)
    setMessage(seriesAdmin.edit.done(result))
    institutions.reload()
  }

  const target = institutions.data?.find((institution) => institution.id === modal.id) ?? null
  const close = useCallback(() => setModal(CLOSED), [])
  const openModal = (type, institution = null, fromForm = false) => {
    setMessage('')
    setModal({ type, id: institution?.id ?? null, fromForm })
  }

  const run = async (action) => {
    setBusy(true)
    try {
      await action()
      close()
    } catch (error) {
      window.alert(error.message)
    } finally {
      setBusy(false)
    }
  }

  const save = (body) =>
    run(async () => {
      const saved = target ? await updateInstitution(target.id, body) : await createInstitution(body)
      // 서버 목록처럼 기관 이름 가나다순을 유지한다 (EMP-FR-025)
      institutions.setData((current) =>
        sortByName(target ? current.map((item) => (item.id === saved.id ? saved : item)) : [...current, saved]),
      )
    })

  const remove = () =>
    run(async () => {
      await deleteInstitution(target.id)
      institutions.setData((current) => current.filter((item) => item.id !== target.id))
    })

  const addClasses = (body) =>
    run(async () => {
      const created = await createClassSessions(body)
      setMessage(classSessionAdmin.created(created.length))
      institutions.reload()
    })

  const open = modal.type === 'new' || target !== null
  const addButton = (
    <button type="button" className="admin-form__button institution-list__add" onClick={() => openModal('new')}>
      {institutionAdmin.add}
    </button>
  )
  // 새 기관 등록 버튼은 기관 표의 찾기 줄 오른쪽 끝에 둔다. 표가 없을 때(빈 목록·오류)만 위 필터 줄에 둔다
  const listShown = institutions.data?.length > 0
  const labels = {
    new: institutionAdmin.createTitle,
    edit: target && institutionAdmin.editTitle(target.name),
    delete: target && institutionAdmin.deleteDialog.title(target.name),
    addClass: target && institutionAdmin.addClassTitle(target.name),
  }

  return (
    <AdminSection
      title={institutionAdmin.title}
      toolbar={listShown ? null : addButton}
    >
      {message && (
        <p className="admin-callout admin-callout--info" role="status">
          {message}
        </p>
      )}
      <AdminQueryBody query={institutions} empty={institutionAdmin.empty}>
        {(items) => (
          <InstitutionList
            institutions={items}
            selectedId={open ? modal.id : null}
            addButton={addButton}
            onAddClass={(item) => openModal('addClass', item)}
            onEdit={(item) => openModal('edit', item)}
            onDelete={(item) => openModal('delete', item)}
            onOpenSeries={openSeries}
          />
        )}
      </AdminQueryBody>
      {seriesId && (
        <SeriesDialog seriesId={seriesId} staffs={staffs} onApplied={seriesApplied} onClose={closeSeries} />
      )}
      {open && (
        <AdminModal
          wide={modal.type === 'new' || modal.type === 'edit'}
          label={labels[modal.type]}
          closeLabel={institutionAdmin.close}
          closeOnBackdrop={false}
          onClose={close}
        >
          {modal.type === 'delete' && (
            <InstitutionDeleteConfirm
              institution={target}
              busy={busy}
              fromForm={modal.fromForm}
              onConfirm={remove}
              onCancel={modal.fromForm ? () => openModal('edit', target) : close}
            />
          )}
          {modal.type === 'addClass' && (
            <ClassSessionForm
              key={target.id}
              institutions={institutions.data}
              staffs={staffs}
              editing={null}
              defaultDate={today}
              defaultInstitutionId={target.id}
              busy={busy}
              onCreate={addClasses}
            />
          )}
          {(modal.type === 'new' || modal.type === 'edit') && (
            <InstitutionForm
              key={modal.id ?? 'new'}
              institution={target}
              busy={busy}
              onSave={save}
              onDelete={() => openModal('delete', target, true)}
              onCancel={close}
            />
          )}
        </AdminModal>
      )}
    </AdminSection>
  )
}

export default InstitutionsTab
