package com.mongkids.domain.dashboard.service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mongkids.domain.attendance.dto.PrivateLessonResponse;
import com.mongkids.domain.attendance.service.PrivateLessonService;
import com.mongkids.domain.attendance.service.WorkDayService;
import com.mongkids.domain.consultation.service.ConsultationService;
import com.mongkids.domain.dashboard.dto.DashboardStatsResponse;
import com.mongkids.domain.dashboard.dto.DashboardStatsResponse.CountStat;
import com.mongkids.domain.dashboard.dto.DashboardStatsResponse.VisitorStat;
import com.mongkids.domain.dashboard.dto.DashboardTodoResponse;
import com.mongkids.domain.member.service.MemberService;
import com.mongkids.domain.post.service.PostLikeService;
import com.mongkids.domain.review.service.ReviewService;
import com.mongkids.global.analytics.VisitorStatsClient;

import lombok.RequiredArgsConstructor;

/**
 * 관리자 대시보드 (EMP-SCR-011). 각 도메인 서비스에서 할 일과 이번 주 현황을 모은다. 관리자만 쓴다.
 * 이번 주 시간표는 근무 캘린더 API(EMP-FR-017)를 그대로 쓴다.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class DashboardService {

	private static final int WEEK_DAYS = 7;

	private final MemberService memberService;
	private final PrivateLessonService privateLessonService;
	private final WorkDayService workDayService;
	private final ConsultationService consultationService;
	private final PostLikeService postLikeService;
	private final ReviewService reviewService;
	private final VisitorStatsClient visitorStatsClient;
	private final Clock clock;

	/**
	 * 할 일 목록 (EMP-FR-029): 입금 문자가 필요한 1:1 수업, 승인 대기 하루, 신규 상담. 직원 미정 수업은 넣지 않는다.
	 */
	public DashboardTodoResponse getTodos(Long adminId) {
		memberService.validateAdmin(adminId);
		List<PrivateLessonResponse> payments = privateLessonService.getLessons(adminId).stream()
			.filter(PrivateLessonResponse::paymentNeeded)
			.toList();
		return new DashboardTodoResponse(payments, workDayService.getPendingDays(adminId),
			consultationService.getNewConsultations());
	}

	/**
	 * 이번 주 현황 (EMP-FR-030): 회원·공감·후기 수와 요일별 증가, 방문자 수(분석 도구).
	 */
	public DashboardStatsResponse getStats(Long adminId) {
		memberService.validateAdmin(adminId);
		LocalDate today = LocalDate.now(clock);
		LocalDate weekStart = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
		LocalDateTime from = weekStart.atStartOfDay();
		LocalDateTime to = weekStart.plusDays(WEEK_DAYS).atStartOfDay();

		CountStat members = countStat(memberService.countMembers(), memberService.getJoinedTimes(from, to), weekStart);
		CountStat likes = countStat(postLikeService.countLikes(), postLikeService.getLikedTimes(from, to), weekStart);
		CountStat reviews = countStat(reviewService.countReviews(), reviewService.getWrittenTimes(from, to),
			weekStart);
		VisitorStat visitors = visitorStatsClient.fetch(weekStart, today)
			.map(stats -> new VisitorStat(stats.total(), stats.previousTotal(), padWeek(stats.daily())))
			.orElse(null);
		return new DashboardStatsResponse(weekStart, today, members, likes, reviews, visitors);
	}

	private static CountStat countStat(long total, List<LocalDateTime> times, LocalDate weekStart) {
		List<Long> daily = new ArrayList<>(Collections.nCopies(WEEK_DAYS, 0L));
		for (LocalDateTime time : times) {
			int day = (int) ChronoUnit.DAYS.between(weekStart, time.toLocalDate());
			if (day >= 0 && day < WEEK_DAYS) {
				daily.set(day, daily.get(day) + 1);
			}
		}
		return new CountStat(total, times.size(), daily);
	}

	// 방문자 수는 오늘까지만 있으므로 뒤 요일을 0으로 채워 7개로 맞춘다
	private static List<Long> padWeek(List<Long> daily) {
		List<Long> week = new ArrayList<>(daily.subList(0, Math.min(daily.size(), WEEK_DAYS)));
		while (week.size() < WEEK_DAYS) {
			week.add(0L);
		}
		return week;
	}
}
