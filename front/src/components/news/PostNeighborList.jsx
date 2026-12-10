import { Link } from 'react-router-dom'
import ImagePlaceholder from '../common/ImagePlaceholder'
import { formatDate } from './postFormat'
import { newsDetail, newsList } from '../../data/newsContent'
import './PostNeighborList.css'

const VISIBLE_COUNT = 3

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
// 비로그인이 최신 4개(FR-012) 밖 글을 누르면 이동 대신 로그인 창을 연다
function PostNeighborList({ post, basePath, member, onLoginClick }) {
  if (!post.newer?.length && !post.older?.length) return null
  const items = pickVisible(post)

  return (
    <section className="post-neighbor" aria-labelledby="post-neighbor-title">
      <h2 id="post-neighbor-title" className="post-neighbor__heading">
        {newsDetail.neighborHeading}
      </h2>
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
    </section>
  )
}

export default PostNeighborList
