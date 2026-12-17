package com.mongkids.domain.attendance.dto;

import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/**
 * 1:1 수업 정보 창에서 고치는 메모와 이번 주기 교구 대여·보강 사용 여부 (EMP-FR-028).
 */
public record PrivateLessonDetailsRequest(
	@Size(max = 1000) String parentRequest,
	@Size(max = 1000) String instructorNote,
	@NotNull Boolean materialRentalUsed,
	@NotNull Boolean makeupUsed
) {
}
