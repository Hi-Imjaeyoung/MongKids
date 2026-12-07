package com.mongkids.domain.attendance.entity;

/**
 * 기관 지역 (EMP-FR-025). 시 단위로 나누고, 관리자 기관 표·미정 수업 배정의 지역 탭 순서는 선언 순서를 따른다.
 * 화면이 주소로 자동 추천한 값을 관리자가 확인해 보낸다 (동탄은 화성, 사용자 결정 2026-12-07).
 */
public enum InstitutionRegion {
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
