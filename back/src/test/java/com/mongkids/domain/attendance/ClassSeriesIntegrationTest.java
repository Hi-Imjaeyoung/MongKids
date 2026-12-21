package com.mongkids.domain.attendance;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.BDDMockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Primary;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.mongkids.domain.attendance.entity.ClassSeries;
import com.mongkids.domain.attendance.entity.ClassSession;
import com.mongkids.domain.attendance.entity.ClassStart;
import com.mongkids.domain.attendance.entity.DayStart;
import com.mongkids.domain.attendance.entity.GeoPoint;
import com.mongkids.domain.attendance.entity.Institution;
import com.mongkids.domain.attendance.entity.InstitutionRegion;
import com.mongkids.domain.member.dto.LoginMemberResponse;
import com.mongkids.domain.member.dto.SocialLoginRequest;
import com.mongkids.domain.member.entity.Member;
import com.mongkids.domain.member.entity.MemberRole;
import com.mongkids.domain.member.entity.Provider;
import com.mongkids.domain.member.repository.MemberRepository;
import com.mongkids.domain.member.service.MemberService;
import com.mongkids.global.map.DrivingRouteClient;
import com.mongkids.global.map.DrivingRouteClient.DrivingRoute;
import com.mongkids.global.map.DrivingRouteClient.RouteNotFoundException;
import com.mongkids.global.security.JwtProvider;
import com.mongkids.global.security.TokenCookieManager;

import jakarta.persistence.EntityManager;
import jakarta.servlet.http.Cookie;
import tools.jackson.databind.ObjectMapper;

