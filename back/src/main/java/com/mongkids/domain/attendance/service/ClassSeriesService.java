package com.mongkids.domain.attendance.service;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.time.temporal.TemporalAdjusters;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.mongkids.domain.attendance.dto.AdminClassSessionResponse;
import com.mongkids.domain.attendance.dto.ClassSeriesResponse;
import com.mongkids.domain.attendance.dto.SeriesEditRequest;
import com.mongkids.domain.attendance.dto.SeriesEditResponse;
import com.mongkids.domain.attendance.dto.SeriesStaffAssignRequest;
import com.mongkids.domain.attendance.dto.SeriesStaffSuggestionResponse;
import com.mongkids.domain.attendance.dto.SeriesStaffSuggestionResponse.Candidate;
import com.mongkids.domain.attendance.dto.SeriesStaffSuggestionResponse.Neighbor;
import com.mongkids.domain.attendance.dto.SeriesStaffSuggestionResponse.Position;
import com.mongkids.domain.attendance.dto.SeriesStaffSuggestionResponse.Reason;
import com.mongkids.domain.attendance.dto.SeriesStaffSuggestionResponse.ReasonType;
import com.mongkids.domain.attendance.dto.SeriesStaffSuggestionResponse.Unavailable;
import com.mongkids.domain.attendance.dto.UnassignedSeriesResponse;
import com.mongkids.domain.attendance.entity.ClassSeries;
import com.mongkids.domain.attendance.entity.ClassSession;
import com.mongkids.domain.attendance.entity.Institution;
import com.mongkids.domain.attendance.repository.ClassEndRepository;
import com.mongkids.domain.attendance.repository.ClassSeriesRepository;
import com.mongkids.domain.attendance.repository.ClassSessionRepository;
import com.mongkids.domain.attendance.repository.ClassSessionRepository.SeriesUnassignedCount;
import com.mongkids.domain.attendance.repository.ClassStartAttemptRepository;
import com.mongkids.domain.attendance.repository.ClassStartRepository;
import com.mongkids.domain.attendance.repository.DayStartRepository;
import com.mongkids.domain.attendance.service.TravelTimeService.Route;
import com.mongkids.domain.member.entity.Member;
import com.mongkids.domain.member.service.MemberService;
import com.mongkids.global.exception.BusinessException;
import com.mongkids.global.exception.ErrorCode;

import lombok.RequiredArgsConstructor;

/**
 * 정기 수업(묶음) 단위 담당 직원 추천·배정 (EMP-FR-022, EMP-SCR-007)과 묶음 수정 (EMP-FR-026).
 * 대상은 묶음의 오늘 이후 미정 회차다. 지난 미정 회차는 기존처럼 한 회씩 배정한다(EMP-FR-021).
 * 직원의 출발지·귀가지는 보지 않는다. 그날 첫·마지막 수업이면 그쪽 이동은 계산하지 않는다.
 * 배정 불가 직원도 관리자가 경고를 확인하면 배정할 수 있고, 이 배정에서만 시간 겹침을 허용한다 (사용자 결정 2026-12-07).
 */
@Service
@Transactional(readOnly = true)
@RequiredArgsConstructor
public class ClassSeriesService {

	// 수업 시작 몇 분 전까지 도착해야 하는지
	static final int ARRIVAL_MARGIN_MINUTES = 3;
	private static final int DAYS_PER_WEEK = 7;

	private final ClassSeriesRepository classSeriesRepository;
	private final ClassSessionRepository classSessionRepository;
	private final DayStartRepository dayStartRepository;
	private final ClassStartRepository classStartRepository;
	private final ClassEndRepository classEndRepository;
	private final ClassStartAttemptRepository classStartAttemptRepository;
	private final ClassSessionService classSessionService;
	private final TravelTimeService travelTimeService;
	private final MemberService memberService;
	private final Clock clock;

