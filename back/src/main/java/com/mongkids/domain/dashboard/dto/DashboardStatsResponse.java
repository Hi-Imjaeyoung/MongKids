package com.mongkids.domain.dashboard.dto;

import java.time.LocalDate;
import java.util.List;

/**
 * 관리자 대시보드 이번 주 현황 (EMP-FR-030). 이번 주는 월요일부터 일요일까지, 요일별 값은 월요일부터 7개.
 *
 * @param weekStart 이번 주 월요일
 * @param today     오늘. 오늘 뒤 요일의 값은 0
 * @param visitors  분석 도구 설정이 없거나 조회에 실패하면 null
 */
public record DashboardStatsResponse(
	LocalDate weekStart,
	LocalDate today,
	CountStat members,
	CountStat likes,
	CountStat reviews,
	VisitorStat visitors
) {

	/**
	 * @param total     지금 전체 수
	 * @param weekTotal 이번 주에 늘어난 수
	 * @param daily     요일별로 늘어난 수
	 */
	public record CountStat(long total, long weekTotal, List<Long> daily) {
	}

	/**
	 * @param total         이번 주(월요일 ~ 오늘) 방문자 수
	 * @param previousTotal 지난주 같은 요일 범위의 방문자 수
	 * @param daily         요일별 방문자 수
	 */
	public record VisitorStat(long total, long previousTotal, List<Long> daily) {
	}
}
