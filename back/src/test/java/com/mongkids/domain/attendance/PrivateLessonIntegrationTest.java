package com.mongkids.domain.attendance;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.LinkedHashMap;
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
import org.springframework.test.util.ReflectionTestUtils;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import com.jayway.jsonpath.JsonPath;
import com.mongkids.domain.member.dto.LoginMemberResponse;
import com.mongkids.domain.member.dto.SocialLoginRequest;
import com.mongkids.domain.member.entity.MemberRole;
import com.mongkids.domain.member.entity.Provider;
import com.mongkids.domain.member.repository.MemberRepository;
import com.mongkids.domain.member.service.MemberService;
import com.mongkids.global.security.JwtProvider;
import com.mongkids.global.security.TokenCookieManager;

import jakarta.servlet.http.Cookie;
import tools.jackson.databind.ObjectMapper;

/**
 * 1:1 수업 수업비 관리 (EMP-FR-028). 시계를 옮겨 가며 진행 회차를 확인한다.
 */
@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class PrivateLessonIntegrationTest {

	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
	// 화요일
	private static final LocalDate START = LocalDate.of(2026, 12, 1);
	private static final String URL = "/api/v1/admin/private-lessons";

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

	private Cookie admin;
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
		clock.set(START, LocalTime.of(9, 0));
		admin = tokenCookie(register("9", MemberRole.ADMIN));
		staff = register("1", MemberRole.STAFF);
	}

	@Test
	@DisplayName("고른 요일의 수업이 끝날 때마다 회차를 세고 4회부터 입금 문자 필요, 체크 칸 보정·입금 완료·종료를 처리한다")
	void lessonCycle() throws Exception {
		// given: 화·목 10:30–11:30, 12/1 시작
		String body = create(lesson("박하늘", staff.id(), "10:30", "11:30"))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.data.cycleNumber").value(1))
			.andExpect(jsonPath("$.data.lessonCount").value(0))
			.andExpect(jsonPath("$.data.monthsKept").value(1))
			.andReturn().getResponse().getContentAsString();
		Integer id = JsonPath.read(body, "$.data.id");

		// when: 12/10(목) 11:30 → 12/1·3·8·10 네 번
		clock.set(LocalDate.of(2026, 12, 10), LocalTime.of(11, 30));
		mockMvc.perform(get(URL).cookie(admin))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data[0].lessonCount").value(4))
			.andExpect(jsonPath("$.data[0].paymentNeeded").value(true))
			.andExpect(jsonPath("$.data[0].staffName").value("직원1"))
			.andExpect(jsonPath("$.data[0].daysOfWeek[1]").value("THURSDAY"));

		// 12/15(화) 수업 끝나면 5/4로 계속 센다
		clock.set(LocalDate.of(2026, 12, 15), LocalTime.of(12, 0));
		mockMvc.perform(get(URL).cookie(admin)).andExpect(jsonPath("$.data[0].lessonCount").value(5));

		// 휴강 두 번: 체크 칸을 눌러 3으로 고침
		put(URL + "/" + id + "/lesson-count", Map.of("count", 3))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.lessonCount").value(3))
			.andExpect(jsonPath("$.data.paymentNeeded").value(false));

		// 정보 창: 교구 대여 사용, 메모
		Map<String, Object> details = new LinkedHashMap<>();
		details.put("parentRequest", "수업 끝나고 문자 주세요");
		details.put("instructorNote", " ");
		details.put("materialRentalUsed", true);
		details.put("makeupUsed", false);
		put(URL + "/" + id + "/details", details)
			.andExpect(jsonPath("$.data.materialRentalUsed").value(true))
			.andExpect(jsonPath("$.data.parentRequest").value("수업 끝나고 문자 주세요"))
			.andExpect(jsonPath("$.data.instructorNote").doesNotExist());

		// 12/17(목) 수업 뒤 4회 → 입금 완료하면 다음 회차, 회차·교구 대여 처음으로
		clock.set(LocalDate.of(2026, 12, 17), LocalTime.of(12, 0));
		mockMvc.perform(post(URL + "/" + id + "/payments").cookie(admin))
			.andExpect(status().isOk())
			.andExpect(jsonPath("$.data.cycleNumber").value(2))
			.andExpect(jsonPath("$.data.lessonCount").value(0))
			.andExpect(jsonPath("$.data.materialRentalUsed").value(false))
			.andExpect(jsonPath("$.data.lastPaidAt").value("2026-12-17T12:00:00"));

		// 다음 주 화요일 수업이 끝나면 1회
		clock.set(LocalDate.of(2026, 12, 22), LocalTime.of(11, 30));
		mockMvc.perform(get(URL).cookie(admin)).andExpect(jsonPath("$.data[0].lessonCount").value(1));

		// 종료하면 목록에서 빠지고 더 고칠 수 없다
		mockMvc.perform(post(URL + "/" + id + "/end").cookie(admin)).andExpect(status().isOk());
		mockMvc.perform(get(URL).cookie(admin)).andExpect(jsonPath("$.data.length()").value(0));
		mockMvc.perform(post(URL + "/" + id + "/payments").cookie(admin))
			.andExpect(status().isConflict())
			.andExpect(jsonPath("$.error.code").value("E029"));
	}

	@Test
	@DisplayName("삭제하면 목록에서 빠지고, 다시 지우면 찾을 수 없다")
	void deleteLesson() throws Exception {
		String body = create(lesson("박하늘", staff.id(), "10:30", "11:30"))
			.andReturn().getResponse().getContentAsString();
		Integer id = JsonPath.read(body, "$.data.id");

		mockMvc.perform(delete(URL + "/" + id).cookie(admin)).andExpect(status().isOk());

		mockMvc.perform(get(URL).cookie(admin)).andExpect(jsonPath("$.data.length()").value(0));
		mockMvc.perform(delete(URL + "/" + id).cookie(admin))
			.andExpect(status().isNotFound())
			.andExpect(jsonPath("$.error.code").value("E028"));
	}

	@Test
	@DisplayName("입금 문자가 필요한 수업이 목록 위로 온다")
	void paymentNeededFirst() throws Exception {
		create(lesson("가나", staff.id(), "10:00", "11:00")).andExpect(status().isCreated());
		clock.set(START.plusDays(7), LocalTime.of(9, 0));
		create(lesson("다라", staff.id(), "10:00", "11:00")).andExpect(status().isCreated());

		// 12/10 12:00: 가나 4회, 다라 2회(12/8·10)
		clock.set(LocalDate.of(2026, 12, 10), LocalTime.of(12, 0));
		mockMvc.perform(get(URL).cookie(admin))
			.andExpect(jsonPath("$.data[0].childName").value("가나"))
			.andExpect(jsonPath("$.data[0].paymentNeeded").value(true))
			.andExpect(jsonPath("$.data[1].childName").value("다라"))
			.andExpect(jsonPath("$.data[1].lessonCount").value(2));
	}

	@Test
	@DisplayName("끝 시각이 시작보다 이르거나, 직원이 아닌 회원을 강사로 고르거나, 관리자가 아니면 거절한다")
	void rejects() throws Exception {
		create(lesson("박하늘", staff.id(), "11:30", "10:30"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("E030"));

		LoginMemberResponse user = register("5", MemberRole.MEMBER);
		create(lesson("박하늘", user.id(), "10:30", "11:30"))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("E015"));

		mockMvc.perform(get(URL).cookie(tokenCookie(staff))).andExpect(status().isForbidden());
	}

	private Map<String, Object> lesson(String childName, Long staffId, String startTime, String endTime) {
		Map<String, Object> body = new LinkedHashMap<>();
		body.put("childName", childName);
		body.put("staffId", staffId);
		body.put("daysOfWeek", List.of("TUESDAY", "THURSDAY"));
		body.put("startTime", startTime);
		body.put("endTime", endTime);
		body.put("startDate", LocalDate.now(clock).toString());
		body.put("monthlyFee", 240000);
		return body;
	}

	private ResultActions create(Map<String, Object> body) throws Exception {
		return mockMvc.perform(post(URL).cookie(admin).contentType(MediaType.APPLICATION_JSON)
			.content(objectMapper.writeValueAsString(body)));
	}

	private ResultActions put(String url, Map<String, Object> body) throws Exception {
		return mockMvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(url)
			.cookie(admin).contentType(MediaType.APPLICATION_JSON).content(objectMapper.writeValueAsString(body)));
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
