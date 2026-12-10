package com.mongkids.domain.attendance.dto;

import jakarta.validation.constraints.NotNull;

/**
 * 정기 수업의 오늘 이후 미정 회차를 직원 한 명에게 배정 (EMP-FR-022).
 *
 * @param warningsAcknowledged 배정 불가 사유(시간 겹침·이동 시간 부족) 경고를 관리자가 확인했는지.
 *                             사유가 있는 직원은 true여야 배정하고, 이때는 시간 겹침도 허용한다 (사용자 결정 2026-12-07)
 */
public record SeriesStaffAssignRequest(
	@NotNull Long staffId,
	boolean warningsAcknowledged
) {
}