/**
 * 정기 수업 묶음 담당 직원 추천·배정 (EMP-FR-022~024). 길찾기는 가짜로 바꿔 끼운다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ClassSeriesIntegrationTest {

	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
	// 월요일
	private static final LocalDate TODAY = LocalDate.of(2026, 11, 2);
	private static final double SUN_LAT = 37.5;
	private static final double STAR_LAT = 37.6;
	private static final double FOREST_LAT = 37.7;
	private static final double LNG = 127.0;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private MemberService memberService;

	@Autowired
	private MemberRepository memberRepository;

	@Autowired
	private JwtProvider jwtProvider;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private EntityManager entityManager;

	@Autowired
	private FixedClock clock;

	@MockitoBean
	private DrivingRouteClient drivingRouteClient;

	private Institution sun;
	private Institution star;
	private Institution forest;
	private Cookie admin;

	@TestConfiguration
	static class TestClockConfig {

		@Bean
		@Primary
		FixedClock testClock() {
			return new FixedClock();
		}
	}

	@BeforeEach
	void setUp() {
		clock.set(TODAY, LocalTime.of(9, 0));
		sun = institution("해님어린이집", SUN_LAT);
		star = institution("별빛유치원", STAR_LAT);
		forest = institution("숲속어린이집", FOREST_LAT);
		admin = tokenCookie(register("9", MemberRole.ADMIN));
		// 별빛 → 해님 20분, 숲속 → 해님 25분, 나머지 10분
		given(drivingRouteClient.findRoute(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
			.willAnswer(invocation -> {
				double from = invocation.getArgument(0);
				double to = invocation.getArgument(2);
				if (from == STAR_LAT && to == SUN_LAT) {
					return new DrivingRoute(20 * 60, 8000);
				}
				if (from == FOREST_LAT && to == SUN_LAT) {
					return new DrivingRoute(24 * 60 + 30, 9000);
				}
				return new DrivingRoute(10 * 60, 4000);
			});
	}

	@Test
	@DisplayName("반복 등록은 정기 수업을 만들고, 미정 묶음 추천은 수업 수 → 추가 이동 순, 겹침·이동 부족은 사유와 함께 빼며, 이동 시간은 저장해 다시 쓴다")
	void suggestAndAssign() throws Exception {
		// given: 해님어린이집 달님반, 월 14:00–14:50, 11/2 ~ 11/16 (3회), 직원 미정
		createSeries(null, TODAY, TODAY.plusDays(14)).andExpect(status().isCreated());
		Long seriesId = singleSeries().getId();
		assertThat(count("select count(s) from ClassSession s where s.series.id = " + seriesId)).isEqualTo(3);

		LoginMemberResponse withStar = register("1", MemberRole.STAFF);
		LoginMemberResponse free = register("2", MemberRole.STAFF);
		LoginMemberResponse overlapped = register("3", MemberRole.STAFF);
		LoginMemberResponse tight = register("4", MemberRole.STAFF);
		LoginMemberResponse sameInstitution = register("5", MemberRole.STAFF);
		register("6", MemberRole.MEMBER);
		for (int week = 0; week < 3; week++) {
			LocalDate monday = TODAY.plusWeeks(week);
			// 직원1: 별빛 12:00–13:00 → 해님 20분, 13:20 도착
			session(withStar, star, monday, "12:00", "13:00");
			// 직원4: 숲속 13:00–13:40 → 해님 25분, 여유 17분이라 도착 못 함
			session(tight, forest, monday, "13:00", "13:40");
			// 직원5: 같은 기관 10:00–11:00, 이동 0분
			session(sameInstitution, sun, monday, "10:00", "11:00");
		}
		// 직원3: 11/9만 같은 시간 수업
		session(overlapped, star, TODAY.plusWeeks(1), "14:30", "15:30");

		// when / then: 미정 묶음 목록
		mockMvc.perform(get("/api/v1/admin/attendance/series/unassigned").cookie(admin))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(1))
			.andExpect(jsonPath("$.data[0].seriesId").value(seriesId))
			.andExpect(jsonPath("$.data[0].institutionName").value("해님어린이집"))
			.andExpect(jsonPath("$.data[0].institutionRegion").value("CHEOIN"))
			.andExpect(jsonPath("$.data[0].daysOfWeek[0]").value("MONDAY"))
			.andExpect(jsonPath("$.data[0].unassignedCount").value(3))
			.andExpect(jsonPath("$.data[0].nextDate").value("2026-11-02"))
			.andExpect(jsonPath("$.data[0].lastUnassignedDate").value("2026-11-16"));

		// 추천: 직원2(0회) → 직원5(3회, 이동 0분) → 직원1(3회, 이동 20분)
		suggestions(seriesId)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.weekCount").value(3))
			.andExpect(jsonPath("$.data.series.unassignedCount").value(3))
			.andExpect(jsonPath("$.data.candidates.length()").value(3))
			.andExpect(jsonPath("$.data.candidates[0].staffId").value(free.id()))
			.andExpect(jsonPath("$.data.candidates[0].rank").value(1))
			.andExpect(jsonPath("$.data.candidates[0].weeklyAverage").value(0.0))
			.andExpect(jsonPath("$.data.candidates[0].neighbors.length()").value(0))
			.andExpect(jsonPath("$.data.candidates[1].staffId").value(sameInstitution.id()))
			.andExpect(jsonPath("$.data.candidates[1].weeklyAverage").value(1.0))
			.andExpect(jsonPath("$.data.candidates[1].extraTravelAverage").value(0.0))
			.andExpect(jsonPath("$.data.candidates[2].staffId").value(withStar.id()))
			.andExpect(jsonPath("$.data.candidates[2].classCount").value(3))
			.andExpect(jsonPath("$.data.candidates[2].extraTravelAverage").value(20.0))
			.andExpect(jsonPath("$.data.candidates[2].extraTravelMax").value(20))
			.andExpect(jsonPath("$.data.candidates[2].neighbors[0].position").value("BEFORE"))
			.andExpect(jsonPath("$.data.candidates[2].neighbors[0].institutionName").value("별빛유치원"))
			.andExpect(jsonPath("$.data.candidates[2].neighbors[0].travelMinutes").value(20))
			.andExpect(jsonPath("$.data.candidates[2].neighbors[0].arrivalTime").value(org.hamcrest.Matchers.startsWith("13:20")))
			.andExpect(jsonPath("$.data.candidates[2].neighbors[0].count").value(3))
			.andExpect(jsonPath("$.data.unavailable.length()").value(2))
			.andExpect(jsonPath("$.data.unavailable[0].staffId").value(overlapped.id()))
			.andExpect(jsonPath("$.data.unavailable[0].reasons[0].type").value("OVERLAP"))
			.andExpect(jsonPath("$.data.unavailable[0].reasons[0].count").value(1))
			.andExpect(jsonPath("$.data.unavailable[0].reasons[0].dates[0]").value("2026-11-09"))
			.andExpect(jsonPath("$.data.unavailable[0].reasons[0].institutionName").value("별빛유치원"))
			.andExpect(jsonPath("$.data.unavailable[1].staffId").value(tight.id()))
			.andExpect(jsonPath("$.data.unavailable[1].reasons[0].type").value("TRAVEL_SHORT"))
			.andExpect(jsonPath("$.data.unavailable[1].reasons[0].count").value(3))
			.andExpect(jsonPath("$.data.unavailable[1].reasons[0].requiredMinutes").value(25))
			.andExpect(jsonPath("$.data.unavailable[1].reasons[0].availableMinutes").value(17));

		// 이동 시간은 별빛 → 해님, 숲속 → 해님 두 구간만 조회해 저장하고, 다시 추천해도 새로 조회하지 않는다
		suggestions(seriesId).andExpect(status().isOk());
		then(drivingRouteClient).should(times(2)).findRoute(anyDouble(), anyDouble(), anyDouble(), anyDouble());
		assertThat(count("select count(t) from TravelTime t")).isEqualTo(2);

		// 기관 좌표를 바꾸면 그 기관이 들어간 이동 시간을 지운다. 이름만 바꾸면 그대로
		saveInstitution(star, "별빛유치원 본원", STAR_LAT).andExpect(status().isOk());
		assertThat(count("select count(t) from TravelTime t")).isEqualTo(2);
		saveInstitution(star, "별빛유치원", STAR_LAT + 0.001).andExpect(status().isOk());
		assertThat(count("select count(t) from TravelTime t")).isEqualTo(1);

		// 배정: 배정 불가 직원은 경고 확인 없이는 하나도 배정하지 않고, 추천 직원은 3회 모두 + 정기 수업 담당 직원
		assignSeries(seriesId, overlapped.id())
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("E027"));
		assignSeries(seriesId, free.id())
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(3))
			.andExpect(jsonPath("$.data[0].staffId").value(free.id()));
		entityManager.flush();
		entityManager.clear();
		assertThat(entityManager.find(ClassSeries.class, seriesId).getStaff().getId()).isEqualTo(free.id());
		mockMvc.perform(get("/api/v1/admin/attendance/series/unassigned").cookie(admin))
			.andExpect(jsonPath("$.data.length()").value(0));
		suggestions(seriesId)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("E024"));
	}

	@Test
	@DisplayName("배정 불가 직원은 경고 확인 표시가 있으면 배정하고(시간 겹침 포함), 하루 시작 잠금은 확인해도 거절한다")
	void assignWithWarningsAcknowledged() throws Exception {
		// given: 해님어린이집 월 14:00–14:50, 11/2 ~ 11/9 (2회), 직원 미정
		createSeries(null, TODAY, TODAY.plusWeeks(1)).andExpect(status().isCreated());
		Long seriesId = singleSeries().getId();
		LoginMemberResponse overlapped = register("1", MemberRole.STAFF);
		LoginMemberResponse tight = register("2", MemberRole.STAFF);
		LoginMemberResponse locked = register("3", MemberRole.STAFF);
		session(overlapped, star, TODAY.plusWeeks(1), "14:30", "15:30");
		session(tight, forest, TODAY, "13:00", "13:40");
		session(locked, sun, TODAY, "10:00", "11:00");
		DayStart dayStart = DayStart.of(entityManager.getReference(Member.class, locked.id()), TODAY);
		dayStart.registerByAdmin(sun, entityManager.getReference(Member.class, locked.id()), "테스트",
			TODAY.atTime(8, 0));
		entityManager.persist(dayStart);

		// when / then: 이동 시간 부족도 확인 없이는 거절
		assignSeries(seriesId, tight.id())
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("E027"));
		// 하루 시작 잠금은 경고 확인과 상관없이 거절
		assignSeries(seriesId, locked.id(), true)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("E013"));
		// 시간 겹침도 확인하면 배정
		assignSeries(seriesId, overlapped.id(), true)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.length()").value(2))
			.andExpect(jsonPath("$.data[1].staffId").value(overlapped.id()));
		// 11/9에는 원래 수업과 배정한 수업이 겹친 채 함께 있다
		assertThat(count("select count(s) from ClassSession s where s.staff.id = " + overlapped.id())).isEqualTo(3);

		// 다른 경로(일괄 배정)는 지금처럼 겹치면 거절
		createSeries(null, TODAY.plusWeeks(1), TODAY.plusWeeks(1)).andExpect(status().isCreated());
		ClassSession other = entityManager.createQuery(
				"select s from ClassSession s where s.staff is null", ClassSession.class).getSingleResult();
		mockMvc.perform(put("/api/v1/admin/attendance/classes/staff").cookie(admin)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"classSessionIds", List.of(other.getId()), "staffId", overlapped.id()))))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("E014"));
	}

	@Test
	@DisplayName("교구 대여 정기 수업은 미정 묶음이 아니고, 묶음 수정으로도 직원을 둘 수 없다")
	void rentalSeries() throws Exception {
		// given
		Map<String, Object> body = new java.util.HashMap<>(Map.of(
			"institutionId", sun.getId(), "firstDate", TODAY.toString(), "lastDate", TODAY.plusWeeks(1).toString(),
			"daysOfWeek", List.of("MONDAY"), "startTime", "14:00", "endTime", "14:50", "classType", "RENTAL"));
		mockMvc.perform(post("/api/v1/admin/attendance/classes").cookie(admin)
				.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)))
			.andExpect(status().isCreated());
		Long seriesId = singleSeries().getId();
		LoginMemberResponse staff = register("1", MemberRole.STAFF);

		// then
		mockMvc.perform(get("/api/v1/admin/attendance/series/unassigned").cookie(admin))
			.andExpect(jsonPath("$.data.length()").value(0));
		suggestions(seriesId)
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("E024"));
		mockMvc.perform(get("/api/v1/admin/attendance/series/{id}", seriesId).cookie(admin))
			.andExpect(jsonPath("$.data.unassignedUpcomingCount").value(0));
		editSeries(seriesId, TODAY.plusWeeks(1), staff.id())
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("E026"));
		editSeries(seriesId, TODAY.plusWeeks(2), null).andExpect(status().isOk());
	}

	@Test
	@DisplayName("오늘 이후 회차만 대상: 오늘 이미 시작한 회차와 지난 회차는 세지 않고, 한 회만 수정한 배정은 묶음에서 빠진다")
	void upcomingOnly() throws Exception {
		// given: 10/26 ~ 11/16 월요일 14:00 (4회), 오늘 15:00
		createSeries(null, TODAY.minusWeeks(1), TODAY.plusWeeks(2)).andExpect(status().isCreated());
		Long seriesId = singleSeries().getId();
		clock.set(TODAY, LocalTime.of(15, 0));

		// then: 11/9, 11/16 두 회만
		mockMvc.perform(get("/api/v1/admin/attendance/series/unassigned").cookie(admin))
			.andExpect(jsonPath("$.data[0].unassignedCount").value(2))
			.andExpect(jsonPath("$.data[0].nextDate").value("2026-11-09"));

		// 한 회를 직원에게 배정하면 남은 미정은 1회
		LoginMemberResponse staff = register("1", MemberRole.STAFF);
		List<ClassSession> sessions = entityManager.createQuery(
				"select s from ClassSession s where s.series.id = :id and s.classDate = :date", ClassSession.class)
			.setParameter("id", seriesId).setParameter("date", TODAY.plusWeeks(1)).getResultList();
		mockMvc.perform(put("/api/v1/admin/attendance/classes/staff").cookie(admin)
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of(
					"classSessionIds", List.of(sessions.get(0).getId()), "staffId", staff.id()))))
			.andExpect(status().isOk());
		suggestions(seriesId)
			.andExpect(jsonPath("$.data.series.unassignedCount").value(1))
			.andExpect(jsonPath("$.data.weekCount").value(1))
			.andExpect(jsonPath("$.data.candidates[0].staffId").value(staff.id()))
			.andExpect(jsonPath("$.data.candidates[0].classCount").value(0));

		// 지난 미정 회차(10/26)는 묶음 배정 뒤에도 미정으로 남는다
		assignSeries(seriesId, staff.id()).andExpect(jsonPath("$.data.length()").value(1));
		assertThat(count("select count(s) from ClassSession s where s.series.id = " + seriesId
			+ " and s.staff is null")).isEqualTo(2);
	}

	@Test
	@DisplayName("길찾기에 실패하면 502, 없는 정기 수업은 404, 관리자가 아니면 403. 기관을 지우면 정기 수업·이동 시간도 함께 지운다")
	void failures() throws Exception {
		// given
		createSeries(null, TODAY, TODAY).andExpect(status().isCreated());
		Long seriesId = singleSeries().getId();
		LoginMemberResponse staff = register("1", MemberRole.STAFF);
		session(staff, star, TODAY, "12:00", "13:00");
		given(drivingRouteClient.findRoute(anyDouble(), anyDouble(), anyDouble(), anyDouble()))
			.willThrow(new RouteNotFoundException("호출 실패"));

		// then
		suggestions(seriesId)
			.andExpect(status().isBadGateway())
			.andExpect(jsonPath("$.error.code").value("E022"));
		mockMvc.perform(get("/api/v1/admin/attendance/series/{id}/staff-suggestions", 999_999L).cookie(admin))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("E023"));
		mockMvc.perform(get("/api/v1/admin/attendance/series/unassigned").cookie(tokenCookie(staff)))
			.andExpect(status().isForbidden());

		// 앞의 스텁이 예외를 던지므로 호출 없이 다시 스텁한다
		willReturn(new DrivingRoute(600, 4000)).given(drivingRouteClient)
			.findRoute(anyDouble(), anyDouble(), anyDouble(), anyDouble());
		suggestions(seriesId).andExpect(status().isOk());
		assertThat(count("select count(t) from TravelTime t")).isEqualTo(1);
		mockMvc.perform(delete("/api/v1/admin/institutions/{id}", sun.getId()).cookie(admin))
			.andExpect(status().isOk());
		assertThat(count("select count(s) from ClassSeries s")).isZero();
		assertThat(count("select count(t) from TravelTime t")).isZero();
	}

	@Test
	@DisplayName("주 5일 2년 수업을 한 번에 등록하고, 추천을 거쳐 직원 한 명에게 모두 배정한다 (EMP-FR-024)")
	void twoYearWeekdaySeries() throws Exception {
		// given: 2026-11-02(월) ~ 2028-11-02(목) 평일 524회
		LocalDate lastDate = TODAY.plusYears(2);
		List<String> weekdays = List.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY");
		LoginMemberResponse staff = register("1", MemberRole.STAFF);

		// when & then: 하루라도 넘으면 거절
		createSeries(null, TODAY, lastDate.plusDays(1), weekdays)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("C001"));

		createSeries(null, TODAY, lastDate, weekdays)
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.length()").value(524))
			.andExpect(jsonPath("$.data[523].classSession.classDate").value("2028-11-02"));
		Long seriesId = singleSeries().getId();
		suggestions(seriesId)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.candidates[0].staffId").value(staff.id()));
		assignSeries(seriesId, staff.id()).andExpect(status().isOk());

		entityManager.flush();
		entityManager.clear();
		assertThat(count("select count(s) from ClassSession s where s.staff.id = " + staff.id())).isEqualTo(524);
	}

	@Test
	@DisplayName("묶음 수정 기간: 늘리면 늘어난 기간 회차를 만들고(최대 2년), 줄이면 그 뒤 회차를 지우되 지난 회차·오늘 시작한 회차·기록 있는 회차는 그대로 둔다")
	void editPeriod() throws Exception {
		// given: 10/26 ~ 11/16 월요일 14:00 (4회), 직원 미정
		createSeries(null, TODAY.minusWeeks(1), TODAY.plusWeeks(2)).andExpect(status().isCreated());
		Long seriesId = singleSeries().getId();
		mockMvc.perform(get("/api/v1/admin/attendance/series/{id}", seriesId).cookie(admin))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.institutionName").value("해님어린이집"))
			.andExpect(jsonPath("$.data.lastDate").value("2026-11-16"))
			.andExpect(jsonPath("$.data.maxLastDate").value("2028-10-26"))
			.andExpect(jsonPath("$.data.upcomingCount").value(3))
			.andExpect(jsonPath("$.data.unassignedUpcomingCount").value(3))
			.andExpect(jsonPath("$.data.staffId").doesNotExist());
		// 기관 표에 진행 중 정기 수업이 함께 온다 (EMP-SCR-006)
		mockMvc.perform(get("/api/v1/admin/institutions").cookie(admin))
			.andExpect(jsonPath("$.data[?(@.name == '해님어린이집')].series[0].seriesId").value(seriesId.intValue()))
			.andExpect(jsonPath("$.data[?(@.name == '해님어린이집')].series[0].daysOfWeek[0]").value("MONDAY"))
			.andExpect(jsonPath("$.data[?(@.name == '별빛유치원')].series.length()").value(0));
		// 회차 목록에 정기 수업 id가 함께 온다
		mockMvc.perform(get("/api/v1/admin/attendance/classes").cookie(admin)
				.param("from", TODAY.toString()).param("to", TODAY.toString()))
			.andExpect(jsonPath("$.data[0].seriesId").value(seriesId));

		// when: 11/30까지 늘리기
		editPreview(seriesId, TODAY.plusWeeks(4), null)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.createCount").value(2))
			.andExpect(jsonPath("$.data.deleteCount").value(0))
			.andExpect(jsonPath("$.data.staffChangeCount").value(0))
			.andExpect(jsonPath("$.data.staffChanged").value(false));
		editSeries(seriesId, TODAY.plusWeeks(4), null)
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.createCount").value(2));

		// then
		assertThat(count("select count(s) from ClassSession s where s.series.id = " + seriesId)).isEqualTo(6);
		assertThat(singleSeries().getLastDate()).isEqualTo(TODAY.plusWeeks(4));

		// 시작일부터 딱 2년은 되고, 2년 넘게 늘리거나 어제보다 앞으로 줄이면 거절
		editPreview(seriesId, LocalDate.of(2028, 10, 26), null)
			.andExpect(status().isOk());
		editPreview(seriesId, LocalDate.of(2028, 10, 27), null)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("E025"));
		editSeries(seriesId, TODAY.minusDays(2), null)
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("E025"));

		// when: 11/23 회차에 수업 시작 기록, 오늘 15:00(오늘 회차 시작 뒤)에 어제까지로 줄이기
		ClassSession recorded = sessionOn(seriesId, TODAY.plusWeeks(3));
		ClassStart start = ClassStart.of(recorded);
		start.confirmByLocation(new GeoPoint(SUN_LAT, LNG, 30.0, 10), TODAY.plusWeeks(3).atTime(14, 0));
		entityManager.persist(start);
		clock.set(TODAY, LocalTime.of(15, 0));
		editPreview(seriesId, TODAY.minusDays(1), null)
			.andExpect(jsonPath("$.data.deleteCount").value(3))
			.andExpect(jsonPath("$.data.skippedCount").value(1));
		editSeries(seriesId, TODAY.minusDays(1), null).andExpect(status().isOk());

		// then: 지난 10/26, 오늘 시작한 11/2, 기록 있는 11/23만 남는다
		entityManager.flush();
		entityManager.clear();
		List<LocalDate> remaining = entityManager.createQuery(
				"select s.classDate from ClassSession s where s.series.id = :id order by s.classDate", LocalDate.class)
			.setParameter("id", seriesId).getResultList();
		assertThat(remaining).containsExactly(TODAY.minusWeeks(1), TODAY, TODAY.plusWeeks(3));
		assertThat(singleSeries().getLastDate()).isEqualTo(TODAY.minusDays(1));
		// 종료일이 지난 정기 수업은 기관 표에 나오지 않는다
		mockMvc.perform(get("/api/v1/admin/institutions").cookie(admin))
			.andExpect(jsonPath("$.data[?(@.name == '해님어린이집')].series.length()").value(0));
	}

	@Test
	@DisplayName("묶음 수정 직원: 한 회만 고친 회차도 함께 바꾸고, 하루 시작 기록이 있는 날은 그대로 두며, 새 직원과 겹치면 하나도 바꾸지 않는다")
	void editStaff() throws Exception {
		// given: 11/2 ~ 11/23 월요일 14:00 (4회), 직원1. 11/9는 한 회만 직원3으로 고침
		LoginMemberResponse first = register("1", MemberRole.STAFF);
		LoginMemberResponse overlapped = register("2", MemberRole.STAFF);
		LoginMemberResponse oneOff = register("3", MemberRole.STAFF);
		LoginMemberResponse next = register("4", MemberRole.STAFF);
		createSeries(first.id(), TODAY, TODAY.plusWeeks(3)).andExpect(status().isCreated());
		Long seriesId = singleSeries().getId();
		sessionOn(seriesId, TODAY.plusWeeks(1)).assignStaff(entityManager.getReference(Member.class, oneOff.id()));
		// 직원2: 11/16 같은 시간 수업
		session(overlapped, star, TODAY.plusWeeks(2), "14:30", "15:30");
		// 직원1: 오늘 하루 시작 기록
		DayStart dayStart = DayStart.of(entityManager.getReference(Member.class, first.id()), TODAY);
		dayStart.registerByAdmin(sun, entityManager.getReference(Member.class, first.id()), "테스트",
			TODAY.atTime(8, 0));
		entityManager.persist(dayStart);

		// when / then: 겹치는 직원은 미리보기부터 거절하고 아무것도 바꾸지 않는다
		editPreview(seriesId, TODAY.plusWeeks(3), overlapped.id())
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("E014"));
		editSeries(seriesId, TODAY.plusWeeks(3), overlapped.id())
			.andExpect(status().isConflict());
		assertThat(count("select count(s) from ClassSession s where s.staff.id = " + overlapped.id())).isEqualTo(1);

		// 직원4로: 오늘(직원1 하루 시작)은 빼고 3회
		editPreview(seriesId, TODAY.plusWeeks(3), next.id())
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.staffChanged").value(true))
			.andExpect(jsonPath("$.data.staffName").value("직원4"))
			.andExpect(jsonPath("$.data.staffChangeCount").value(3))
			.andExpect(jsonPath("$.data.skippedCount").value(1));
		editSeries(seriesId, TODAY.plusWeeks(3), next.id())
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.staffChangeCount").value(3));
		entityManager.flush();
		entityManager.clear();
		assertThat(sessionOn(seriesId, TODAY).getStaff().getId()).isEqualTo(first.id());
		assertThat(sessionOn(seriesId, TODAY.plusWeeks(1)).getStaff().getId()).isEqualTo(next.id());
		assertThat(singleSeries().getStaff().getId()).isEqualTo(next.id());

		// 미정으로: 직원4 회차 3회가 미정이 되고 오늘 회차는 그대로
		editSeries(seriesId, TODAY.plusWeeks(3), null)
			.andExpect(jsonPath("$.data.staffChangeCount").value(3))
			.andExpect(jsonPath("$.data.skippedCount").value(1));
		entityManager.flush();
		entityManager.clear();
		assertThat(count("select count(s) from ClassSession s where s.series.id = " + seriesId
			+ " and s.staff is null")).isEqualTo(3);
		assertThat(singleSeries().getStaff()).isNull();

		// 같은 값으로 다시 보내면 바뀌는 회차가 없다
		editPreview(seriesId, TODAY.plusWeeks(3), null)
			.andExpect(jsonPath("$.data.staffChanged").value(false))
			.andExpect(jsonPath("$.data.staffChangeCount").value(0))
			.andExpect(jsonPath("$.data.skippedCount").value(0));
	}

	@Test
	@DisplayName("묶음 수정: 늘어난 기간 회차도 새 직원 겹침을 검사하고, 없는 정기 수업은 404, 관리자가 아니면 403")
	void editFailures() throws Exception {
		// given: 11/2 한 회, 직원1. 직원1은 11/9 같은 시간 다른 수업
		LoginMemberResponse staff = register("1", MemberRole.STAFF);
		createSeries(staff.id(), TODAY, TODAY).andExpect(status().isCreated());
		Long seriesId = singleSeries().getId();
		session(staff, star, TODAY.plusWeeks(1), "14:00", "15:00");

		// then
		editSeries(seriesId, TODAY.plusWeeks(1), staff.id())
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("E014"));
		assertThat(count("select count(s) from ClassSession s where s.series.id = " + seriesId)).isEqualTo(1);
		mockMvc.perform(get("/api/v1/admin/attendance/series/{id}", 999_999L).cookie(admin))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("E023"));
		mockMvc.perform(put("/api/v1/admin/attendance/series/{id}", seriesId).cookie(tokenCookie(staff))
				.contentType(MediaType.APPLICATION_JSON)
				.content(objectMapper.writeValueAsString(Map.of("lastDate", TODAY.toString()))))
			.andExpect(status().isForbidden());
	}

	private ResultActions editPreview(Long seriesId, LocalDate lastDate, Long staffId) throws Exception {
		var request = get("/api/v1/admin/attendance/series/{id}/edit-preview", seriesId).cookie(admin)
			.param("lastDate", lastDate.toString());
		if (staffId != null) {
			request.param("staffId", staffId.toString());
		}
		return mockMvc.perform(request);
	}

	private ResultActions editSeries(Long seriesId, LocalDate lastDate, Long staffId) throws Exception {
		Map<String, Object> body = new java.util.HashMap<>(Map.of("lastDate", lastDate.toString()));
		body.put("staffId", staffId);
		return mockMvc.perform(put("/api/v1/admin/attendance/series/{id}", seriesId).cookie(admin)
			.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
	}

	private ClassSession sessionOn(Long seriesId, LocalDate date) {
		return entityManager.createQuery(
				"select s from ClassSession s where s.series.id = :id and s.classDate = :date", ClassSession.class)
			.setParameter("id", seriesId).setParameter("date", date).getSingleResult();
	}

	private ResultActions createSeries(Long staffId, LocalDate firstDate, LocalDate lastDate) throws Exception {
		return createSeries(staffId, firstDate, lastDate, List.of("MONDAY"));
	}

	private ResultActions createSeries(Long staffId, LocalDate firstDate, LocalDate lastDate, List<String> daysOfWeek)
		throws Exception {
		Map<String, Object> body = new java.util.HashMap<>(Map.of(
			"institutionId", sun.getId(), "firstDate", firstDate.toString(), "lastDate", lastDate.toString(),
			"daysOfWeek", daysOfWeek, "startTime", "14:00", "endTime", "14:50", "target", "달님반"));
		if (staffId != null) {
			body.put("staffId", staffId);
		}
		return mockMvc.perform(post("/api/v1/admin/attendance/classes").cookie(admin)
			.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
	}

	private ResultActions suggestions(Long seriesId) throws Exception {
		return mockMvc.perform(get("/api/v1/admin/attendance/series/{id}/staff-suggestions", seriesId).cookie(admin));
	}

	private ResultActions assignSeries(Long seriesId, Long staffId) throws Exception {
		return assignSeries(seriesId, staffId, false);
	}

	private ResultActions assignSeries(Long seriesId, Long staffId, boolean warningsAcknowledged) throws Exception {
		return mockMvc.perform(put("/api/v1/admin/attendance/series/{id}/staff", seriesId).cookie(admin)
			.contentType(MediaType.APPLICATION_JSON)
			.content(objectMapper.writeValueAsString(Map.of("staffId", staffId,
				"warningsAcknowledged", warningsAcknowledged))));
	}

	private ResultActions saveInstitution(Institution target, String name, double latitude) throws Exception {
		return mockMvc.perform(put("/api/v1/admin/institutions/{id}", target.getId()).cookie(admin)
			.contentType(MediaType.APPLICATION_JSON)
			.content(objectMapper.writeValueAsString(Map.of(
				"name", name, "address", "서울시 어딘가", "latitude", latitude, "longitude", LNG, "region", "OTHER"))));
	}

	private ClassSeries singleSeries() {
		return entityManager.createQuery("select s from ClassSeries s", ClassSeries.class).getSingleResult();
	}

	private Institution institution(String name, double latitude) {
		Institution institution = Institution.builder().name(name).address("서울시 어딘가").latitude(latitude)
			.longitude(LNG).region(InstitutionRegion.CHEOIN).build();
		entityManager.persist(institution);
		return institution;
	}

	private void session(LoginMemberResponse staff, Institution at, LocalDate date, String start, String end) {
		entityManager.persist(ClassSession.builder()
			.institution(at)
			.staff(entityManager.getReference(Member.class, staff.id()))
			.classDate(date)
			.startTime(LocalTime.parse(start))
			.endTime(LocalTime.parse(end))
			.build());
	}

	private long count(String jpql) {
		return entityManager.createQuery(jpql, Long.class).getSingleResult();
	}

	private Cookie tokenCookie(LoginMemberResponse member) {
		return new Cookie(TokenCookieManager.COOKIE_NAME, jwtProvider.createToken(member.id(), member.role().name()));
	}

	private LoginMemberResponse register(String providerId, MemberRole role) {
		LoginMemberResponse member = memberService.loginOrRegister(
			new SocialLoginRequest(Provider.KAKAO, providerId, "직원" + providerId, null));
		ReflectionTestUtils.setField(memberRepository.findById(member.id()).orElseThrow(), "role", role);
		return member;
	}

	static class FixedClock extends Clock {

		private Instant instant = Instant.now();

		void set(LocalDate date, LocalTime time) {
			instant = date.atTime(time).atZone(SEOUL).toInstant();
		}

		@Override
		public ZoneId getZone() {
			return SEOUL;
		}

		@Override
		public Clock withZone(ZoneId zone) {
			return this;
		}

		@Override
		public Instant instant() {
			return instant;
		}
	}
}
