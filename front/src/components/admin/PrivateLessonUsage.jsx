import { privateLessonAdmin } from '../../data/attendanceAdminContent'
import './PrivateLessonUsage.css'

// 교구 대여·보강(월 1회) 사용 배지: 사용 가능(빈 체크 칸 모양) / 사용함(체크된 칸 모양). 바꾸기는 정보 창에서
function PrivateLessonUsage({ used }) {
  return (
    <span className={`lesson-usage ${used ? 'lesson-usage--used' : ''}`}>
      {used ? privateLessonAdmin.used : privateLessonAdmin.available}
    </span>
  )
}

export default PrivateLessonUsage
