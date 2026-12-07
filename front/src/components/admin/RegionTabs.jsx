import { institutionRegions, regionTabs } from '../../data/attendanceAdminContent'
import FilterChips from './FilterChips'
import { ALL_REGIONS } from './institutionRegion'

// 기관 지역 탭 (EMP-FR-025, 기관 표·미정 수업 배정 공용). "전체" + 지역 8개, 탭마다 수.
// regions: 항목마다의 지역 id 목록(수 세기용), value: 지역 id 또는 ALL_REGIONS, onChange(id)
function RegionTabs({ regions, value, onChange }) {
  const counts = regions.reduce((acc, region) => ({ ...acc, [region]: (acc[region] ?? 0) + 1 }), {})
  const options = [
    { id: ALL_REGIONS, label: regionTabs.withCount(regionTabs.all, regions.length) },
    ...institutionRegions.map((region) => ({
      id: region.id,
      label: regionTabs.withCount(region.label, counts[region.id] ?? 0),
    })),
  ]
  return <FilterChips label={regionTabs.label} options={options} value={value} onChange={onChange} />
}

export default RegionTabs
