package com.mongkids.domain.attendance.dto;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;

import com.mongkids.domain.attendance.entity.ClassStartMethod;
import com.mongkids.domain.attendance.entity.ClassType;
import com.mongkids.domain.attendance.entity.ClassStartStatus;

/**
 * 관리자 근무 캘린더 (EMP-FR-017, EMP-SCR-006). 기간 안에 수업이 있는 직원만 이름순으로 담는다.
 * 근무 시간은 계산하지 않고 수업 횟수만 집계한다. {@code unassigned}는 직원 미정 수업이 있는 날(EMP-FR-021),
 * {@code rentals}는 교구 대여가 있는 날(EMP-FR-004)이다. 교구 대여는 직원이 없어 직원별 수업 수에 넣지 않는다.
 */
public record WorkCalendarResponse(
	LocalDate from,
	LocalDate to,
	List<StaffCalendarResponse> staffs,
	List<UnassignedDayResponse> unassigned,
	List<RentalDayResponse> rentals
) {

	/**
	 * 교구 대여가 있는 날과 그날 교구 대여 수. 날짜순. 직원을 고르면 비어 있다.
	 */
	public record RentalDayResponse(
		LocalDate date,
		int classCount
	) {
	}

	/**
	 * 직원 미정 수업이 있는 날과 그날 미정 수업 수 (EMP-FR-021). 날짜순.
	 */
	public record UnassignedDayResponse(
		LocalDate date,
		int classCount
	) {
	}

	/**
	 * 직원 한 명의 기간 안 하루들(수업 있는 날만, 날짜순)과 기간 합계.
	 */
	public record StaffCalendarResponse(
		Long staffId,
		String staffName,
		List<CalendarDayResponse> days,
		CalendarSummaryResponse summary
	) {
	}

	/**
	 * 캘린더 칸 하나. {@code legacy}면 하루 단위 적용 전 날짜라 상태·시작·종료 대신 수업 단위 기록으로 집계한다.
	 * {@code institutionNames}는 그날 수업한 기관을 수업 순서대로 한 번씩 담고, {@code classes}는 그날 수업을 시간순으로 담는다.
	 */
	public record CalendarDayResponse(
		LocalDate date,
		DayStatus status,
		boolean legacy,
		int classCount,
		// 그 가운데 행사·특별활동 수 (EMP-FR-004)
		int eventCount,
		// 유형별 수업 수 (EMP-FR-017, 모든 유형을 0부터 담음)
		Map<ClassType, Integer> typeCounts,
		LocalTime firstClassTime,
		CalendarCheckResponse start,
		CalendarCheckResponse end,
		List<String> institutionNames,
		// 그날 수업 시간순 (직원별 주간 시간표 EMP-SCR-008: 기관·대상·시작·종료 시각·유형)
		List<DayClassResponse> classes
	) {
	}

	/**
	 * 하루 시작·종료 기록 요약. 칸에는 실제 시각과 수동·관리자 등록 여부만 보여 준다.
	 */
	public record CalendarCheckResponse(
		ClassStartMethod method,
		ClassStartStatus status,
		LocalDateTime checkedAt
	) {

		public static CalendarCheckResponse from(DayCheckResponse check) {
			return check == null ? null : new CalendarCheckResponse(check.method(), check.status(), check.checkedAt());
		}
	}

	/**
	 * 기간 합계. 할당 수업은 앞으로 예정 포함, 완료 수업은 수업 종료(ENDED)인 날의 수업 수,
	 * 승인 대기·반려는 하루 시작·종료 기록 건수다. 하루 단위 적용 전 날짜는 수업 단위 기록을 수업마다 센다.
	 */
	public record CalendarSummaryResponse(
		int assignedClasses,
		// 할당 수업 가운데 행사·특별활동 수
		int eventClasses,
		// 할당 수업의 유형별 수 (EMP-FR-017, 모든 유형을 0부터 담음)
		Map<ClassType, Integer> typeCounts,
		int completedClasses,
		int pendingChecks,
		int rejectedChecks
	) {
	}
}
