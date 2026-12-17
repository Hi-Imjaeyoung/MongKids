package com.mongkids.domain.attendance.dto;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;

import jakarta.validation.constraints.Max;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.PositiveOrZero;
import jakarta.validation.constraints.Size;

/**
 * 1:1 수업 등록·기본 정보 수정 요청 (EMP-FR-028). 주 2회 이상이면 요일을 여러 개 고른다.
 * 보호자 요청 사항·강사 참고 사항은 정보 창에서 따로 고친다({@link PrivateLessonDetailsRequest}).
 */
public record PrivateLessonRequest(
	@NotBlank @Size(max = 50) String childName,
	@NotNull Long staffId,
	@NotEmpty Set<DayOfWeek> daysOfWeek,
	@NotNull LocalTime startTime,
	@NotNull LocalTime endTime,
	@NotNull LocalDate startDate,
	@NotNull @PositiveOrZero @Max(100_000_000) Integer monthlyFee
) {
}
