package com.mongkids.domain.dashboard;

import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Clock;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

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
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.mongkids.domain.member.dto.LoginMemberResponse;
import com.mongkids.domain.member.dto.SocialLoginRequest;
import com.mongkids.domain.member.entity.MemberRole;
import com.mongkids.domain.member.entity.Provider;
import com.mongkids.domain.member.repository.MemberRepository;
import com.mongkids.domain.member.service.MemberService;
import com.mongkids.global.analytics.VisitorStatsClient;
import com.mongkids.global.analytics.VisitorStatsClient.VisitorStats;
import com.mongkids.global.security.JwtProvider;
import com.mongkids.global.security.TokenCookieManager;

import jakarta.servlet.http.Cookie;
import tools.jackson.databind.ObjectMapper;

/**
 * 관리자 대시보드 (EMP-SCR-011): 할 일 목록 (EMP-FR-029), 이번 주 현황 (EMP-FR-030).
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class DashboardIntegrationTest {

	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
	private static final String URL = "/api/v1/admin/dashboard";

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
	private FixedClock clock;

	@MockitoBean
	private VisitorStatsClient visitorStatsClient;

	private LoginMemberResponse admin;
	private LoginMemberResponse staff;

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
		admin = register("9", MemberRole.ADMIN);
		staff = register("1", MemberRole.STAFF);
	}

	@Test
	@DisplayName("할 일: 입금 문자가 필요한 1:1 수업과 신규 상담만 모으고, 상담을 처리하면 빠진다")
	void todos() throws Exception {
		// given: 12/1(화) 시작 화·목 수업 → 12/10 11:30에 4회, 12/8 시작 수업은 2회
		clock.set(LocalDate.of(2026, 12, 1), LocalTime.of(9, 0));
		createLesson("박하늘");
		clock.set(LocalDate.of(2026, 12, 8), LocalTime.of(9, 0));
		createLesson("이도윤");
		clock.set(LocalDate.of(2026, 12, 10), LocalTime.of(11, 30));
		String created = mockMvc.perform(post("/api/v1/institution-consultations").contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"institutionName": "몽키즈 어린이집", "preferredDays": ["MONDAY"], "preferredTime": "오후 2시",
					 "childAgeGroups": ["AGE_4"], "childCount": 15, "phone": "010-1234-5678", "privacyAgreed": true}
					"""))
			.andExpect(status().isCreated())
			.andReturn().getResponse().getContentAsString();
		Integer consultationId = JsonPath.read(created, "$.data.id");

		// when & then
		mockMvc.perform(get(URL + "/todos").cookie(cookie(admin)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.payments.length()").value(1))
			.andExpect(jsonPath("$.data.payments[0].childName").value("박하늘"))
			.andExpect(jsonPath("$.data.payments[0].lessonCount").value(4))
			.andExpect(jsonPath("$.data.pendingDays.length()").value(0))
			.andExpect(jsonPath("$.data.consultations.length()").value(1))
			.andExpect(jsonPath("$.data.consultations[0].title").value("몽키즈 어린이집"));

		// 상담을 연락 완료로 바꾸면 할 일에서 빠진다
		mockMvc.perform(put("/api/v1/admin/consultations/" + consultationId + "/status").cookie(cookie(admin))
				.contentType(MediaType.APPLICATION_JSON).content("{\"status\": \"CONTACTED\"}"))
			.andExpect(status().isOk());
		mockMvc.perform(get(URL + "/todos").cookie(cookie(admin)))
			.andExpect(jsonPath("$.data.consultations.length()").value(0));
	}

	@Test
	@DisplayName("이번 주 현황: 회원 수와 오늘 가입 수, 방문자 수를 요일 7칸으로 돌려준다")
	void stats() throws Exception {
		// given: 시계는 지금. 이 테스트에서 가입한 회원은 관리자·직원·회원 3명, 모두 오늘
		register("5", MemberRole.MEMBER);
		LocalDate today = LocalDate.now(clock);
		LocalDate monday = today.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY));
		int todayIndex = today.getDayOfWeek().getValue() - 1;
		given(visitorStatsClient.fetch(monday, today))
			.willReturn(Optional.of(new VisitorStats(120, 100, List.of(40L, 50L))));

		// when & then
		mockMvc.perform(get(URL + "/stats").cookie(cookie(admin)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.weekStart").value(monday.toString()))
			.andExpect(jsonPath("$.data.today").value(today.toString()))
			.andExpect(jsonPath("$.data.members.total").value(3))
			.andExpect(jsonPath("$.data.members.weekTotal").value(3))
			.andExpect(jsonPath("$.data.members.daily.length()").value(7))
			.andExpect(jsonPath("$.data.members.daily[" + todayIndex + "]").value(3))
			.andExpect(jsonPath("$.data.likes.total").value(0))
			.andExpect(jsonPath("$.data.reviews.total").value(0))
			.andExpect(jsonPath("$.data.visitors.total").value(120))
			.andExpect(jsonPath("$.data.visitors.previousTotal").value(100))
			.andExpect(jsonPath("$.data.visitors.daily.length()").value(7))
			.andExpect(jsonPath("$.data.visitors.daily[1]").value(50))
			.andExpect(jsonPath("$.data.visitors.daily[6]").value(0));
	}

	@Test
	@DisplayName("방문자 수를 가져오지 못하면 visitors는 비고 나머지는 그대로 준다")
	void statsWithoutVisitors() throws Exception {
		given(visitorStatsClient.fetch(any(), any())).willReturn(Optional.empty());

		mockMvc.perform(get(URL + "/stats").cookie(cookie(admin)))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.members.total").value(2))
			.andExpect(jsonPath("$.data.visitors").doesNotExist());
	}

	@Test
	@DisplayName("관리자가 아니면 거절한다")
	void rejectsNonAdmin() throws Exception {
		mockMvc.perform(get(URL + "/todos").cookie(cookie(staff))).andExpect(status().isForbidden());
		mockMvc.perform(get(URL + "/stats").cookie(cookie(staff))).andExpect(status().isForbidden());
	}

	private void createLesson(String childName) throws Exception {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("childName", childName);
		body.put("staffId", staff.id());
		body.put("daysOfWeek", List.of("TUESDAY", "THURSDAY"));
		body.put("startTime", "10:30");
		body.put("endTime", "11:30");
		body.put("startDate", LocalDate.now(clock).toString());
		body.put("monthlyFee", 240000);
		mockMvc.perform(post("/api/v1/admin/private-lessons").cookie(cookie(admin))
				.contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)))
			.andExpect(status().isCreated());
	}

	private Cookie cookie(LoginMemberResponse member) {
		return new Cookie(TokenCookieManager.COOKIE_NAME, jwtProvider.createToken(member.id(), member.role().name()));
	}

	private LoginMemberResponse register(String providerId, MemberRole role) {
		LoginMemberResponse member = memberService.loginOrRegister(
			new SocialLoginRequest(Provider.KAKAO, providerId, "회원" + providerId, null));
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
