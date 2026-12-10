package com.mongkids.domain.attendance.dto;

import java.time.LocalDate;

/**
 * 정기 수업 묶음 수정으로 바뀌는(미리보기) 또는 바뀐(수정) 회차 수 (EMP-FR-026).
 * 대상은 오늘 이후 회차뿐이고, 지난 회차는 세지 않는다.
 *
 * @param staffChanged     담당 직원이 바뀌는지
 * @param createCount      늘어난 기간에 새로 만드는 회차
 * @param deleteCount      줄인 종료일 뒤라 지우는 회차
 * @param staffChangeCount 담당 직원이 바뀌는 회차 (한 회만 따로 고친 회차 포함)
 * @param skippedCount     바꿀 회차였지만 수업 시작·종료 기록이나 하루 시작 기록(EMP-FR-020)이 있어 그대로 두는 회차
 */
public record SeriesEditResponse(
	LocalDate lastDate,
	Long staffId,
	String staffName,
	boolean staffChanged,
	long createCount,
	long deleteCount,
	long staffChangeCount,
	long skippedCount
) {
}