	/**
	 * 오늘 이후 미정 회차가 남은 정기 수업. 가까운 미정 회차 순이다.
	 */
	public List<UnassignedSeriesResponse> getUnassignedSeries(Long adminId) {
		memberService.validateAdmin(adminId);
		LocalDateTime now = LocalDateTime.now(clock);
		Map<Long, SeriesUnassignedCount> counts = classSessionRepository
			.countUnassignedUpcomingBySeries(now.toLocalDate(), now.toLocalTime()).stream()
			.collect(Collectors.toMap(SeriesUnassignedCount::getSeriesId, Function.identity()));
		if (counts.isEmpty()) {
			return List.of();
		}
		return classSeriesRepository.findByIdIn(counts.keySet()).stream()
			.map(series -> {
				SeriesUnassignedCount count = counts.get(series.getId());
				return UnassignedSeriesResponse.of(series, count.getUnassignedCount(), count.getNextDate(),
					count.getLastDate());
			})
			.sorted(Comparator.comparing(UnassignedSeriesResponse::nextDate)
				.thenComparing(UnassignedSeriesResponse::startTime)
				.thenComparing(UnassignedSeriesResponse::seriesId))
			.toList();
	}

	/**
	 * 담당 직원 추천. 오늘 이후 모든 미정 회차에서 시간이 겹치지 않고, 그날 앞·뒤 수업에서 차로 이동해
	 * 수업 시작 3분 전까지 도착할 수 있는 직원만 후보다. 한 회라도 안 되면 사유와 함께 따로 돌려준다.
	 * 순위는 남은 기간 주 평균 수업 수가 적은 순, 같으면 회차 평균 추가 이동 시간이 짧은 순이다.
	 * 처음 쓰는 구간은 길찾기로 이동 시간을 조회해 저장하므로 쓰기 트랜잭션이다.
	 */
	@Transactional
	public SeriesStaffSuggestionResponse getStaffSuggestions(Long adminId, Long seriesId) {
		memberService.validateAdmin(adminId);
		ClassSeries series = getSeries(seriesId);
		LocalDateTime now = LocalDateTime.now(clock);
		List<ClassSession> targets = getUpcomingTargets(seriesId, now);
		LocalDate weekStart = weekStartOf(targets);
		LocalDate weekEnd = weekEndOf(targets);
		int weekCount = (int)((ChronoUnit.DAYS.between(weekStart, weekEnd) + 1) / DAYS_PER_WEEK);

		List<Candidate> ranked = new ArrayList<>();
		List<Unavailable> unavailable = new ArrayList<>();
		List<Evaluation> candidates = new ArrayList<>();
		for (Evaluation evaluation : evaluateStaffs(memberService.getActiveStaffs(), targets, now)) {
			if (evaluation.reasons().isEmpty()) {
				candidates.add(evaluation);
			} else {
				unavailable.add(new Unavailable(evaluation.staff().getId(), evaluation.staff().getName(),
					evaluation.reasons()));
			}
		}
		candidates.sort(Comparator.comparingLong(Evaluation::classCount)
			.thenComparingLong(Evaluation::extraTravelSum)
			.thenComparing(evaluation -> evaluation.staff().getName())
			.thenComparing(evaluation -> evaluation.staff().getId()));
		for (int i = 0; i < candidates.size(); i++) {
			Evaluation evaluation = candidates.get(i);
			ranked.add(new Candidate(i + 1, evaluation.staff().getId(), evaluation.staff().getName(),
				evaluation.classCount(), round1((double)evaluation.classCount() / weekCount),
				round1((double)evaluation.extraTravelSum() / targets.size()), evaluation.extraTravelMax(),
				evaluation.neighbors()));
		}
		ClassSession last = targets.get(targets.size() - 1);
		return new SeriesStaffSuggestionResponse(
			UnassignedSeriesResponse.of(series, targets.size(), targets.get(0).getClassDate(), last.getClassDate()),
			weekCount, ranked, unavailable);
	}

