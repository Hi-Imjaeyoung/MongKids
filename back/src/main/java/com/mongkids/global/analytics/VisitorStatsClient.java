package com.mongkids.global.analytics;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

/**
 * 홈페이지 방문자 수 (관리자 대시보드 EMP-FR-030). 서버는 방문자를 따로 세지 않고 분석 도구 값을 읽는다 (NFR-007).
 * 테스트에서는 가짜로 바꿔 끼운다.
 */
public interface VisitorStatsClient {

	/**
	 * 기간 [from, to] (양 끝 포함)의 방문자 수와, 바로 앞 주의 같은 요일 범위 방문자 수.
	 * 설정이 없거나 호출에 실패하면 비어 있다.
	 */
	Optional<VisitorStats> fetch(LocalDate from, LocalDate to);

	/**
	 * @param total         기간 전체 방문자 수 (날짜를 합치지 않고 기간 안에서 한 번 센 사람 수)
	 * @param previousTotal 지난주 같은 범위의 방문자 수
	 * @param daily         날짜별 방문자 수, from부터 하루씩
	 */
	record VisitorStats(long total, long previousTotal, List<Long> daily) {
	}
}
