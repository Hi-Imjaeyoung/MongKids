import { useEffect } from 'react'
import { useLocation } from 'react-router-dom'
import { siteMeta } from '../data/seoContent'

// 메타태그가 없으면 생성하고, 있으면 수정
function updateMeta(attribute, key, content) {
  let element = document.querySelector(
    `meta[${attribute}="${key}"]`
  )

  if (!element) {
    element = document.createElement('meta')
    element.setAttribute(attribute, key)
    document.head.appendChild(element)
  }

  element.setAttribute('content', content)
}

// canonical URL 설정
function updateCanonical(url) {
  let element = document.querySelector(
    'link[rel="canonical"]'
  )

  if (!element) {
    element = document.createElement('link')
    element.setAttribute('rel', 'canonical')
    document.head.appendChild(element)
  }

  element.setAttribute('href', url)
}

function usePageMeta(
  title,
  description = siteMeta.description,
  options = {}
) {
  const { pathname } = useLocation()
  const { noindex = false } = options

  useEffect(() => {
    const pageTitle = title
      ? `${title} | ${siteMeta.name}`
      : siteMeta.title

    const normalizedPath =
      pathname === '/'
        ? '/'
        : pathname.replace(/\/+$/, '')

    const pageUrl = `${siteMeta.origin}${normalizedPath}`

    // 페이지 제목
    document.title = pageTitle

    // 검색 결과 설명
    updateMeta('name', 'description', description)

    // 검색 색인 허용 여부
    updateMeta(
      'name',
      'robots',
      noindex ? 'noindex, nofollow' : 'index, follow'
    )

    // 페이지 대표 URL
    updateCanonical(pageUrl)

    // Open Graph
    updateMeta('property', 'og:title', pageTitle)
    updateMeta('property', 'og:description', description)
    updateMeta('property', 'og:url', pageUrl)

    // 페이지 변경 및 컴포넌트 해제 시 초기화
    return () => {
      document.title = siteMeta.title

      updateMeta(
        'name',
        'description',
        siteMeta.description
      )

      updateMeta('name', 'robots', 'index, follow')

      updateCanonical(`${siteMeta.origin}/`)

      updateMeta(
        'property',
        'og:title',
        siteMeta.title
      )

      updateMeta(
        'property',
        'og:description',
        siteMeta.description
      )

      updateMeta(
        'property',
        'og:url',
        `${siteMeta.origin}/`
      )
    }
  }, [title, description, pathname, noindex])
}

export default usePageMeta