	/**
	 * 직원마다 오늘 이후 미정 회차에 넣어 본 결과(배정 불가 사유, 추천 값). 직원 순서는 그대로다.
	 * 처음 쓰는 구간은 길찾기로 이동 시간을 조회해 저장한다.
	 */
	private List<Evaluation> evaluateStaffs(List<Member> staffs, List<ClassSession> targets, LocalDateTime now) {
		LocalDate weekStart = weekStartOf(targets);
		LocalDate weekEnd = weekEndOf(targets);
		Map<Long, List<ClassSession>> sessionsByStaff = staffs.isEmpty() ? Map.of()
			: classSessionRepository.findByStaffIdInAndClassDateBetween(
					staffs.stream().map(Member::getId).toList(), weekStart, weekEnd).stream()
				.collect(Collectors.groupingBy(session -> session.getStaff().getId()));

		// 1단계: 회차마다 겹치는 수업과 앞·뒤 수업을 찾고, 필요한 이동 구간을 모은다
		Map<Long, List<Placement>> placements = new LinkedHashMap<>();
		Set<Route> routes = new HashSet<>();
		for (Member staff : staffs) {
			Map<LocalDate, List<ClassSession>> byDate = sessionsByStaff.getOrDefault(staff.getId(), List.of()).stream()
				.collect(Collectors.groupingBy(ClassSession::getClassDate));
			List<Placement> list = new ArrayList<>();
			for (ClassSession target : targets) {
				Placement placement = Placement.of(target, byDate.getOrDefault(target.getClassDate(), List.of()));
				placement.routes().forEach(routes::add);
				list.add(placement);
			}
			placements.put(staff.getId(), list);
		}
		Map<Route, Integer> minutes = travelTimeService.getMinutes(routes);
		LocalDate today = now.toLocalDate();
		boolean includesToday = targets.stream().anyMatch(target -> target.getClassDate().equals(today));

		// 2단계: 직원별로 조건을 확인하고 추천 값을 계산한다
		List<Evaluation> evaluations = new ArrayList<>();
		for (Member staff : staffs) {
			boolean lockedToday = includesToday && dayStartRepository.existsByStaffIdAndWorkDate(staff.getId(), today);
			evaluations.add(evaluate(staff, placements.get(staff.getId()), minutes, lockedToday, today,
				sessionsByStaff.getOrDefault(staff.getId(), List.of()).size()));
		}
		return evaluations;
	}

	private static LocalDate weekStartOf(List<ClassSession> targets) {
		return targets.get(0).getClassDate().with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
	}

	private static LocalDate weekEndOf(List<ClassSession> targets) {
		return targets.get(targets.size() - 1).getClassDate().with(TemporalAdjusters.nextOrSame(DayOfWeek.SUNDAY));
	}

	/**
	 * 오늘 이후 미정 회차를 직원 한 명에게 배정하고 정기 수업의 담당 직원도 바꾼다.
	 * 추천에서 배정 불가 사유(시간 겹침·이동 시간 부족)가 있는 직원은 경고 확인 표시가 있어야 배정하고,
	 * 확인했으면 시간 겹침도 허용한다(이 배정에서만, 사용자 결정 2026-12-07). 하루 시작 잠금은 언제나 지키고,
	 * 하나라도 걸리면 하나도 배정하지 않는다.
	 */
	@Transactional
	public List<AdminClassSessionResponse> assignStaff(Long adminId, Long seriesId, SeriesStaffAssignRequest request) {
		memberService.validateAdmin(adminId);
		ClassSeries series = getSeries(seriesId);
		Member staff = classSessionService.getAssignableStaff(request.staffId());
		LocalDateTime now = LocalDateTime.now(clock);
		List<ClassSession> targets = getUpcomingTargets(seriesId, now);
		if (!request.warningsAcknowledged() && hasWarnings(evaluateStaffs(List.of(staff), targets, now).get(0))) {
			throw new BusinessException(ErrorCode.SERIES_ASSIGN_WARNING_UNCONFIRMED);
		}
		List<AdminClassSessionResponse> assigned = classSessionService.assignStaff(
			targets.stream().map(ClassSession::getId).toList(), staff, request.warningsAcknowledged());
		series.assignStaff(staff);
		return assigned;
	}

	// 경고로 확인받을 사유. 하루 시작 잠금은 확인해도 배정할 수 없어 배정 때 그대로 거절한다
	private static boolean hasWarnings(Evaluation evaluation) {
		return evaluation.reasons().stream().anyMatch(reason -> reason.type() != ReasonType.DAY_LOCKED);
	}

	/**
	 * 정기 수업 한 건 (기관 표 정기 수업 정보, 묶음 수정 화면 초기값, EMP-FR-026).
	 */
	public ClassSeriesResponse getSeriesDetail(Long adminId, Long seriesId) {
		memberService.validateAdmin(adminId);
		ClassSeries series = getSeries(seriesId);
		LocalDateTime now = LocalDateTime.now(clock);
		List<ClassSession> upcoming = classSessionRepository.findUpcomingBySeries(seriesId, now.toLocalDate(),
			now.toLocalTime());
		return ClassSeriesResponse.of(series, maxLastDate(series), upcoming.size(),
			upcoming.stream().filter(ClassSession::isUnassigned).count());
	}

