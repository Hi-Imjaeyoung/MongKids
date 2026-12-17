package com.mongkids.domain.dashboard.dto;

import java.util.List;

import com.mongkids.domain.attendance.dto.AdminWorkDayResponse;
import com.mongkids.domain.attendance.dto.PrivateLessonResponse;
import com.mongkids.domain.consultation.dto.ConsultationSummaryResponse;

/**
 * 관리자 대시보드 할 일 목록 (EMP-FR-029). 원래 일이 처리되면 목록에서 빠진다.
 *
 * @param payments      입금 문자가 필요한 1:1 수업 (EMP-FR-028). 입금 완료로 빠진다
 * @param pendingDays   승인 대기 하루 시작·종료 (EMP-FR-020). 승인·반려로 빠진다
 * @param consultations 처리하지 않은(신규) 상담 신청 (FR-026). 처리 상태를 바꾸면 빠진다
 */
public record DashboardTodoResponse(
	List<PrivateLessonResponse> payments,
	List<AdminWorkDayResponse> pendingDays,
	List<ConsultationSummaryResponse> consultations
) {
}
