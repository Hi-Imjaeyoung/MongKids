import { useMemo, useState } from 'react'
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
      <path d={direction === 'prev' ? 'M15 5l-7 7 7 7' : 'M9 5l7 7-7 7'} />
    </svg>
  )
}

// 본문 HTML에서 첫 사진 주소를 꺼낸다 (지금 보는 글 썸네일용, 상세 응답에는 대표 사진 칸이 없다)
function firstImageSrc(html) {
  if (!html) return null
  return new DOMParser().parseFromString(html, 'text/html').querySelector('img[src]')?.getAttribute('src') ?? null
}

// 목록 최신순으로 [더 최신 글…, 지금 글, 더 오래된 글…]을 늘어놓는다. currentIndex는 지금 글 위치
function buildItems(post) {
  const newer = [...(post.newer ?? [])].reverse().map((item) => ({ ...item, position: 'newer' }))
  const older = (post.older ?? []).map((item) => ({ ...item, position: 'older' }))
  const current = {
    id: post.id,
    title: post.title,
    thumbnailUrl: firstImageSrc(post.content),
    createdAt: post.createdAt,
    position: 'current',
  }
  return { items: [...newer, current, ...older], currentIndex: newer.length }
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

function NeighborCard({ item, basePath, member, onLoginClick }) {
  if (item.position === 'current') {
    return (
      <div className="post-neighbor__card post-neighbor__card--current" aria-current="page">
        <NeighborCardBody item={item} />
      </div>
    )
  }
  if (item.loginRequired && !member) {
    return (
      <button
        type="button"
        className="post-neighbor__card post-neighbor__card--locked"
        onClick={onLoginClick}
        aria-label={`${item.title}. ${newsDetail.neighborLogin}`}
      >
        <NeighborCardBody item={item} locked />
      </button>
    )
  }
  return (
    <Link to={`${basePath}/${item.id}`} className="post-neighbor__card">
      <NeighborCardBody item={item} />
    </Link>
  )
}

// 게시물 하단 썸네일 슬라이드 (SCR-006, SCR-024, 2026-12-10): 같은 분류에서 지금 글을 가운데에 둔 3개를 먼저 보여 주고,
// 좌우 < > 로 썸네일 줄만 1칸씩 넘겨 앞뒤 최대 5개씩 둘러본다(페이지 이동 없음, 자동 전환 없음 NFR-003).
// 글로 이동하려면 카드를 누른다. 비로그인이 최신 4개(FR-012) 밖 글을 누르면 이동 대신 로그인 창을 연다.
// 글이 바뀌면 처음 위치로 돌아가도록 부모가 key={post.id}로 다시 그린다
function PostNeighborList({ post, basePath, member, onLoginClick }) {
  const { items, currentIndex } = useMemo(() => buildItems(post), [post])
  const maxStart = Math.max(0, items.length - VISIBLE_COUNT)
  const [start, setStart] = useState(() => Math.max(0, Math.min(currentIndex - 1, maxStart)))

  if (items.length < 2) return null

  const canPrev = start > 0
  const canNext = start < maxStart

  return (
    <section className="post-neighbor" aria-labelledby="post-neighbor-title">
      <h2 id="post-neighbor-title" className="post-neighbor__heading">
        {newsDetail.neighborHeading}
      </h2>
      <div className="post-neighbor__body">
        <button
          type="button"
          className="post-neighbor__arrow"
          onClick={() => setStart(start - 1)}
          disabled={!canPrev}
          aria-label={newsDetail.neighborSlidePrev}
        >
          <Chevron direction="prev" />
        </button>
        <div className="post-neighbor__viewport">
          <ul className="post-neighbor__list" style={{ '--post-neighbor-start': start }}>
            {items.map((item, index) => {
              const visible = index >= start && index < start + VISIBLE_COUNT
              // 화면 밖 카드는 키보드·스크린리더에서 건너뛴다
              return (
                <li key={item.id} className="post-neighbor__item" inert={!visible}>
                  <NeighborCard item={item} basePath={basePath} member={member} onLoginClick={onLoginClick} />
                </li>
              )
            })}
          </ul>
        </div>
        <button
          type="button"
          className="post-neighbor__arrow"
          onClick={() => setStart(start + 1)}
          disabled={!canNext}
          aria-label={newsDetail.neighborSlideNext}
        >
          <Chevron direction="next" />
        </button>
      </div>
    </section>
  )
}

export default PostNeighborList
