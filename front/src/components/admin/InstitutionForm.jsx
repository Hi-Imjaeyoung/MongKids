import { useEffect, useState } from 'react'
import { institutionAdmin, institutionRegions } from '../../data/attendanceAdminContent'
import InstitutionMap from './InstitutionMap'
import { guessRegion } from './institutionRegion'
import { loadKakaoMaps, searchAddress, searchPlaces } from './kakaoMap'
import './AdminForm.css'
import './InstitutionForm.css'

function toNumber(value) {
  return value === '' || value === null ? null : Number(value)
}

// 기관 등록·수정 (EMP-FR-012). 기관명(키워드)이나 주소로 찾기 → 지도에서 핀 보정 → 위도·경도 확인 후 저장.
// 지도를 못 불러오면(키 없음·실패) 위도·경도를 직접 입력한다.
// 지역(EMP-FR-025)은 주소가 바뀔 때마다 주소로 추천해 골라 두고, 관리자가 직접 바꾼 뒤에는 덮어쓰지 않는다.
// institution이 null이면 새 기관. onSave(body), onDelete()(삭제 확인으로 넘어감), onCancel(). 부모가 key로 폼을 새로 만든다
function InstitutionForm({ institution, busy, onSave, onDelete, onCancel }) {
  const [form, setForm] = useState(() => ({
    name: institution?.name ?? '',
    address: institution?.address ?? '',
    latitude: institution ? String(institution.latitude) : '',
    longitude: institution ? String(institution.longitude) : '',
    region: institution?.region ?? '',
  }))
  // 관리자가 지역을 직접 고르면 true. 그 뒤로는 주소가 바뀌어도 추천하지 않는다
  const [regionPicked, setRegionPicked] = useState(false)
  // 지금 지역이 주소로 추천한 값이면 true (안내 문구 표시)
  const [regionGuessed, setRegionGuessed] = useState(false)
  const [map, setMap] = useState({ status: 'loading', maps: null })
  const [searching, setSearching] = useState(false)
  // 기관명 검색: keyword 입력값, places 결과(null이면 목록을 닫은 상태)
  const [keyword, setKeyword] = useState('')
  const [places, setPlaces] = useState(null)
  const [error, setError] = useState('')
  const text = institutionAdmin

  useEffect(() => {
    let ignore = false
    loadKakaoMaps()
      .then((maps) => {
        if (!ignore) setMap({ status: 'ready', maps })
      })
      .catch((loadError) => {
        if (!ignore) setMap({ status: loadError.message === 'NO_KEY' ? 'noKey' : 'error', maps: null })
      })
    return () => {
      ignore = true
    }
  }, [])

  const change = (patch) => {
    const next = { ...patch }
    if (patch.address !== undefined && !regionPicked) {
      next.region = guessRegion(patch.address) ?? ''
      setRegionGuessed(next.region !== '')
    }
    setForm((current) => ({ ...current, ...next }))
    setError('')
  }

  const pickRegion = (region) => {
    setRegionPicked(true)
    setRegionGuessed(false)
    change({ region })
  }

  const search = async () => {
    if (!map.maps || !form.address.trim()) return
    setSearching(true)
    const found = await searchAddress(map.maps, form.address.trim())
    setSearching(false)
    if (!found) {
      setError(text.notFound)
      return
    }
    change({ latitude: String(found.latitude), longitude: String(found.longitude) })
  }

  // 기관명으로 장소를 찾는다. 결과가 없으면 입력값을 주소로 보고 한 번 더 찾는다
  const searchByKeyword = async () => {
    const query = keyword.trim()
    if (!map.maps || !query) return
    setSearching(true)
    setError('')
    const found = await searchPlaces(map.maps, query)
    if (found.length > 0) {
      setSearching(false)
      setPlaces(found)
      return
    }
    const byAddress = await searchAddress(map.maps, query)
    setSearching(false)
    setPlaces(null)
    if (!byAddress) {
      setError(text.placeNotFound)
      return
    }
    change({ address: query, latitude: String(byAddress.latitude), longitude: String(byAddress.longitude) })
  }

  const pickPlace = (place) => {
    change({
      name: form.name.trim() ? form.name : place.name,
      address: place.address,
      latitude: String(place.latitude),
      longitude: String(place.longitude),
    })
    setPlaces(null)
  }

  const submit = (event) => {
    event.preventDefault()
    const latitude = toNumber(form.latitude)
    const longitude = toNumber(form.longitude)
    if (latitude === null || longitude === null || Number.isNaN(latitude) || Number.isNaN(longitude)) {
      setError(text.needLocation)
      return
    }
    if (!form.region) {
      setError(text.needRegion)
      return
    }
    onSave({ name: form.name.trim(), address: form.address.trim(), latitude, longitude, region: form.region })
  }

  const mapReady = map.status === 'ready'
  const title = institution ? text.editTitle(institution.name) : text.createTitle

  return (
    <form className="admin-card institution-form" aria-label={title} onSubmit={submit}>
      <div className="admin-card__head">
        <h2 className="admin-card__title">{title}</h2>
        {institution && <span className="admin-card__sub">{text.assigned(institution.classSessionCount)}</span>}
      </div>

      {mapReady && (
        <div className="admin-form__field">
          <label className="admin-form__label" htmlFor="institution-keyword">
            {text.placeSearch}
          </label>
          <div className="institution-form__search">
            <input
              id="institution-keyword"
              className="admin-form__input"
              type="search"
              maxLength={100}
              placeholder={text.placePlaceholder}
              value={keyword}
              onChange={(event) => setKeyword(event.target.value)}
              onKeyDown={(event) => {
                if (event.key === 'Enter') {
                  event.preventDefault()
                  searchByKeyword()
                }
              }}
            />
            <button
              type="button"
              className="admin-form__button admin-form__button--dark"
              disabled={searching || !keyword.trim()}
              onClick={searchByKeyword}
            >
              {searching ? text.searching : text.placeSearchButton}
            </button>
          </div>
          {places && (
            <div className="institution-form__places">
              <p className="admin-form__hint">
                {text.placeResults(places.length)} · {text.placeHint}
              </p>
              <ul className="institution-form__place-list">
                {places.map((place) => (
                  <li key={place.id}>
                    <button
                      type="button"
                      className="institution-form__place"
                      aria-label={text.placeSelect(place.name, place.address)}
                      onClick={() => pickPlace(place)}
                    >
                      <span className="institution-form__place-head">
                        <strong className="institution-form__place-name">{place.name}</strong>
                        {place.category && <span className="institution-form__place-category">{place.category}</span>}
                      </span>
                      <span className="institution-form__place-address">{place.address}</span>
                    </button>
                  </li>
                ))}
              </ul>
            </div>
          )}
        </div>
      )}

      <div className="admin-form__field">
        <label className="admin-form__label" htmlFor="institution-name">
          {text.name}
        </label>
        <input
          id="institution-name"
          className="admin-form__input"
          required
          maxLength={100}
          value={form.name}
          onChange={(event) => change({ name: event.target.value })}
        />
      </div>
      <div className="admin-form__field">
        <label className="admin-form__label" htmlFor="institution-address">
          {text.address}
        </label>
        <div className="institution-form__search">
          <input
            id="institution-address"
            className="admin-form__input"
            required
            maxLength={255}
            value={form.address}
            onChange={(event) => change({ address: event.target.value })}
            onKeyDown={(event) => {
              if (event.key === 'Enter' && mapReady) {
                event.preventDefault()
                search()
              }
            }}
          />
          {mapReady && (
            <button
              type="button"
              className="admin-form__button admin-form__button--dark"
              disabled={searching || !form.address.trim()}
              onClick={search}
            >
              {searching ? text.searching : text.search}
            </button>
          )}
        </div>
      </div>

      <div className="admin-form__field institution-form__region">
        <label className="admin-form__label" htmlFor="institution-region">
          {text.region}
        </label>
        <select
          id="institution-region"
          className="admin-form__input"
          required
          value={form.region}
          onChange={(event) => pickRegion(event.target.value)}
        >
          <option value="" disabled>
            {text.regionPlaceholder}
          </option>
          {institutionRegions.map((region) => (
            <option key={region.id} value={region.id}>
              {region.label}
            </option>
          ))}
        </select>
        {regionGuessed && <p className="admin-form__hint">{text.regionHint}</p>}
      </div>

      {mapReady ? (
        <InstitutionMap
          maps={map.maps}
          latitude={toNumber(form.latitude)}
          longitude={toNumber(form.longitude)}
          onMove={(latitude, longitude) => change({ latitude: String(latitude), longitude: String(longitude) })}
        />
      ) : (
        <p className={`admin-callout ${map.status === 'loading' ? 'admin-callout--info' : 'admin-callout--warn'}`}>
          {map.status === 'loading' ? text.mapLoading : map.status === 'noKey' ? text.mapNoKey : text.mapUnavailable}
        </p>
      )}

      <div className="admin-form__pair">
        <div className="admin-form__field">
          <label className="admin-form__label" htmlFor="institution-latitude">
            {text.latitude}
          </label>
          <input
            id="institution-latitude"
            className="admin-form__input"
            type="number"
            step="0.000001"
            min="-90"
            max="90"
            readOnly={mapReady}
            value={form.latitude}
            onChange={(event) => change({ latitude: event.target.value })}
          />
        </div>
        <div className="admin-form__field">
          <label className="admin-form__label" htmlFor="institution-longitude">
            {text.longitude}
          </label>
          <input
            id="institution-longitude"
            className="admin-form__input"
            type="number"
            step="0.000001"
            min="-180"
            max="180"
            readOnly={mapReady}
            value={form.longitude}
            onChange={(event) => change({ longitude: event.target.value })}
          />
        </div>
      </div>

      <p className="admin-callout admin-callout--warn">{text.warning}</p>
      {institution && <p className="admin-callout admin-callout--info">{text.editInfo}</p>}
      {error && (
        <p className="admin-form__error" role="alert">
          {error}
        </p>
      )}

      <div className="admin-form__actions">
        {institution && (
          <button
            type="button"
            className="admin-form__button admin-form__button--danger institution-form__delete"
            disabled={busy}
            onClick={onDelete}
          >
            {text.delete}
          </button>
        )}
        <button type="button" className="admin-form__button admin-form__button--ghost" onClick={onCancel}>
          {text.cancel}
        </button>
        <button type="submit" className="admin-form__button admin-form__button--dark" disabled={busy}>
          {text.save}
        </button>
      </div>
    </form>
  )
}

export default InstitutionForm
