package com.mongkids.domain.attendance.dto;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.Period;
import java.util.List;

import com.mongkids.domain.attendance.entity.PrivateLesson;

/**
 * 1:1 수업 (EMP-FR-028, EMP-SCR-010).
 *
 * @param cycleNumber 이번 회차: 4주 단위 입금 주기 번호
 * @param lessonCount 이번 주기 진행 회차 (4회를 넘어도 계속 셈)
 * @param paymentNeeded 진행 회차가 4회 이상이면 입금 문자 필요
 * @param monthsKept 유지 기간: 시작일부터 다닌 개월 수 (시작한 달이 1개월째). 시작 전이면 0
 * @param lastPaidAt 마지막 입금 완료 시각. 없으면 null
 */
public record PrivateLessonResponse(
	Long id,
	String childName,
	Long staffId,
	String staffName,
	List<DayOfWeek> daysOfWeek,
	LocalTime startTime,
	LocalTime endTime,
	LocalDate startDate,
	int monthlyFee,
	String parentRequest,
	String instructorNote,
	int cycleNumber,
	int lessonCount,
	boolean paymentNeeded,
	boolean materialRentalUsed,
	boolean makeupUsed,
	int monthsKept,
	LocalDateTime lastPaidAt,
	boolean ended
) {

	// 한 주기 수업 수
	public static final int LESSONS_PER_CYCLE = 4;

	public static PrivateLessonResponse of(PrivateLesson lesson, LocalDateTime now) {
		int count = lesson.lessonCount(now);
		LocalDate today = now.toLocalDate();
		int months = today.isBefore(lesson.getStartDate()) ? 0
			: (int)Period.between(lesson.getStartDate(), today).toTotalMonths() + 1;
		return new PrivateLessonResponse(lesson.getId(), lesson.getChildName(), lesson.getStaff().getId(),
			lesson.getStaff().getName(), List.copyOf(lesson.getDays()), lesson.getStartTime(), lesson.getEndTime(),
			lesson.getStartDate(), lesson.getMonthlyFee(), lesson.getParentRequest(), lesson.getInstructorNote(),
			lesson.getCycleNumber(), count, !lesson.isEnded() && count >= LESSONS_PER_CYCLE,
			lesson.isMaterialRentalUsed(), lesson.isMakeupUsed(), months, lesson.getLastPaidAt(), lesson.isEnded());
	}
}
