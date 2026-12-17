package com.mongkids.domain.attendance.dto;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;

/**
 * 체크 칸을 눌러 고친 이번 주기 진행 회차 (EMP-FR-028, 휴강·추가 수업 보정).
 */
public record PrivateLessonCountRequest(
	@NotNull @PositiveOrZero @Max(30) Integer count
) {
}
