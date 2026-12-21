import { institutionRegions, regionTabs } from '../../data/attendanceAdminContent'
import FilterChips from './FilterChips'
import { ALL_REGIONS, ALL_YONGIN, inSelectedRegion, isYongin } from './institutionRegion'
import './RegionTabs.css'

const otherCities = institutionRegions.filter((region) => !isYongin(region.id))

// 기관 지역 탭 (EMP-FR-025, 기관 표·미정 수업 배정 공용). "전체" + "용인" + 다른 시, 탭마다 수.
// "용인"을 고르면 아래에 구 버튼 줄이 나온다 (#156).
// regions: 항목마다의 지역 id 목록(수 세기용), value: 지역 id, ALL_REGIONS 또는 ALL_YONGIN, onChange(id)
function RegionTabs({ regions, value, onChange }) {
  const { yongin } = regionTabs
  const countOf = (id) => regions.filter((region) => inSelectedRegion(id, region)).length
  const option = (id, label) => ({ id, label: regionTabs.withCount(label, countOf(id)) })
  const yonginSelected = value === ALL_YONGIN || isYongin(value)
  const showUnknown = value === yongin.unknown.id || countOf(yongin.unknown.id) > 0
  const districts = showUnknown ? [...yongin.districts, yongin.unknown] : yongin.districts

  return (
    <div className="region-tabs">
      <FilterChips
        label={regionTabs.label}
        options={[
          option(ALL_REGIONS, regionTabs.all),
          option(ALL_YONGIN, yongin.label),
          ...otherCities.map((region) => option(region.id, region.label)),
        ]}
        value={yonginSelected ? ALL_YONGIN : value}
        onChange={onChange}
      />
      {yonginSelected && (
        <div className="region-tabs__districts">
          <FilterChips
            label={yongin.districtsLabel}
            options={[
              option(ALL_YONGIN, regionTabs.all),
              ...districts.map((district) => option(district.id, district.label)),
            ]}
            value={value}
            onChange={onChange}
          />
        </div>
      )}
    </div>
  )
}

export default RegionTabs
