package com.mongkids.domain.attendance.service;

import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.YearMonth;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mongkids.domain.attendance.dto.AdminClassSessionResponse;
import com.mongkids.domain.attendance.dto.ClassEndImageUploadUrlRequest;
import com.mongkids.domain.attendance.dto.ClassEndImageUploadUrlResponse;
import com.mongkids.domain.attendance.dto.ClassEndResponse;
import com.mongkids.domain.attendance.dto.ClassSessionResponse;
import com.mongkids.domain.attendance.dto.ClassStartReasonRequest;
import com.mongkids.domain.attendance.dto.ClassStartResponse;
import com.mongkids.domain.attendance.dto.ClassStatus;
import com.mongkids.domain.attendance.entity.ClassEnd;
import com.mongkids.domain.attendance.entity.ClassSeries;
import com.mongkids.domain.attendance.entity.ClassSession;
import com.mongkids.domain.attendance.entity.ClassStart;
import com.mongkids.domain.attendance.entity.ClassStartStatus;
import com.mongkids.domain.attendance.repository.ClassEndRepository;
import com.mongkids.domain.attendance.repository.ClassSessionRepository;
import com.mongkids.domain.attendance.repository.ClassStartRepository;
import com.mongkids.domain.member.entity.Member;
import com.mongkids.domain.member.service.MemberService;
import com.mongkids.global.exception.BusinessException;
import com.mongkids.global.exception.ErrorCode;
import com.mongkids.global.storage.FileStorage;
import com.mongkids.global.storage.PresignedUpload;

import lombok.RequiredArgsConstructor;

