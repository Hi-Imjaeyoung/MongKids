package com.mongkids.domain.consultation.service;

import java.time.LocalDateTime;

/**
 * 개인 상담 신청이 저장되었다는 신호 (FR-005, ADR-003). 관리자 요약 메일에 쓸 값만 담는다.
 * 연락처·주소·아이·건강 정보는 담지 않는다.
 *
 * @param guardianName 보호자 이름. 메일에는 가려서 넣는다
 * @param receivedAt   접수 시각
 */
public record PersonalConsultationReceivedEvent(String guardianName, LocalDateTime receivedAt) {
}
