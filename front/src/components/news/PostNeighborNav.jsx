import { Link } from 'react-router-dom'
import { newsDetail } from '../../data/newsContent'
import './PostNeighborNav.css'

function Chevron({ direction }) {
  return (
    <svg
      width="24"
      height="24"
      viewBox="0 0 24 24"
      fill="none"
      stroke="currentColor"
      strokeWidth="2.5"
      strokeLinecap="round"
      strokeLinejoin="round"
      aria-hidden="true"
    >
      <path d={direction === 'newer' ? 'M15 5l-7 7 7 7' : 'M9 5l7 7-7 7'} />
    </svg>
  )
}

// 상세 좌우 가운데의 이전(왼쪽, 더 최신 글)·다음(오른쪽, 더 오래된 글) 버튼 (SCR-006, SCR-024, 2026-12-10)
// newer·older: 상세 응답의 이웃 글 { id, title, loginRequired }, 없으면 그쪽 버튼을 숨긴다.
// 비로그인이 최신 4개(FR-012) 밖 글로 가려 하면 이동 대신 로그인 창을 연다
function PostNeighborNav({ newer, older, basePath, member, onLoginClick }) {
  const items = [
    { direction: 'newer', label: newsDetail.newer, post: newer },
    { direction: 'older', label: newsDetail.older, post: older },
  ].filter((item) => item.post)

  if (items.length === 0) return null

  return (
    <nav className="post-neighbor-nav" aria-label={`${newsDetail.newer} · ${newsDetail.older}`}>
      {items.map(({ direction, label, post }) => {
        const className = `post-neighbor-nav__button post-neighbor-nav__button--${direction}`
        const name = newsDetail.neighborLabel(label, post.title)
        if (post.loginRequired && !member) {
          return (
            <button
              key={direction}
              type="button"
              className={className}
              aria-label={`${name}. ${newsDetail.neighborLogin}`}
              title={newsDetail.neighborLogin}
              onClick={onLoginClick}
            >
              <Chevron direction={direction} />
            </button>
          )
        }
        return (
          <Link key={direction} to={`${basePath}/${post.id}`} className={className} aria-label={name} title={name}>
            <Chevron direction={direction} />
          </Link>
        )
      })}
    </nav>
  )
}

export default PostNeighborNav
