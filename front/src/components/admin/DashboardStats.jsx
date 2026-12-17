import { dashboardAdmin } from '../../data/adminContent'
import './DashboardStats.css'

const text = dashboardAdmin.stats

// 월~일 막대. 오늘은 진하게, 오늘 뒤 요일은 빈 칸
function WeekBars({ label, daily, todayIndex }) {
  const max = Math.max(1, ...daily)
  const spoken = daily
    .slice(0, todayIndex + 1)
    .map((value, index) => `${text.weekdays[index]} ${value}`)
    .join(', ')
  return (
    <div className="dashboard-stats__bars" role="img" aria-label={text.barsLabel(label, spoken)}>
      {daily.map((value, index) => (
        <span key={text.weekdays[index]} className="dashboard-stats__bar-cell">
          <span
            className={`dashboard-stats__bar ${index === todayIndex ? 'dashboard-stats__bar--today' : ''}`}
            style={{ height: index > todayIndex ? 0 : `${Math.max(4, Math.round((value / max) * 100))}%` }}
          />
          <span className="dashboard-stats__day">{text.weekdays[index]}</span>
        </span>
      ))}
    </div>
  )
}

function StatTile({ label, value, unit, delta, sub, daily, todayIndex, note }) {
  return (
    <div className="dashboard-stats__tile">
      <p className="dashboard-stats__label">{label}</p>
      <p className="dashboard-stats__value">
        {value.toLocaleString()}
        <span className="dashboard-stats__unit">{unit}</span>
      </p>
      <p className="dashboard-stats__delta">
        <strong>{delta}</strong> {sub}
      </p>
      <WeekBars label={label} daily={daily} todayIndex={todayIndex} />
      {note && <p className="dashboard-stats__note">{note}</p>}
    </div>
  )
}

// 이번 주 현황 (EMP-FR-030): 회원 수·게시물 좋아요·후기 (전체 + 이번 주 요일별 증가), 홈페이지 방문자 (Google Analytics).
// stats: DashboardStatsResponse. 방문자 값이 없으면(연동 전·실패) 그 칸에 안내만 둔다
function DashboardStats({ stats }) {
  const todayIndex = (new Date(`${stats.today}T00:00:00`).getDay() + 6) % 7
  const counts = ['members', 'likes', 'reviews'].map((key) => ({ key, ...text[key], stat: stats[key] }))
  const { visitors } = stats
  return (
    <div className="dashboard-stats">
      {counts.map(({ key, label, unit, sub, stat }) => (
        <StatTile
          key={key}
          label={label}
          value={stat.total}
          unit={unit}
          delta={text.plus(stat.weekTotal)}
          sub={sub}
          daily={stat.daily}
          todayIndex={todayIndex}
        />
      ))}
      {visitors ? (
        <StatTile
          label={text.visitors.label}
          value={visitors.total}
          unit={text.visitors.unit}
          delta={text.change(visitors.total, visitors.previousTotal)}
          sub={text.visitors.sub}
          daily={visitors.daily}
          todayIndex={todayIndex}
          note={text.visitors.source}
        />
      ) : (
        <div className="dashboard-stats__tile dashboard-stats__tile--empty">
          <p className="dashboard-stats__label">{text.visitors.label}</p>
          <p className="dashboard-stats__note">{text.visitors.unavailable}</p>
        </div>
      )}
    </div>
  )
}

export default DashboardStats