/**
 * 근태 관리 공통 기능과 수업 단위 기록 (EMP-FR-001, 003, 010, 011).
 * 2026-11-18부터 수업 시작·종료는 하루 단위(EMP-FR-020, {@link WorkDayService})로 기록하고,
 * 수업 단위 기록은 새로 만들지 않고 보관·조회만 한다. 남은 승인 대기 건은 관리자가 계속 처리할 수 있다.
 * 직원 기능은 직원(STAFF)·관리자만, 승인·조회 기능은 관리자만 쓴다. 권한은 DB의 현재 역할로 확인한다.
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class AttendanceService {

	static final int RADIUS_METERS = 100;
	static final int MAX_IMAGE_COUNT = 20;
	static final long MAX_IMAGE_SIZE = 10L * 1024 * 1024;
	static final String IMAGE_KEY_PREFIX = "attendance/";
	static final int MAX_SEARCH_DAYS = 31;

	private static final double EARTH_RADIUS_METERS = 6_371_000;
	private static final Map<String, String> IMAGE_EXTENSIONS = Map.of(
		"image/jpeg", "jpg",
		"image/png", "png",
		"image/webp", "webp"
	);

	private final ClassSessionRepository classSessionRepository;
	private final ClassStartRepository classStartRepository;
	private final ClassEndRepository classEndRepository;
	private final MemberService memberService;
	private final FileStorage fileStorage;
	private final Clock clock;

	/**
	 * 수업 사진을 S3에 직접 올릴 URL을 발급한다 (EMP-FR-020: 최대 20장, 장당 10MB).
	 */
	public List<ClassEndImageUploadUrlResponse> createImageUploadUrls(Long memberId,
		ClassEndImageUploadUrlRequest request) {
		getStaff(memberId);
		if (request.files().size() > MAX_IMAGE_COUNT) {
			throw new BusinessException(ErrorCode.CLASS_END_IMAGE_COUNT);
		}
		return request.files().stream()
			.map(file -> {
				String extension = IMAGE_EXTENSIONS.get(file.contentType());
				if (extension == null || file.size() <= 0 || file.size() > MAX_IMAGE_SIZE) {
					throw new BusinessException(ErrorCode.INVALID_CLASS_END_IMAGE);
				}
				String imageKey = newImageKey(extension);
				PresignedUpload upload = fileStorage.createUploadUrl(imageKey, file.contentType(), file.size());
				return new ClassEndImageUploadUrlResponse(imageKey, upload.uploadUrl());
			})
			.toList();
	}

	/**
	 * 수업 단위 기록 가운데 남은 승인 대기 목록 (EMP-FR-011). 먼저 등록한 순서.
	 */
	public List<AdminClassSessionResponse> getPendingStarts(Long adminId) {
		memberService.validateAdmin(adminId);
		List<ClassSession> sessions = classStartRepository.findByStatusOrderByStartedAtAsc(ClassStartStatus.PENDING)
			.stream()
			.map(ClassStart::getClassSession)
			.toList();
		return toAdminResponses(sessions);
	}

	/**
	 * 관리자 수업 목록 (EMP-FR-004 수업 할당). 하루 단위 적용 전 수업은 수업 단위 기록도 함께 준다.
	 * 기간은 최대 31일, 직원·기관을 고르지 않으면 전체(직원 미정 수업 포함), unassigned면 직원 미정 수업만 (EMP-FR-021).
	 */
	public List<AdminClassSessionResponse> getClassRecords(Long adminId, LocalDate from, LocalDate to,
		Long staffId, boolean unassigned, Long institutionId) {
		memberService.validateAdmin(adminId);
		validateSearchPeriod(from, to);
		return toAdminResponses(classSessionRepository.searchForAdmin(from, to, staffId, unassigned, institutionId));
	}

	@Transactional
	public AdminClassSessionResponse approveStart(Long adminId, Long classSessionId) {
		Member admin = getAdmin(adminId);
		ClassStart start = getPendingStart(classSessionId);
		start.approve(admin, LocalDateTime.now(clock));
		return toAdminResponse(start.getClassSession());
	}

	/**
	 * 수동 등록을 반려한다 (EMP-FR-011). 이미 제출한 수업 종료 기록은 지우지 않는다 (EMP-FR-010).
	 */
	@Transactional
	public AdminClassSessionResponse rejectStart(Long adminId, Long classSessionId, ClassStartReasonRequest request) {
		Member admin = getAdmin(adminId);
		ClassStart start = getPendingStart(classSessionId);
		start.reject(admin, request.reason(), LocalDateTime.now(clock));
		return toAdminResponse(start.getClassSession());
	}

	private ClassStart getPendingStart(Long classSessionId) {
		ClassStart start = classStartRepository.findByClassSessionId(classSessionId)
			.orElseThrow(() -> new BusinessException(ErrorCode.CLASS_START_NOT_FOUND));
		if (!start.isPending()) {
			throw new BusinessException(ErrorCode.CLASS_START_NOT_PENDING);
		}
		return start;
	}

	/**
	 * 수업 체크를 쓸 수 있는 직원 (STAFF·ADMIN).
	 */
	Member getStaff(Long memberId) {
		Member member = memberService.getActiveMember(memberId);
		if (!member.getRole().canWritePost()) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		return member;
	}

	Member getAdmin(Long memberId) {
		Member member = memberService.getActiveMember(memberId);
		if (!member.getRole().isAdmin()) {
			throw new BusinessException(ErrorCode.FORBIDDEN);
		}
		return member;
	}

	void validateSearchPeriod(LocalDate from, LocalDate to) {
		if (to.isBefore(from) || from.plusDays(MAX_SEARCH_DAYS).isBefore(to)) {
			throw new BusinessException(ErrorCode.INVALID_INPUT);
		}
	}

	private AdminClassSessionResponse toAdminResponse(ClassSession session) {
		return toAdminResponses(List.of(session)).get(0);
	}

	/**
	 * 수업마다 수업 단위 시작·종료 기록을 붙인다. 수업 단위 기록은 더 이상 정정할 수 없다.
	 * 하루 기록 조회({@link WorkDayService})도 하루 단위 적용 전 날짜에 이것을 쓴다.
	 */
	List<ClassSessionResponse> toClassResponses(List<ClassSession> sessions) {
		List<Long> ids = sessions.stream().map(ClassSession::getId).toList();
		Map<Long, ClassStart> starts = classStartRepository.findByClassSessionIdIn(ids).stream()
			.collect(Collectors.toMap(start -> start.getClassSession().getId(), Function.identity()));
		Map<Long, ClassEnd> ends = classEndRepository.findByClassSessionIdIn(ids).stream()
			.collect(Collectors.toMap(end -> end.getClassSession().getId(), Function.identity()));

		return sessions.stream()
			.map(session -> {
				ClassStart start = starts.get(session.getId());
				ClassEnd end = ends.get(session.getId());
				ClassEndResponse endResponse = end == null ? null : ClassEndResponse.of(end, fileStorage::getUrl, false);
				return ClassSessionResponse.of(session, ClassStatus.of(start, end),
					start == null ? null : ClassStartResponse.from(start), endResponse);
			})
			.toList();
	}

	// 수업 할당(ClassSessionService)도 같은 응답을 쓴다
	List<AdminClassSessionResponse> toAdminResponses(List<ClassSession> sessions) {
		List<ClassSessionResponse> responses = toClassResponses(sessions);
		return IntStream.range(0, sessions.size())
			.mapToObj(i -> {
				ClassSession session = sessions.get(i);
				Member staff = session.getStaff();
				ClassSeries series = session.getSeries();
				return new AdminClassSessionResponse(staff == null ? null : staff.getId(),
					staff == null ? null : staff.getName(), session.getInstitution().getId(),
					series == null ? null : series.getId(), responses.get(i));
			})
			.toList();
	}

	/**
	 * 업로드 URL로 실제 올라간 수업 사진인지 확인한다. 1장 이상 20장 이하 (EMP-FR-020).
	 */
	void validateImageKeys(List<String> imageKeys) {
		if (imageKeys.isEmpty() || imageKeys.size() > MAX_IMAGE_COUNT) {
			throw new BusinessException(ErrorCode.CLASS_END_IMAGE_COUNT);
		}
		if (new HashSet<>(imageKeys).size() != imageKeys.size()) {
			throw new BusinessException(ErrorCode.INVALID_CLASS_END_IMAGE);
		}
		for (String imageKey : imageKeys) {
			if (!imageKey.startsWith(IMAGE_KEY_PREFIX)) {
				throw new BusinessException(ErrorCode.INVALID_CLASS_END_IMAGE);
			}
			long size = fileStorage.findSize(imageKey)
				.orElseThrow(() -> new BusinessException(ErrorCode.INVALID_CLASS_END_IMAGE));
			if (size > MAX_IMAGE_SIZE) {
				throw new BusinessException(ErrorCode.INVALID_CLASS_END_IMAGE);
			}
		}
	}

	private String newImageKey(String extension) {
		YearMonth now = YearMonth.now(clock);
		return "%s%d/%02d/%s.%s".formatted(IMAGE_KEY_PREFIX, now.getYear(), now.getMonthValue(), UUID.randomUUID(),
			extension);
	}

	/**
	 * 두 좌표 사이 거리 (하버사인, m 단위 반올림).
	 */
	static int distanceMeters(double lat1, double lng1, double lat2, double lng2) {
		double dLat = Math.toRadians(lat2 - lat1);
		double dLng = Math.toRadians(lng2 - lng1);
		double a = Math.sin(dLat / 2) * Math.sin(dLat / 2)
			+ Math.cos(Math.toRadians(lat1)) * Math.cos(Math.toRadians(lat2)) * Math.sin(dLng / 2) * Math.sin(dLng / 2);
		return (int)Math.round(2 * EARTH_RADIUS_METERS * Math.asin(Math.sqrt(a)));
	}
}
