package com.mongkids.domain.attendance.dto;

/**
 * 관리자 기록 조회 한 줄 (EMP-FR-003, EMP-FR-004, EMP-FR-011). 수업 정보에 담당 직원과 기관 id(수정 화면용)를 더한다.
 * 직원 미정 수업(EMP-FR-021)은 {@code staffId}·{@code staffName}이 null이다.
 *
 * @param seriesId 반복 등록한 정기 수업 (EMP-FR-024), 묶음 수정(EMP-FR-026)을 열 때 쓴다. 정기 수업 도입 전 수업은 null
 */
public record AdminClassSessionResponse(
	Long staffId,
	String staffName,
	Long institutionId,
	Long seriesId,
	ClassSessionResponse classSession
) {
}
