import { useEffect, useState } from 'react'
import { getClassSeries, updateClassSeries } from '../../api/admin'
import { classSessionAdmin, seriesAdmin } from '../../data/attendanceAdminContent'
import AdminModal from './AdminModal'
import SeriesDetail from './SeriesDetail'
import SeriesEditConfirm from './SeriesEditConfirm'
import SeriesEditForm from './SeriesEditForm'
import './AdminForm.css'

// 정기 수업 모달 (EMP-FR-024·026). 정보(detail) → 수정 폼(form) → 바뀔 수업 수 확인(confirm)을 한 모달에서 바꿔 보여 준다.
// startStep: 'detail'(기관 표) 또는 'form'(수업 할당 "정기 수업 수정"). 적용하면 onApplied(result: SeriesEditResponse).
// 입력 중 실수로 닫히지 않게 배경을 눌러도 닫히지 않는다. onClose는 안정된 함수(useCallback)로 넘긴다
function SeriesDialog({ seriesId, staffs, startStep = 'detail', onApplied, onClose }) {
  const [series, setSeries] = useState({ status: 'loading', data: null, error: '' })
  const [step, setStep] = useState(startStep)
  // 수정 폼 입력값과 미리보기
  const [edit, setEdit] = useState({ body: null, preview: null })
  const [busy, setBusy] = useState(false)
  const text = seriesAdmin

  useEffect(() => {
    let ignore = false
    getClassSeries(seriesId)
      .then((data) => {
        if (!ignore) setSeries({ status: 'ready', data, error: '' })
      })
      .catch((error) => {
        if (!ignore) setSeries({ status: 'error', data: null, error: error.message })
      })
    return () => {
      ignore = true
    }
  }, [seriesId])

  const apply = async () => {
    setBusy(true)
    try {
      const result = await updateClassSeries(seriesId, edit.body)
      onApplied(result)
    } catch (error) {
      window.alert(error.message)
    } finally {
      setBusy(false)
    }
  }

  const labels = { detail: text.detail.title, form: text.edit.title, confirm: text.edit.title }
  const data = series.data
  return (
    <AdminModal label={labels[step]} closeLabel={classSessionAdmin.close} closeOnBackdrop={false} onClose={onClose}>
      {series.status === 'loading' && <p className="admin-callout admin-callout--info">{text.edit.loading}</p>}
      {series.status === 'error' && (
        <p className="admin-form__error" role="alert">
          {series.error}
        </p>
      )}
      {data && step === 'detail' && <SeriesDetail series={data} onEdit={() => setStep('form')} onClose={onClose} />}
      {data && step === 'form' && (
        <SeriesEditForm
          series={data}
          staffs={staffs}
          initial={edit.body}
          onPreview={(next) => {
            setEdit(next)
            setStep('confirm')
          }}
          onCancel={startStep === 'detail' ? () => setStep('detail') : onClose}
        />
      )}
      {data && step === 'confirm' && (
        <SeriesEditConfirm
          series={data}
          preview={edit.preview}
          busy={busy}
          onConfirm={apply}
          onBack={() => setStep('form')}
        />
      )}
    </AdminModal>
  )
}

export default SeriesDialog
