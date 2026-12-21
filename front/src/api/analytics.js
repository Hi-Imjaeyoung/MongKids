// Google Analytics 4 방문 통계 (NFR-007). 측정 ID가 없으면(로컬 등) 스크립트를 불러오지 않는다.
const MEASUREMENT_ID = import.meta.env.VITE_GA_MEASUREMENT_ID
// 개인정보처리방침 시행일(privacyContent.js effectiveDate) 0시(한국 시간) 전에는 수집하지 않는다
const COLLECT_FROM = new Date('2026-12-28T00:00:00+09:00')

// 고객 방문이 아닌 직원용 화면은 세지 않는다 (SCR-014 관리자, EMP-SCR-001 수업 체크)
const EXCLUDED_PATHS = ['/admin', '/attendance']
// 주소의 쿼리는 유입 경로만 보낸다. 검색어 등은 보내지 않는다
const CAMPAIGN_PARAM = /^(utm_\w+|gclid)$/

let loaded = false

function gtag() {
  // gtag.js는 배열이 아닌 arguments 객체만 명령으로 읽는다
  window.dataLayer.push(arguments)
}

function pageLocation(pathname) {
  const url = new URL(pathname, window.location.origin)
  new URLSearchParams(window.location.search).forEach((value, name) => {
    if (CAMPAIGN_PARAM.test(name)) url.searchParams.set(name, value)
  })
  return url.href
}

function load() {
  loaded = true
  window.dataLayer = window.dataLayer || []
  gtag('js', new Date())
  gtag('config', MEASUREMENT_ID, {
    send_page_view: false,
    allow_google_signals: false,
    allow_ad_personalization_signals: false,
  })
  const script = document.createElement('script')
  script.async = true
  script.src = `https://www.googletagmanager.com/gtag/js?id=${MEASUREMENT_ID}`
  document.head.appendChild(script)
}

export function trackPageView(pathname) {
  if (!MEASUREMENT_ID || Date.now() < COLLECT_FROM.getTime()) return
  const excluded = EXCLUDED_PATHS.includes(pathname)
  // 이미 불러온 뒤 직원용 화면으로 옮겨 가면 자동 이벤트(체류 시간 등)도 멈춘다
  window[`ga-disable-${MEASUREMENT_ID}`] = excluded
  if (excluded) return
  const page = { page_location: pageLocation(pathname), page_title: document.title }
  if (!loaded) load()
  gtag('set', page)
  gtag('event', 'page_view', page)
}
