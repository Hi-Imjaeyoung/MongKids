package com.mongkids.domain.attendance.entity;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.Collection;
import java.util.EnumSet;
import java.util.Set;
import java.util.stream.Collectors;

import com.mongkids.domain.member.entity.Member;
import com.mongkids.global.common.BaseTimeEntity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AccessLevel;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;

/**
 * 1:1 수업 (EMP-FR-028). 입금 문자 보낼 때를 알려 주려고 근태 수업 할당(EMP-FR-004)과 따로 등록한다.
 * 진행 회차는 이번 주기 시작({@code cycleStartedAt}) 뒤로 고른 요일의 수업 끝 시각이 지날 때마다 자동으로 세고,
 * 관리자가 체크 칸을 눌러 고친 값({@code countAdjustment})을 더한다. 입금 완료로 주기를 새로 시작한다.
 */
@Entity
@Table(name = "private_lesson")
@Getter
@NoArgsConstructor(access = AccessLevel.PROTECTED)
public class PrivateLesson extends BaseTimeEntity {

	private static final String DAY_SEPARATOR = ",";

	@Id
	@GeneratedValue(strategy = GenerationType.IDENTITY)
	private Long id;

	@Column(nullable = false, length = 50)
	private String childName;

	@ManyToOne(fetch = FetchType.LAZY, optional = false)
	@JoinColumn(name = "staff_id", nullable = false)
	private Member staff;

	// 요일 이름을 쉼표로 이어 저장 (예: TUESDAY,THURSDAY)
	@Column(nullable = false, length = 70)
	private String daysOfWeek;

	@Column(nullable = false)
	private LocalTime startTime;

	@Column(nullable = false)
	private LocalTime endTime;

	@Column(nullable = false)
	private LocalDate startDate;

	@Column(nullable = false)
	private int monthlyFee;

	@Column(length = 1000)
	private String parentRequest;

	@Column(length = 1000)
	private String instructorNote;

	// 이번 회차: 4주 단위 입금 주기 번호. 첫 주기가 1
	@Column(nullable = false)
	private int cycleNumber;

	// 이번 주기 시작 시각. 이 시각 뒤에 끝난 수업부터 센다
	@Column(nullable = false)
	private LocalDateTime cycleStartedAt;

	// 휴강·추가 수업으로 관리자가 고친 회차
	@Column(nullable = false)
	private int countAdjustment;

	@Column(nullable = false)
	private boolean materialRentalUsed;

	@Column(nullable = false)
	private boolean makeupUsed;

	// 마지막 입금 완료 시각. 없으면 null
	private LocalDateTime lastPaidAt;

	// 수업 종료 시각. null이면 진행 중
	private LocalDateTime endedAt;

	@Builder
	private PrivateLesson(String childName, Member staff, Collection<DayOfWeek> daysOfWeek, LocalTime startTime,
		LocalTime endTime, LocalDate startDate, int monthlyFee, String parentRequest, String instructorNote) {
		this.childName = childName;
		this.staff = staff;
		this.daysOfWeek = joinDays(daysOfWeek);
		this.startTime = startTime;
		this.endTime = endTime;
		this.startDate = startDate;
		this.monthlyFee = monthlyFee;
		this.parentRequest = parentRequest;
		this.instructorNote = instructorNote;
		this.cycleNumber = 1;
		this.cycleStartedAt = startDate.atStartOfDay();
	}

	public Set<DayOfWeek> getDays() {
		return Arrays.stream(daysOfWeek.split(DAY_SEPARATOR)).map(DayOfWeek::valueOf)
			.collect(Collectors.toCollection(() -> EnumSet.noneOf(DayOfWeek.class)));
	}

	/**
	 * 이번 주기 시작 뒤로 고른 요일의 수업 끝 시각이 지난 횟수. 종료한 수업은 종료 시각까지만 센다.
	 */
	public int autoCount(LocalDateTime now) {
		LocalDateTime until = endedAt != null && endedAt.isBefore(now) ? endedAt : now;
		Set<DayOfWeek> days = getDays();
		int count = 0;
		for (LocalDate date = cycleStartedAt.toLocalDate(); !date.isAfter(until.toLocalDate()); date = date.plusDays(1)) {
			LocalDateTime lessonEnd = date.atTime(endTime);
			if (days.contains(date.getDayOfWeek()) && lessonEnd.isAfter(cycleStartedAt) && !lessonEnd.isAfter(until)) {
				count++;
			}
		}
		return count;
	}

	/**
	 * 진행 회차: 자동으로 센 회차 + 관리자 보정. 0보다 작아지지 않는다.
	 */
	public int lessonCount(LocalDateTime now) {
		return Math.max(0, autoCount(now) + countAdjustment);
	}

	public boolean isEnded() {
		return endedAt != null;
	}

	/**
	 * 기본 정보를 고친다. 시작일을 바꾸면 첫 주기에서는 새 시작일부터 다시 센다.
	 */
	public void update(String childName, Member staff, Collection<DayOfWeek> daysOfWeek, LocalTime startTime,
		LocalTime endTime, LocalDate startDate, int monthlyFee) {
		this.childName = childName;
		this.staff = staff;
		this.daysOfWeek = joinDays(daysOfWeek);
		this.startTime = startTime;
		this.endTime = endTime;
		if (lastPaidAt == null) {
			this.cycleStartedAt = startDate.atStartOfDay();
		}
		this.startDate = startDate;
		this.monthlyFee = monthlyFee;
	}

	/**
	 * 정보 창에서 고치는 메모와 이번 주기 교구 대여·보강 사용 여부.
	 */
	public void changeDetails(String parentRequest, String instructorNote, boolean materialRentalUsed,
		boolean makeupUsed) {
		this.parentRequest = parentRequest;
		this.instructorNote = instructorNote;
		this.materialRentalUsed = materialRentalUsed;
		this.makeupUsed = makeupUsed;
	}

	/**
	 * 체크 칸을 눌러 고친 진행 회차. 자동으로 센 회차와의 차이만 저장한다.
	 */
	public void correctCount(int count, int autoCount) {
		this.countAdjustment = count - autoCount;
	}

	/**
	 * 입금 문자 완료: 회차 보정·교구 대여·보강을 처음으로 돌리고 다음 주기를 시작한다.
	 */
	public void completePayment(LocalDateTime now) {
		this.cycleNumber++;
		this.cycleStartedAt = now;
		this.countAdjustment = 0;
		this.materialRentalUsed = false;
		this.makeupUsed = false;
		this.lastPaidAt = now;
	}

	public void end(LocalDateTime now) {
		this.endedAt = now;
	}

	private static String joinDays(Collection<DayOfWeek> days) {
		return EnumSet.copyOf(days).stream().map(DayOfWeek::name).collect(Collectors.joining(DAY_SEPARATOR));
	}
}
