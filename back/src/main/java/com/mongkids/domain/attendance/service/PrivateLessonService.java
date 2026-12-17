package com.mongkids.domain.attendance.service;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mongkids.domain.attendance.dto.PrivateLessonCountRequest;
import com.mongkids.domain.attendance.dto.PrivateLessonDetailsRequest;
import com.mongkids.domain.attendance.dto.PrivateLessonRequest;
import com.mongkids.domain.attendance.dto.PrivateLessonResponse;
import com.mongkids.domain.attendance.entity.PrivateLesson;
import com.mongkids.domain.attendance.repository.PrivateLessonRepository;
import com.mongkids.domain.member.entity.Member;
import com.mongkids.domain.member.service.MemberService;
import com.mongkids.global.exception.BusinessException;
import com.mongkids.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 1:1 수업 수업비 관리 (EMP-FR-028). 관리자만 쓴다.
 * 근태 수업 할당·출결과 연결하지 않는다. 입금 문자는 대표가 직접 보내고 여기서는 완료만 기록한다.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class PrivateLessonService {

	private final PrivateLessonRepository privateLessonRepository;
	private final MemberService memberService;
	private final Clock clock;

	/**
	 * 진행 중인 1:1 수업. 입금 문자가 필요한 수업을 위로, 그 안에서는 진행 회차가 많은 순, 아이 이름순.
	 */
	public List<PrivateLessonResponse> getLessons(Long adminId) {
		memberService.validateAdmin(adminId);
		LocalDateTime now = LocalDateTime.now(clock);
		return privateLessonRepository.findByEndedAtIsNull().stream()
			.map(lesson -> PrivateLessonResponse.of(lesson, now))
			.sorted(Comparator.comparing(PrivateLessonResponse::paymentNeeded).reversed()
				.thenComparing(Comparator.comparingInt(PrivateLessonResponse::lessonCount).reversed())
				.thenComparing(PrivateLessonResponse::childName)
				.thenComparing(PrivateLessonResponse::id))
			.toList();
	}

	@Transactional
	public PrivateLessonResponse createLesson(Long adminId, PrivateLessonRequest request) {
		memberService.validateAdmin(adminId);
		validateTime(request);
		PrivateLesson lesson = privateLessonRepository.save(PrivateLesson.builder()
			.childName(request.childName().strip())
			.staff(getStaff(request.staffId()))
			.daysOfWeek(request.daysOfWeek())
			.startTime(request.startTime())
			.endTime(request.endTime())
			.startDate(request.startDate())
			.monthlyFee(request.monthlyFee())
			.build());
		return PrivateLessonResponse.of(lesson, LocalDateTime.now(clock));
	}

	@Transactional
	public PrivateLessonResponse updateLesson(Long adminId, Long lessonId, PrivateLessonRequest request) {
		memberService.validateAdmin(adminId);
		validateTime(request);
		PrivateLesson lesson = getActiveLesson(lessonId);
		lesson.update(request.childName().strip(), getStaff(request.staffId()), request.daysOfWeek(),
			request.startTime(), request.endTime(), request.startDate(), request.monthlyFee());
		return PrivateLessonResponse.of(lesson, LocalDateTime.now(clock));
	}

	@Transactional
	public PrivateLessonResponse changeDetails(Long adminId, Long lessonId, PrivateLessonDetailsRequest request) {
		memberService.validateAdmin(adminId);
		PrivateLesson lesson = getActiveLesson(lessonId);
		lesson.changeDetails(blankToNull(request.parentRequest()), blankToNull(request.instructorNote()),
			request.materialRentalUsed(), request.makeupUsed());
		return PrivateLessonResponse.of(lesson, LocalDateTime.now(clock));
	}

	/**
	 * 체크 칸을 눌러 진행 회차를 고친다 (휴강·추가 수업).
	 */
	@Transactional
	public PrivateLessonResponse correctCount(Long adminId, Long lessonId, PrivateLessonCountRequest request) {
		memberService.validateAdmin(adminId);
		PrivateLesson lesson = getActiveLesson(lessonId);
		LocalDateTime now = LocalDateTime.now(clock);
		lesson.correctCount(request.count(), lesson.autoCount(now));
		return PrivateLessonResponse.of(lesson, now);
	}

	/**
	 * 입금 문자 완료: 진행 회차·교구 대여·보강을 처음으로 돌리고 이번 회차를 1 올린다.
	 */
	@Transactional
	public PrivateLessonResponse completePayment(Long adminId, Long lessonId) {
		memberService.validateAdmin(adminId);
		PrivateLesson lesson = getActiveLesson(lessonId);
		LocalDateTime now = LocalDateTime.now(clock);
		lesson.completePayment(now);
		return PrivateLessonResponse.of(lesson, now);
	}

	/**
	 * 수업 종료. 목록에서 빠지고 회차를 더 세지 않는다.
	 */
	@Transactional
	public void endLesson(Long adminId, Long lessonId) {
		memberService.validateAdmin(adminId);
		getActiveLesson(lessonId).end(LocalDateTime.now(clock));
	}

	/**
	 * 잘못 등록한 수업 등을 완전히 지운다. 종료한 수업도 지울 수 있다.
	 */
	@Transactional
	public void deleteLesson(Long adminId, Long lessonId) {
		memberService.validateAdmin(adminId);
		PrivateLesson lesson = privateLessonRepository.findById(lessonId)
			.orElseThrow(() -> new BusinessException(ErrorCode.PRIVATE_LESSON_NOT_FOUND));
		privateLessonRepository.delete(lesson);
	}

	private PrivateLesson getActiveLesson(Long lessonId) {
		PrivateLesson lesson = privateLessonRepository.findById(lessonId)
			.orElseThrow(() -> new BusinessException(ErrorCode.PRIVATE_LESSON_NOT_FOUND));
		if (lesson.isEnded()) {
			throw new BusinessException(ErrorCode.PRIVATE_LESSON_ENDED);
		}
		return lesson;
	}

	// 담당 강사: 직원 권한이 있는 회원 (STAFF·ADMIN)
	private Member getStaff(Long staffId) {
		Member staff = memberService.getActiveMember(staffId);
		if (!staff.getRole().canWritePost()) {
			throw new BusinessException(ErrorCode.INVALID_CLASS_STAFF);
		}
		return staff;
	}

	private static void validateTime(PrivateLessonRequest request) {
		if (!request.endTime().isAfter(request.startTime())) {
			throw new BusinessException(ErrorCode.INVALID_PRIVATE_LESSON_TIME);
		}
	}

	private static String blankToNull(String value) {
		return value == null || value.isBlank() ? null : value.strip();
	}
}