	/**
	 * 묶음 수정으로 바뀔 회차 수 (EMP-FR-026). 수정과 같은 검사를 거쳐, 겹침 등으로 수정할 수 없으면 같은 오류를 낸다.
	 */
	public SeriesEditResponse previewEdit(Long adminId, Long seriesId, SeriesEditRequest request) {
		memberService.validateAdmin(adminId);
		return planEdit(getSeries(seriesId), request, LocalDateTime.now(clock)).toResponse();
	}

	/**
	 * 정기 수업을 묶음 단위로 고친다 (EMP-FR-026): 종료일 늘리기(늘어난 기간 회차 생성)·줄이기(그 뒤 회차 삭제)와
	 * 담당 직원 변경(미정 포함, 한 회만 따로 고친 회차도 함께). 대상은 오늘 이후이면서 수업 시작·종료 기록(시작 시도 포함)이
	 * 없는 회차뿐이고, 하루 시작 기록(EMP-FR-020)이 있는 직원·날짜의 회차는 그대로 둔다.
	 * 새 직원과 시간이 겹치면 하나도 바꾸지 않는다(EMP-FR-004). 요일·시간은 바꾸지 않는다.
	 */
	@Transactional
	public SeriesEditResponse edit(Long adminId, Long seriesId, SeriesEditRequest request) {
		memberService.validateAdmin(adminId);
		ClassSeries series = getSeries(seriesId);
		EditPlan plan = planEdit(series, request, LocalDateTime.now(clock));
		classSessionRepository.deleteAll(plan.deletes());
		plan.staffChanges().forEach(session -> session.assignStaff(plan.staff()));
		classSessionRepository.saveAll(plan.creates());
		series.changeLastDate(request.lastDate());
		series.assignStaff(plan.staff());
		return plan.toResponse();
	}

	/**
	 * 묶음 수정 계산. 회차를 엔티티로 읽어 회차·직원·날짜마다 제외 여부를 정하고, 바꿀 회차·지울 회차·새 회차를 나눈다.
	 */
	private EditPlan planEdit(ClassSeries series, SeriesEditRequest request, LocalDateTime now) {
		LocalDate today = now.toLocalDate();
		LocalDate lastDate = request.lastDate();
		// 지난 날짜로 줄이면 지난 회차가 종료일 뒤에 남으므로 어제까지만 줄일 수 있다
		if (lastDate.isBefore(series.getFirstDate()) || lastDate.isBefore(today.minusDays(1))
			|| maxLastDate(series).isBefore(lastDate)) {
			throw new BusinessException(ErrorCode.INVALID_SERIES_LAST_DATE);
		}
		ClassSessionService.validateRentalStaff(series.getClassType(), request.staffId());
		Member staff = request.staffId() == null ? null : classSessionService.getAssignableStaff(request.staffId());
		Long staffId = staff == null ? null : staff.getId();
		boolean staffChanged = !Objects.equals(staffId, staffIdOf(series.getStaff()));

		List<ClassSession> upcoming = classSessionRepository.findUpcomingBySeries(series.getId(), today,
			now.toLocalTime());
		Set<Long> recorded = findRecordedIds(upcoming);

		// 늘어난 기간: 지금 종료일 다음 날(오늘보다 앞이면 오늘)부터, 이미 회차가 있는 날은 빼고
		Set<LocalDate> existingDates = upcoming.stream().map(ClassSession::getClassDate).collect(Collectors.toSet());
		LocalDate from = series.getLastDate().plusDays(1).isBefore(today) ? today : series.getLastDate().plusDays(1);
		Set<DayOfWeek> days = series.getDays();
		List<LocalDate> newDates = from.isAfter(lastDate) ? List.of() : from.datesUntil(lastDate.plusDays(1))
			.filter(date -> days.contains(date.getDayOfWeek()))
			.filter(date -> !date.equals(today) || series.getStartTime().isAfter(now.toLocalTime()))
			.filter(date -> !existingDates.contains(date))
			.toList();

		Set<DayKey> locked = findLockedDays(upcoming, newDates, staffId);
		List<ClassSession> deletes = new ArrayList<>();
		List<ClassSession> staffChanges = new ArrayList<>();
		long skipped = 0;
		for (ClassSession session : upcoming) {
			boolean beyond = session.getClassDate().isAfter(lastDate);
			boolean needsStaff = staffChanged && !Objects.equals(staffIdOf(session.getStaff()), staffId);
			if (!beyond && !needsStaff) {
				continue;
			}
			LocalDate date = session.getClassDate();
			if (recorded.contains(session.getId())
				|| locked.contains(new DayKey(staffIdOf(session.getStaff()), date))
				|| (!beyond && locked.contains(new DayKey(staffId, date)))) {
				skipped++;
				continue;
			}
			(beyond ? deletes : staffChanges).add(session);
		}
		List<ClassSession> creates = new ArrayList<>();
		for (LocalDate date : newDates) {
			if (locked.contains(new DayKey(staffId, date))) {
				skipped++;
				continue;
			}
			creates.add(ClassSession.builder()
				.series(series)
				.institution(series.getInstitution())
				.staff(staff)
				.classDate(date)
				.startTime(series.getStartTime())
				.endTime(series.getEndTime())
				.target(series.getTarget())
				.classType(series.getClassType())
				.build());
		}
		if (staff != null) {
			validateNoOverlap(staff, Stream.concat(staffChanges.stream(), creates.stream()).toList(), deletes);
		}
		return new EditPlan(lastDate, staff, staffChanged, creates, deletes, staffChanges, skipped);
	}

