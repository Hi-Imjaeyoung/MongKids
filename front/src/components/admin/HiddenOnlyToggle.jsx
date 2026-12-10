import { reviewAdmin } from '../../data/adminContent'
import './HiddenOnlyToggle.css'

// "숨긴 후기만 보기" 체크박스 (FR-021). label을 주면 다른 목록 거르기에도 쓴다 (FR-022 "전화번호 없는 회원도 보기")
function HiddenOnlyToggle({ checked, onChange, label = reviewAdmin.hiddenOnly }) {
  return (
    <label className="hidden-only-toggle">
      <input
        type="checkbox"
        className="hidden-only-toggle__input"
        checked={checked}
        onChange={(event) => onChange(event.target.checked)}
      />
      {label}
    </label>
  )
}

export default HiddenOnlyToggle
