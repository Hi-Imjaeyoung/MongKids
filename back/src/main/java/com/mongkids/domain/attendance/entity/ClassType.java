package com.mongkids.domain.attendance.entity;

/**
 * 수업 유형 (EMP-FR-004). 행사·특별활동·보강·수업 시연도 정기 수업과 같은 할당·하루 시작·종료 흐름을 쓴다.
 * 행사 장소는 기관과 같이 등록한다 (사용자 결정 2026-11-24).
 * 교구 대여는 담당 직원 없이 기관·날짜·시간만 있는 일정이다. 직원 화면·하루 시작·종료 판정(EMP-FR-020)·
 * 담당 직원 추천(EMP-FR-022)·직원 시간 겹침 검사에서 빠지고, 미정 수업(EMP-FR-021)도 아니다 (사용자 결정 2026-12-07).
 */
public enum ClassType {
	// 정기 수업
	REGULAR,
	// 행사·특별활동
	EVENT,
	// 보강 (휴강·보강 일정 EMP-FR-005의 보강을 대신함)
	MAKEUP,
	// 수업 시연
	DEMO,
	// 교구 대여 (담당 직원 없음)
	RENTAL;

	/**
	 * 담당 직원을 두는 유형인지. 교구 대여만 직원이 없다.
	 */
	public boolean needsStaff() {
		return this != RENTAL;
	}
}
