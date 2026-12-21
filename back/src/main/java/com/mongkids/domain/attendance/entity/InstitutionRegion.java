package com.mongkids.domain.attendance.entity;

/**
 * 기관 지역 (EMP-FR-025). 시 단위로 나누고 용인만 구까지 나눈다(#156). 화면은 용인을 한 탭으로 묶고 그 아래에서 구를 고른다.
 * 화면이 주소로 자동 추천한 값을 관리자가 확인해 보낸다 (동탄은 화성, 사용자 결정 2026-12-07).
 */
public enum InstitutionRegion {
	// 용인시 처인구·수지구·기흥구
	CHEOIN,
	SUJI,
	GIHEUNG,
	// 용인시인데 구를 모름
	YONGIN,
	SUWON,
	SEONGNAM,
	HWASEONG,
	OSAN,
	PYEONGTAEK,
	// 경기 광주시 (광주광역시는 그 외)
	GWANGJU,
	// 그 밖의 지역
	OTHER
}