	private Set<Long> findRecordedIds(List<ClassSession> sessions) {
		if (sessions.isEmpty()) {
			return Set.of();
		}
		List<Long> ids = sessions.stream().map(ClassSession::getId).toList();
		Set<Long> recorded = new HashSet<>(classStartRepository.findClassSessionIdsIn(ids));
		recorded.addAll(classEndRepository.findClassSessionIdsIn(ids));
		recorded.addAll(classStartAttemptRepository.findClassSessionIdsIn(ids));
		return recorded;
	}

	// 하루 시작 기록이 있는 직원·날짜 (EMP-FR-020). 회차의 지금 직원과 새 직원을 함께 본다
	private Set<DayKey> findLockedDays(List<ClassSession> upcoming, List<LocalDate> newDates, Long staffId) {
		Set<Long> staffIds = upcoming.stream()
			.map(session -> staffIdOf(session.getStaff()))
			.filter(Objects::nonNull)
			.collect(Collectors.toCollection(HashSet::new));
		if (staffId != null) {
			staffIds.add(staffId);
		}
		List<LocalDate> dates = Stream.concat(upcoming.stream().map(ClassSession::getClassDate), newDates.stream())
			.toList();
		if (staffIds.isEmpty() || dates.isEmpty()) {
			return Set.of();
		}
		LocalDate first = dates.stream().min(Comparator.naturalOrder()).orElseThrow();
		LocalDate last = dates.stream().max(Comparator.naturalOrder()).orElseThrow();
		return dayStartRepository.findByStaffIdInAndWorkDateBetween(staffIds, first, last).stream()
			.map(dayStart -> new DayKey(dayStart.getStaff().getId(), dayStart.getWorkDate()))
			.collect(Collectors.toSet());
	}

	/**
	 * 새 직원에게 갈 회차가 그 직원의 다른 수업이나 서로와 시간이 겹치면 거절한다 (EMP-FR-004).
	 * 이번에 지울 회차와 직원이 바뀌는 회차 자신은 비교하지 않는다.
	 */
	private void validateNoOverlap(Member staff, List<ClassSession> assigned, List<ClassSession> deletes) {
		if (assigned.isEmpty()) {
			return;
		}
		Set<Long> excluded = Stream.concat(assigned.stream(), deletes.stream())
			.map(ClassSession::getId)
			.filter(Objects::nonNull)
			.collect(Collectors.toSet());
		LocalDate first = assigned.stream().map(ClassSession::getClassDate).min(Comparator.naturalOrder()).orElseThrow();
		LocalDate last = assigned.stream().map(ClassSession::getClassDate).max(Comparator.naturalOrder()).orElseThrow();
		List<ClassSession> existing = classSessionRepository
			.findByStaffIdAndClassDateBetweenOrderByClassDateAscStartTimeAscIdAsc(staff.getId(), first, last).stream()
			.filter(session -> !excluded.contains(session.getId()))
			.toList();
		for (int i = 0; i < assigned.size(); i++) {
			ClassSession session = assigned.get(i);
			boolean overlapped = Stream.concat(existing.stream(), assigned.subList(i + 1, assigned.size()).stream())
				.anyMatch(other -> other.overlaps(session.getClassDate(), session.getStartTime(), session.getEndTime()));
			if (overlapped) {
				throw new BusinessException(ErrorCode.CLASS_SESSION_OVERLAP);
			}
		}
	}

