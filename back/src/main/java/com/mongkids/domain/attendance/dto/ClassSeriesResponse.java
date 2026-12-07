package com.mongkids.domain.attendance.dto;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Set;

import com.mongkids.domain.attendance.entity.ClassSeries;
import com.mongkids.domain.attendance.entity.ClassType;
import com.mongkids.domain.member.entity.Member;

/**
 * 정기 수업 한 건 (EMP-FR-024). 묶음 수정(EMP-FR-026) 화면의 요약·초기값으로 쓴다.
 *
 * @param maxLastDate 늘릴 수 있는 마지막 종료일 (시작일부터 1년)
 * @param staffId     담당 직원. null이면 미정
 */
public record ClassSeriesResponse(
	Long seriesId,
	Long institutionId,
	String institutionName,
	String target,
	ClassType classType,
	Set<DayOfWeek> daysOfWeek,
	LocalTime startTime,
	LocalTime endTime,
	LocalDate firstDate,
	LocalDate lastDate,
	LocalDate maxLastDate,
	Long staffId,
	String staffName
) {

	public static ClassSeriesResponse of(ClassSeries series, LocalDate maxLastDate) {
		Member staff = series.getStaff();
		return new ClassSeriesResponse(series.getId(), series.getInstitution().getId(),
			series.getInstitution().getName(), series.getTarget(), series.getClassType(), series.getDays(),
			series.getStartTime(), series.getEndTime(), series.getFirstDate(), series.getLastDate(), maxLastDate,
			staff == null ? null : staff.getId(), staff == null ? null : staff.getName());
	}
}
