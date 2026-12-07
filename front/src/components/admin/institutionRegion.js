import { institutionRegions } from '../../data/attendanceAdminContent'

// 주소 → 기관 지역 추천 (EMP-FR-025). 시 단위(동탄은 화성, 사용자 결정 2026-12-07).
// 카카오 검색 주소는 "경기 용인시 수지구 …" 형식이라 시·도 다음 토큰을, 시·도 없이 "용인시 …"면 첫 토큰을 시로 본다.
// "광주시"만 경기 광주로 보고 광주광역시("광주 북구 …")는 그 외. 운영 DDL(2026-12-institution-region-ddl.sql)과 같은 규칙
const CITY_REGIONS = {
  용인시: 'YONGIN',
  수원시: 'SUWON',
  성남시: 'SEONGNAM',
  화성시: 'HWASEONG',
  오산시: 'OSAN',
  평택시: 'PYEONGTAEK',
  광주시: 'GWANGJU',
}
const GYEONGGI = ['경기', '경기도']

// 지역 탭의 "전체"
export const ALL_REGIONS = 'ALL'

const LABELS = Object.fromEntries(institutionRegions.map((region) => [region.id, region.label]))

// 주소가 비어 있으면 null, 맞추지 못하면 'OTHER'
export function guessRegion(address) {
  const tokens = address.trim().split(/\s+/).filter(Boolean)
  if (tokens.length === 0) return null
  const city = GYEONGGI.includes(tokens[0]) ? tokens[1] : tokens[0]
  return CITY_REGIONS[city] ?? 'OTHER'
}

export function regionLabel(region) {
  return LABELS[region] ?? LABELS.OTHER
}
