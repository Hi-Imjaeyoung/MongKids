import { newsHero } from '../../data/newsContent'
import './NewsHero.css'

// 몽키즈 연구소 소개 히어로(LabHero)와 같은 형태: 왼쪽 정렬, 영문 소제목 (SCR-006, 2026-12-10). 검색창은 없다
function NewsHero() {
  return (
    <section className="news-hero" aria-labelledby="news-hero-title">
      <div className="news-hero__inner container">
        <p className="news-hero__eyebrow">{newsHero.eyebrow}</p>
        <h1 id="news-hero-title" className="news-hero__title">
          {newsHero.title}
        </h1>
        <p className="news-hero__description">{newsHero.description}</p>
      </div>
    </section>
  )
}

export default NewsHero
