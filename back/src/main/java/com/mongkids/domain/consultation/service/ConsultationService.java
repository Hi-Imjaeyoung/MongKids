package com.mongkids.domain.consultation.service;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

import com.mongkids.domain.consultation.dto.ChildAgeGroup;
import com.mongkids.domain.consultation.dto.ConsultationCreateResponse;
import com.mongkids.domain.consultation.dto.ConsultationDetailResponse;
import com.mongkids.domain.consultation.dto.ConsultationStatusRequest;
import com.mongkids.domain.consultation.dto.ConsultationSummaryResponse;
import com.mongkids.domain.consultation.dto.InstitutionConsultationRequest;
import com.mongkids.domain.consultation.dto.PersonalConsultationRequest;
import com.mongkids.domain.consultation.dto.QuoteConsultationRequest;
import com.mongkids.domain.consultation.entity.Consultation;
import com.mongkids.domain.consultation.entity.ConsultationStatus;
import com.mongkids.domain.consultation.entity.ConsultationType;
import com.mongkids.domain.consultation.entity.InstitutionConsultation;
import com.mongkids.domain.consultation.entity.PersonalConsultation;
import com.mongkids.domain.consultation.entity.PersonalConsultationChild;
import com.mongkids.domain.consultation.entity.QuoteConsultation;
import com.mongkids.domain.consultation.repository.ConsultationRepository;
import com.mongkids.domain.member.service.MemberService;
import com.mongkids.global.common.PageResponse;
import com.mongkids.global.exception.BusinessException;
import com.mongkids.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ConsultationService {

	// 기관 수업은 월~토만, 1:1 방문은 일요일도 받는다
	private static final Map<DayOfWeek, String> DAY_LABELS = Map.of(
		DayOfWeek.MONDAY, "월",
		DayOfWeek.TUESDAY, "화",
		DayOfWeek.WEDNESDAY, "수",
		DayOfWeek.THURSDAY, "목",
		DayOfWeek.FRIDAY, "금",
		DayOfWeek.SATURDAY, "토",
		DayOfWeek.SUNDAY, "일"
	);

	static final int MAX_PAGE_SIZE = 100;
	static final Sort LATEST = Sort.by(Sort.Order.desc("createdAt"), Sort.Order.desc("id"));

	private final ConsultationRepository consultationRepository;
	private final MemberService memberService;
	private final ApplicationEventPublisher eventPublisher;

	/**
	 * 기관 상담 신청을 저장한다 (FR-001). 인증 없이 호출된다 (FR-003).
	 * 희망 일정은 {@code "월·수 오전 10시"}, 원아 연령은 {@code "만 3세, 만 4세"} 형태로 합쳐 저장한다.
	 */
	@Transactional
	public ConsultationCreateResponse createInstitutionConsultation(InstitutionConsultationRequest request) {
		InstitutionConsultation consultation = InstitutionConsultation.builder()
			.institutionName(request.institutionName().strip())
			.preferredSchedule(toInstitutionSchedule(request))
			.childAgeRange(toAgeRange(request))
			.childCount(request.childCount())
			.phone(normalizePhone(request.phone()))
			.note(StringUtils.hasText(request.note()) ? request.note().strip() : null)
			.privacyAgreedAt(LocalDateTime.now())
			.build();
		return save(consultation);
	}

	/**
	 * 개인 상담 신청을 저장한다 (FR-002). 인증 없이 호출된다 (FR-003).
	 * 건강 메모가 있을 때만 건강정보 별도 동의를 확인하고 동의 시각을 남긴다 (FR-023).
	 * 아이는 입력 순서대로, 희망 일정은 기관 상담처럼 {@code "월·일 오후 4시 이후"} 형태로 합쳐 저장한다.
	 * 저장이 커밋되면 관리자에게 요약 메일을 보낸다 ({@link PersonalConsultationMailNotifier}).
	 */
	@Transactional
	public ConsultationCreateResponse createPersonalConsultation(PersonalConsultationRequest request) {
		// 아이마다 생년월일과 개월 수 중 정확히 하나만 받는다
		if (request.children().stream().anyMatch(child -> (child.birthDate() == null) == (child.ageMonths() == null))) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}
		String healthNote = stripToNull(request.healthNote());
		if (healthNote != null && !Boolean.TRUE.equals(request.healthAgreed())) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}

		LocalDateTime now = LocalDateTime.now();
		PersonalConsultation consultation = PersonalConsultation.builder()
			.guardianName(request.guardianName().strip())
			.phone(normalizePhone(request.phone()))
			.children(request.children().stream()
				.map(child -> new PersonalConsultationChild.ChildInfo(child.name().strip(), child.gender(),
					child.birthDate(), child.ageMonths(), child.attendsDaycare()))
				.toList())
			.address(request.address().strip())
			.preferredSchedule(toSchedule(request.preferredDays(), request.preferredTime()))
			.temperament(stripToNull(request.temperament()))
			.favoritePlay(stripToNull(request.favoritePlay()))
			.favoriteCharacter(stripToNull(request.favoriteCharacter()))
			.healthNote(healthNote)
			.healthAgreedAt(healthNote != null ? now : null)
			.motivation(stripToNull(request.motivation()))
			.privacyAgreedAt(now)
			.build();
		ConsultationCreateResponse response = save(consultation);
		// 관리자 요약 메일 (FR-005, ADR-003). 커밋된 뒤에만 보낸다
		eventPublisher.publishEvent(new PersonalConsultationReceivedEvent(consultation.getGuardianName(), now));
		return response;
	}

	/**
	 * 운동회 견적 신청을 저장한다 (FR-031). 인증 없이 호출된다 (FR-003).
	 * 일정 미정이 아니면 오늘 이후 날짜와 시작 시간, 실내·실외면 행사 주소, 아동·보호자 인원 중 하나 이상이 필요하다.
	 * 일정 미정이면 날짜·시간, 장소 미정이면 주소는 보내도 저장하지 않는다.
	 */
	@Transactional
	public ConsultationCreateResponse createQuoteConsultation(QuoteConsultationRequest request) {
		boolean undecided = request.scheduleUndecided();
		if (!undecided && (request.eventDate() == null || request.eventTime() == null
			|| request.eventDate().isBefore(LocalDate.now()))) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}
		String address = request.venueType().needsAddress() ? stripToNull(request.address()) : null;
		if (request.venueType().needsAddress() && address == null) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}
		if (request.childCount() == null && request.guardianCount() == null) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}

		QuoteConsultation consultation = QuoteConsultation.builder()
			.institutionName(request.institutionName().strip())
			.scheduleUndecided(undecided)
			.eventDate(undecided ? null : request.eventDate())
			.eventTime(undecided ? null : request.eventTime())
			.venueType(request.venueType())
			.address(address)
			.participantGroups(request.participantGroups().stream().distinct().sorted().toList())
			.childCount(request.childCount())
			.guardianCount(request.guardianCount())
			.programs(request.programs() == null ? null : request.programs().stream().distinct().sorted().toList())
			.phone(normalizePhone(request.phone()))
			.note(stripToNull(request.note()))
			.privacyAgreedAt(LocalDateTime.now())
			.build();
		return save(consultation);
	}

	/**
	 * 관리자 상담 신청 목록 (FR-004). 최근 접수 순이고 유형·처리 상태로 거를 수 있다.
	 */
	public PageResponse<ConsultationSummaryResponse> getConsultations(Long adminId, ConsultationType type,
		ConsultationStatus status, Pageable pageable) {
		memberService.validateAdmin(adminId);
		Pageable latest = PageRequest.of(pageable.getPageNumber(), Math.min(pageable.getPageSize(), MAX_PAGE_SIZE),
			LATEST);
		return PageResponse.from(consultationRepository.search(type, status, latest),
			ConsultationSummaryResponse::from);
	}

	public ConsultationDetailResponse getConsultation(Long adminId, Long consultationId) {
		memberService.validateAdmin(adminId);
		return ConsultationDetailResponse.from(getConsultation(consultationId));
	}

	/**
	 * 처리 상태를 바꾼다 (FR-026). 상담 완료 시각은 보관 기간(FR-023)의 기준이 된다.
	 */
	@Transactional
	public ConsultationDetailResponse changeStatus(Long adminId, Long consultationId,
		ConsultationStatusRequest request) {
		memberService.validateAdmin(adminId);
		Consultation consultation = getConsultation(consultationId);
		if (consultation.getStatus() != request.status()) {
			eventPublisher.publishEvent(new NewConsultationCountChangedEvent());
		}
		consultation.changeStatus(request.status());
		return ConsultationDetailResponse.from(consultation);
	}

	/**
	 * 상담 신청 한 건을 완전히 지운다 (FR-035). 유형별 항목과 아이 정보(FR-002)도 함께 지우며 되돌릴 수 없다.
	 */
	@Transactional
	public void deleteConsultation(Long adminId, Long consultationId) {
		memberService.validateAdmin(adminId);
		consultationRepository.delete(getConsultation(consultationId));
		eventPublisher.publishEvent(new NewConsultationCountChangedEvent());
	}

	/**
	 * 관리자 화면의 신규 상담 건수 (FR-005). 실시간 구독을 열기 전에 권한 확인과 초기 건수 조회를 함께 한다.
	 */
	public long getNewCount(Long adminId) {
		memberService.validateAdmin(adminId);
		return countNewConsultations();
	}

	// 권한 확인 없이 건수만 센다. 커밋 뒤 알림(NewConsultationCountNotifier)에서 쓴다
	public long countNewConsultations() {
		return consultationRepository.countByStatus(ConsultationStatus.RECEIVED);
	}

	/**
	 * 처리하지 않은(신규) 상담 신청, 최근 신청부터 (관리자 대시보드 할 일 EMP-FR-029). 권한 확인은 부르는 쪽에서 한다.
	 */
	public List<ConsultationSummaryResponse> getNewConsultations() {
		return consultationRepository.findByStatusOrderByCreatedAtDescIdDesc(ConsultationStatus.RECEIVED).stream()
			.map(ConsultationSummaryResponse::from)
			.toList();
	}

	// 신청 저장. 커밋되면 관리자 화면의 신규 건수를 다시 보낸다 (FR-005)
	private ConsultationCreateResponse save(Consultation consultation) {
		Long id = consultationRepository.save(consultation).getId();
		eventPublisher.publishEvent(new NewConsultationCountChangedEvent());
		return new ConsultationCreateResponse(id);
	}

	private Consultation getConsultation(Long consultationId) {
		return consultationRepository.findById(consultationId)
			.orElseThrow(() -> new BusinessException(ErrorCode.CONSULTATION_NOT_FOUND));
	}

	private String toInstitutionSchedule(InstitutionConsultationRequest request) {
		if (request.preferredDays().contains(DayOfWeek.SUNDAY)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}
		return toSchedule(request.preferredDays(), request.preferredTime());
	}

	// 요일은 중복을 빼고 월요일부터 이어 붙이고 시간 글을 뒤에 둔다: "월·수 오전 10시"
	private String toSchedule(List<DayOfWeek> preferredDays, String preferredTime) {
		String days = preferredDays.stream()
			.distinct()
			.sorted()
			.map(DAY_LABELS::get)
			.collect(Collectors.joining("·"));
		return days + " " + preferredTime.strip();
	}

	private String toAgeRange(InstitutionConsultationRequest request) {
		return request.childAgeGroups().stream()
			.distinct()
			.sorted()
			.map(ChildAgeGroup::getLabel)
			.collect(Collectors.joining(", "));
	}

	private String normalizePhone(String phone) {
		return phone.replaceAll("\\D", "");
	}

	private String stripToNull(String value) {
		return StringUtils.hasText(value) ? value.strip() : null;
	}
}
