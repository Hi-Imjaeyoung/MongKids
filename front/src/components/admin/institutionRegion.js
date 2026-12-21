import { institutionRegions, regionTabs } from '../../data/attendanceAdminContent'

// 주소 → 기관 지역 추천 (EMP-FR-025). 시 단위(동탄은 화성, 사용자 결정 2026-12-07), 용인시는 다음 토큰의 구까지 본다(#156).
// 카카오 검색 주소는 "경기 용인시 수지구 …" 형식이라 시·도 다음 토큰을, 시·도 없이 "용인시 …"면 첫 토큰을 시로 본다.
// "광주시"만 경기 광주로 보고 광주광역시("광주 북구 …")는 그 외. 운영 SQL(2026-12-institution-region-ddl.sql,
// 2026-12-yongin-district-update.sql)과 같은 규칙
const CITY_REGIONS = {
  용인시: 'YONGIN',
  수원시: 'SUWON',
  성남시: 'SEONGNAM',
  화성시: 'HWASEONG',
  오산시: 'OSAN',
  평택시: 'PYEONGTAEK',
  광주시: 'GWANGJU',
}
const YONGIN_DISTRICTS = {
  처인구: 'CHEOIN',
  수지구: 'SUJI',
  기흥구: 'GIHEUNG',
}
const GYEONGGI = ['경기', '경기도']

// 지역 탭의 "전체"
export const ALL_REGIONS = 'ALL'
// 지역 탭의 "용인" (구를 가리지 않고 용인 전체)
export const ALL_YONGIN = 'ALL_YONGIN'

const YONGIN_REGIONS = [...regionTabs.yongin.districts, regionTabs.yongin.unknown].map((region) => region.id)

const LABELS = Object.fromEntries(institutionRegions.map((region) => [region.id, region.label]))

// 주소가 비어 있으면 null, 맞추지 못하면 'OTHER'. 용인시인데 구를 못 찾으면 'YONGIN'(구 미확인)
export function guessRegion(address) {
  const tokens = address.trim().split(/\s+/).filter(Boolean)
  if (tokens.length === 0) return null
  const [city, district] = GYEONGGI.includes(tokens[0]) ? tokens.slice(1) : tokens
  const region = CITY_REGIONS[city] ?? 'OTHER'
  return region === 'YONGIN' ? (YONGIN_DISTRICTS[district] ?? region) : region
}

export function isYongin(region) {
  return YONGIN_REGIONS.includes(region)
}

// 지역 탭에서 고른 값(selected: 지역 id, ALL_REGIONS, ALL_YONGIN)에 기관 지역이 들어가는지
export function inSelectedRegion(selected, region) {
  if (selected === ALL_REGIONS) return true
  return selected === ALL_YONGIN ? isYongin(region) : region === selected
}

export function regionLabel(region) {
  return LABELS[region] ?? LABELS.OTHER
}
