package com.mongkids.domain.attendance.dto;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;

import com.mongkids.domain.attendance.entity.ClassSeries;
import com.mongkids.domain.attendance.entity.ClassType;
import com.mongkids.domain.attendance.entity.Institution;
import com.mongkids.domain.attendance.entity.InstitutionRegion;
import com.mongkids.domain.member.entity.Member;

/**
 * 기관과 위치 (EMP-FR-012). 삭제하면 수업({@code classSessionCount})과 기록을 함께 지운다.
 * 기관 표(EMP-SCR-006)에 보여 줄 앞으로 수업 요약을 함께 담는다.
 *
 * @param region 지역 (EMP-FR-025)
 * @param classSessionCount 지난 수업을 포함한 전체 할당 수업
 * @param upcomingClassCount 아직 끝나지 않은 수업 (오늘 남은 수업 포함)
 * @param unassignedUpcomingCount 그 가운데 직원 미정 수업 (EMP-FR-021)
 * @param nextClass 가장 먼저 다가오는 수업. 없으면 null
 * @param schedules 앞으로 수업을 시간대별로 묶은 요일 (예: 월·수 10:00–11:00)
 * @param series 종료일이 오늘 이후인 정기 수업(EMP-FR-024), 첫 요일·시작 시각 순. 기관 표의 정기 수업 칸 (EMP-SCR-006)
 */
public record InstitutionResponse(
	Long id,
	String name,
	String address,
	double latitude,
	double longitude,
	InstitutionRegion region,
	long classSessionCount,
	long upcomingClassCount,
	long unassignedUpcomingCount,
	NextClass nextClass,
	List<Schedule> schedules,
	List<SeriesSummary> series
) {

	/**
	 * @param upcoming 아직 끝나지 않은 이 기관 수업, 날짜·시작 시각 순
	 */
	public static InstitutionResponse of(Institution institution, long classSessionCount, List<UpcomingClass> upcoming,
		List<ClassSeries> series) {
		NextClass next = upcoming.isEmpty() ? null
			: new NextClass(upcoming.get(0).classDate(), upcoming.get(0).startTime());
		return new InstitutionResponse(institution.getId(), institution.getName(), institution.getAddress(),
			institution.getLatitude(), institution.getLongitude(), institution.getRegion(), classSessionCount, upcoming.size(),
			upcoming.stream().filter(UpcomingClass::unassigned).count(), next, schedules(upcoming),
			series.stream().map(SeriesSummary::from)
				.sorted(Comparator.comparing((SeriesSummary item) -> item.daysOfWeek().get(0))
					.thenComparing(SeriesSummary::startTime)
					.thenComparing(SeriesSummary::seriesId))
				.toList());
	}

	// 같은 시작·끝 시각끼리 요일을 모은다. 첫 요일, 시작 시각 순
	private static List<Schedule> schedules(List<UpcomingClass> upcoming) {
		Map<List<LocalTime>, TreeSet<DayOfWeek>> byTime = new LinkedHashMap<>();
		upcoming.forEach(item -> byTime
			.computeIfAbsent(List.of(item.startTime(), item.endTime()), key -> new TreeSet<>())
			.add(item.classDate().getDayOfWeek()));
		return byTime.entrySet().stream()
			.map(entry -> new Schedule(List.copyOf(entry.getValue()), entry.getKey().get(0), entry.getKey().get(1)))
			.sorted(Comparator.comparing((Schedule schedule) -> schedule.daysOfWeek().get(0))
				.thenComparing(Schedule::startTime))
			.toList();
	}

	public record UpcomingClass(LocalDate classDate, LocalTime startTime, LocalTime endTime, boolean unassigned) {
	}

	public record NextClass(LocalDate classDate, LocalTime startTime) {
	}

	public record Schedule(List<DayOfWeek> daysOfWeek, LocalTime startTime, LocalTime endTime) {
	}

	/**
	 * @param staffName 담당 직원. null이면 미정
	 */
	public record SeriesSummary(Long seriesId, String target, ClassType classType, List<DayOfWeek> daysOfWeek,
		LocalTime startTime, LocalTime endTime, LocalDate firstDate, LocalDate lastDate, String staffName) {

		static SeriesSummary from(ClassSeries series) {
			Member staff = series.getStaff();
			return new SeriesSummary(series.getId(), series.getTarget(), series.getClassType(),
				List.copyOf(series.getDays()), series.getStartTime(), series.getEndTime(), series.getFirstDate(),
				series.getLastDate(), staff == null ? null : staff.getName());
		}
	}
}
