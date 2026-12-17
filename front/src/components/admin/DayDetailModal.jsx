import { useCallback, useState } from 'react'
import { approveDay, getAdminDays, registerDay, rejectDay } from '../../api/admin'
import { formatRoute } from '../attendance/attendanceFormat'
import { adminPage } from '../../data/adminContent'
import { dayRecordAdmin, workCalendarAdmin } from '../../data/attendanceAdminContent'
import useAdminQuery from '../../pages/useAdminQuery'
import AdminModal from './AdminModal'
import AdminNotice from './AdminNotice'
import DayDetail from './DayDetail'
import DirectStartDialog from './DirectStartDialog'

// 하루 근무 상세(④) 모달 (EMP-FR-020). 근무 캘린더와 대시보드(EMP-SCR-011)에서 함께 쓴다.
// opened: { staffId, date }. 승인·반려·직접 등록 뒤에는 onChanged로 바깥 목록을 다시 부르게 한다
function DayDetailModal({ opened, onClose, onChanged }) {
  const detail = useAdminQuery(getAdminDays, { from: opened.date, to: opened.date, staffId: opened.staffId })
  const selected = detail.loading ? null : detail.data?.[0]
  // registering: 직접 등록할 'start' | 'end'
  const [registering, setRegistering] = useState(null)
  const [busy, setBusy] = useState(false)
  const closeRegister = useCallback(() => setRegistering(null), [setRegistering])

  const process = async (task) => {
    setBusy(true)
    try {
      const updated = await task()
      detail.setData(() => [updated])
      setRegistering(null)
      onChanged?.()
    } catch (error) {
      window.alert(error.message)
    } finally {
      setBusy(false)
    }
  }

  if (selected && registering) {
    return (
      <DirectStartDialog
        type={registering}
        item={selected}
        summary={dayRecordAdmin.route(formatRoute(selected.day), selected.day.classes.length)}
        busy={busy}
        onSubmit={(reason) => process(() => registerDay(selected.staffId, selected.day.date, registering, reason))}
        onClose={closeRegister}
      />
    )
  }

  return (
    <AdminModal label={workCalendarAdmin.detailLabel} closeLabel={workCalendarAdmin.close} onClose={onClose}>
      {selected ? (
        <DayDetail
          key={`${opened.staffId}-${opened.date}-${selected.day.status}`}
          item={selected}
          busy={busy}
          onApprove={(type) => process(() => approveDay(selected.staffId, selected.day.date, type))}
          onReject={(type, reason) => process(() => rejectDay(selected.staffId, selected.day.date, type, reason))}
          onRegister={setRegistering}
        />
      ) : (
        <AdminNotice inline error={Boolean(detail.error)} message={detail.error?.message ?? adminPage.loading} />
      )}
    </AdminModal>
  )
}

export default DayDetailModal
