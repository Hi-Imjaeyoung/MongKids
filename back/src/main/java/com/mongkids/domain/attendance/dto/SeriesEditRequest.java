package com.mongkids.domain.attendance.dto;

import java.time.LocalDate;

import jakarta.validation.constraints.NotNull;

/**
 * 정기 수업 묶음 수정 (EMP-FR-026). 바꿀 종료일과 담당 직원을 함께 보낸다. 그대로 두는 값은 지금 값을 보낸다.
 *
 * @param lastDate 새 종료일. 늘리면 늘어난 기간 회차를 만들고, 줄이면 그 뒤 회차를 지운다
 * @param staffId  새 담당 직원. null이면 미정
 */
public record SeriesEditRequest(
	@NotNull LocalDate lastDate,
	Long staffId
) {
}
