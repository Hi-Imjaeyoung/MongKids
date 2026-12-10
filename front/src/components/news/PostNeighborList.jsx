import { Link } from 'react-router-dom'
import ImagePlaceholder from '../common/ImagePlaceholder'
import { formatDate } from './postFormat'
import { newsDetail, newsList } from '../../data/newsContent'
import './PostNeighborList.css'

const VISIBLE_COUNT = 3

function Chevron({ direction }) {
  return (
    <svg
      width="22"
      height="22"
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

// 썸네일 좌우 가운데의 < > 버튼: 바로 앞(더 최신)·뒤(더 오래된) 글로 넘긴다 (2026-12-10). 글이 없으면 자리만 비워 둔다
function NeighborArrow({ direction, target, basePath, member, onLoginClick }) {
  const className = `post-neighbor__arrow post-neighbor__arrow--${direction}`
  if (!target) return <span className={className} aria-hidden="true" />
  const label = `${newsDetail.neighborTags[direction]}: ${target.title}`
  if (target.loginRequired && !member) {
    return (
      <button
        type="button"
        className={className}
        onClick={onLoginClick}
        aria-label={`${label}. ${newsDetail.neighborLogin}`}
        title={newsDetail.neighborLogin}
      >
        <Chevron direction={direction} />
      </button>
    )
  }
  return (
    <Link to={`${basePath}/${target.id}`} className={className} aria-label={label} title={label}>
      <Chevron direction={direction} />
    </Link>
  )
}

// 본문 HTML에서 첫 사진 주소를 꺼낸다 (지금 보는 글 썸네일용, 상세 응답에는 대표 사진 칸이 없다)
function firstImageSrc(html) {
  if (!html) return null
  return new DOMParser().parseFromString(html, 'text/html').querySelector('img[src]')?.getAttribute('src') ?? null
}

// 목록 최신순으로 [더 최신 글…, 지금 글, 더 오래된 글…]을 놓고 지금 글을 가운데에 둔 3개를 고른다.
// 처음·끝 글이면 한쪽에서 더 채워 3개를 유지한다
function pickVisible(post) {
  const newer = [...(post.newer ?? [])].reverse().map((item) => ({ ...item, position: 'newer' }))
  const older = (post.older ?? []).map((item) => ({ ...item, position: 'older' }))
  const current = {
    id: post.id,
    title: post.title,
    thumbnailUrl: firstImageSrc(post.content),
    createdAt: post.createdAt,
    position: 'current',
  }
  const items = [...newer, current, ...older]
  const start = Math.max(0, Math.min(newer.length - 1, items.length - VISIBLE_COUNT))
  return items.slice(start, start + VISIBLE_COUNT)
}

// locked: 비로그인 4개 밖 글이면 썸네일 위에 로그인 안내를 덮는다
function NeighborCardBody({ item, locked = false }) {
  return (
    <>
      <div className={`post-neighbor__thumb ${item.thumbnailUrl ? 'post-neighbor__thumb--photo' : ''}`}>
        {item.thumbnailUrl ? (
          <img className="post-neighbor__image" src={item.thumbnailUrl} alt="" loading="lazy" />
        ) : (
          <ImagePlaceholder label={newsList.imageLabel} />
        )}
        {locked && <span className="post-neighbor__lock">{newsDetail.neighborLogin}</span>}
      </div>
      <span className={`post-neighbor__tag post-neighbor__tag--${item.position}`}>
        {newsDetail.neighborTags[item.position]}
      </span>
      <strong className="post-neighbor__title">{item.title}</strong>
      <span className="post-neighbor__meta">{formatDate(item.createdAt)}</span>
    </>
  )
}

// 게시물 하단 썸네일: 같은 분류에서 지금 글을 가운데에 둔 이전(더 최신)·다음(더 오래된) 글 3개 (SCR-006, SCR-024, 2026-12-10)
// 좌우 < > 버튼으로 바로 앞·뒤 글로 넘긴다. 비로그인이 최신 4개(FR-012) 밖 글을 누르면 이동 대신 로그인 창을 연다
function PostNeighborList({ post, basePath, member, onLoginClick }) {
  if (!post.newer?.length && !post.older?.length) return null
  const items = pickVisible(post)

  return (
    <section className="post-neighbor" aria-labelledby="post-neighbor-title">
      <h2 id="post-neighbor-title" className="post-neighbor__heading">
        {newsDetail.neighborHeading}
      </h2>
      <div className="post-neighbor__body">
        <NeighborArrow
          direction="newer"
          target={post.newer?.[0]}
          basePath={basePath}
          member={member}
          onLoginClick={onLoginClick}
        />
        <ul className="post-neighbor__list">
          {items.map((item) => {
            if (item.position === 'current') {
              return (
                <li key={item.id} className="post-neighbor__item">
                  <div className="post-neighbor__card post-neighbor__card--current" aria-current="page">
                    <NeighborCardBody item={item} />
                  </div>
                </li>
              )
            }
            if (item.loginRequired && !member) {
              return (
                <li key={item.id} className="post-neighbor__item">
                  <button
                    type="button"
                    className="post-neighbor__card post-neighbor__card--locked"
                    onClick={onLoginClick}
                    aria-label={`${item.title}. ${newsDetail.neighborLogin}`}
                  >
                    <NeighborCardBody item={item} locked />
                  </button>
                </li>
              )
            }
            return (
              <li key={item.id} className="post-neighbor__item">
                <Link to={`${basePath}/${item.id}`} className="post-neighbor__card">
                  <NeighborCardBody item={item} />
                </Link>
              </li>
            )
          })}
        </ul>
        <NeighborArrow
          direction="older"
          target={post.older?.[0]}
          basePath={basePath}
          member={member}
          onLoginClick={onLoginClick}
        />
      </div>
    </section>
  )
}

export default PostNeighborList