	private static LocalDate maxLastDate(ClassSeries series) {
		return series.getFirstDate().plusMonths(ClassSessionService.MAX_REPEAT_MONTHS);
	}

	private static Long staffIdOf(Member staff) {
		return staff == null ? null : staff.getId();
	}

	private ClassSeries getSeries(Long seriesId) {
		return classSeriesRepository.findWithInstitutionById(seriesId)
			.orElseThrow(() -> new BusinessException(ErrorCode.CLASS_SERIES_NOT_FOUND));
	}

	private List<ClassSession> getUpcomingTargets(Long seriesId, LocalDateTime now) {
		List<ClassSession> targets = classSessionRepository.findUnassignedUpcomingBySeries(seriesId,
			now.toLocalDate(), now.toLocalTime());
		if (targets.isEmpty()) {
			throw new BusinessException(ErrorCode.NO_UNASSIGNED_UPCOMING_CLASS);
		}
		return targets;
	}

	private static Evaluation evaluate(Member staff, List<Placement> placements, Map<Route, Integer> minutes,
		boolean lockedToday, LocalDate today, long classCount) {
		Map<ReasonType, List<Issue>> issues = new EnumMap<>(ReasonType.class);
		Map<NeighborKey, Long> neighbors = new LinkedHashMap<>();
		long extraSum = 0;
		int extraMax = 0;
		for (Placement placement : placements) {
			ClassSession target = placement.target();
			if (placement.overlap() != null) {
				issues.computeIfAbsent(ReasonType.OVERLAP, type -> new ArrayList<>())
					.add(new Issue(target.getClassDate(), placement.overlap(), null, null));
				continue;
			}
			if (lockedToday && target.getClassDate().equals(today)) {
				issues.computeIfAbsent(ReasonType.DAY_LOCKED, type -> new ArrayList<>())
					.add(new Issue(target.getClassDate(), null, null, null));
				continue;
			}
			ClassSession prev = placement.prev();
			ClassSession next = placement.next();
			int before = prev == null ? 0 : minutes.get(new Route(prev.getInstitution(), target.getInstitution()));
			int after = next == null ? 0 : minutes.get(new Route(target.getInstitution(), next.getInstitution()));
			boolean travelShort = false;
			if (prev != null) {
				int available = minutesBetween(prev.getEndTime(), target.getStartTime()) - ARRIVAL_MARGIN_MINUTES;
				if (before > available) {
					issues.computeIfAbsent(ReasonType.TRAVEL_SHORT, type -> new ArrayList<>())
						.add(new Issue(target.getClassDate(), prev, before, available));
					travelShort = true;
				}
			}
			if (next != null && !travelShort) {
				int available = minutesBetween(target.getEndTime(), next.getStartTime()) - ARRIVAL_MARGIN_MINUTES;
				if (after > available) {
					issues.computeIfAbsent(ReasonType.TRAVEL_SHORT, type -> new ArrayList<>())
						.add(new Issue(target.getClassDate(), next, after, available));
					travelShort = true;
				}
			}
			if (travelShort) {
				continue;
			}
			int direct = prev != null && next != null
				? minutes.get(new Route(prev.getInstitution(), next.getInstitution())) : 0;
			int extra = Math.max(0, before + after - direct);
			extraSum += extra;
			extraMax = Math.max(extraMax, extra);
			if (prev != null) {
				neighbors.merge(new NeighborKey(Position.BEFORE, prev.getInstitution().getName(), prev.getStartTime(),
					prev.getEndTime(), before, prev.getEndTime().plusMinutes(before)), 1L, Long::sum);
			}
			if (next != null) {
				neighbors.merge(new NeighborKey(Position.AFTER, next.getInstitution().getName(), next.getStartTime(),
					next.getEndTime(), after, target.getEndTime().plusMinutes(after)), 1L, Long::sum);
			}
		}

		List<Reason> reasons = issues.entrySet().stream()
			.map(entry -> toReason(entry.getKey(), entry.getValue()))
			.toList();
		List<Neighbor> neighborList = neighbors.entrySet().stream()
			.map(entry -> entry.getKey().toNeighbor(entry.getValue()))
			.sorted(Comparator.comparing(Neighbor::position).thenComparing(Neighbor::count, Comparator.reverseOrder()))
			.toList();
		return new Evaluation(staff, classCount, extraSum, extraMax, neighborList, reasons);
	}

	private static Reason toReason(ReasonType type, List<Issue> issues) {
		Issue first = issues.get(0);
		ClassSession other = first.other();
		return new Reason(type, issues.size(), issues.stream().map(Issue::date).toList(),
			other == null ? null : other.getInstitution().getName(),
			other == null ? null : other.getStartTime(),
			other == null ? null : other.getEndTime(),
			first.requiredMinutes(), first.availableMinutes());
	}

	private static int minutesBetween(LocalTime from, LocalTime to) {
		return (int)Duration.between(from, to).toMinutes();
	}

	private static double round1(double value) {
		return Math.round(value * 10) / 10.0;
	}

	/**
	 * 한 직원의 그날 수업 사이에 해당 회차를 넣어 본 결과. 겹치면 앞·뒤 수업은 보지 않는다.
	 */
	private record Placement(ClassSession target, ClassSession overlap, ClassSession prev, ClassSession next) {

		static Placement of(ClassSession target, List<ClassSession> sameDay) {
			Optional<ClassSession> overlap = sameDay.stream()
				.filter(session -> session.overlaps(target.getClassDate(), target.getStartTime(), target.getEndTime()))
				.findFirst();
			if (overlap.isPresent()) {
				return new Placement(target, overlap.get(), null, null);
			}
			ClassSession prev = sameDay.stream()
				.filter(session -> !session.getEndTime().isAfter(target.getStartTime()))
				.max(Comparator.comparing(ClassSession::getEndTime).thenComparing(ClassSession::getStartTime))
				.orElse(null);
			ClassSession next = sameDay.stream()
				.filter(session -> !session.getStartTime().isBefore(target.getEndTime()))
				.min(Comparator.comparing(ClassSession::getStartTime).thenComparing(ClassSession::getEndTime))
				.orElse(null);
			return new Placement(target, null, prev, next);
		}

		List<Route> routes() {
			List<Route> routes = new ArrayList<>();
			Institution at = target.getInstitution();
			if (prev != null) {
				routes.add(new Route(prev.getInstitution(), at));
			}
			if (next != null) {
				routes.add(new Route(at, next.getInstitution()));
			}
			if (prev != null && next != null) {
				routes.add(new Route(prev.getInstitution(), next.getInstitution()));
			}
			return routes;
		}
	}

	private record DayKey(Long staffId, LocalDate date) {
	}

	private record EditPlan(LocalDate lastDate, Member staff, boolean staffChanged, List<ClassSession> creates,
		List<ClassSession> deletes, List<ClassSession> staffChanges, long skipped) {

		SeriesEditResponse toResponse() {
			return new SeriesEditResponse(lastDate, staffIdOf(staff), staff == null ? null : staff.getName(),
				staffChanged, creates.size(), deletes.size(), staffChanges.size(), skipped);
		}
	}

	private record Issue(LocalDate date, ClassSession other, Integer requiredMinutes, Integer availableMinutes) {
	}

	private record NeighborKey(Position position, String institutionName, LocalTime startTime, LocalTime endTime,
		int travelMinutes, LocalTime arrivalTime) {

		Neighbor toNeighbor(long count) {
			return new Neighbor(position, institutionName, startTime, endTime, travelMinutes, arrivalTime, count);
		}
	}

	private record Evaluation(Member staff, long classCount, long extraTravelSum, int extraTravelMax,
		List<Neighbor> neighbors, List<Reason> reasons) {
	}
}
