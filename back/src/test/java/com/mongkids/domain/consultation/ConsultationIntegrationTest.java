package com.mongkids.domain.consultation;

import static org.assertj.core.api.Assertions.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import java.time.LocalDate;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import com.mongkids.domain.consultation.entity.Gender;
import com.mongkids.domain.consultation.entity.InstitutionConsultation;
import com.mongkids.domain.consultation.entity.ParticipantGroup;
import com.mongkids.domain.consultation.entity.PersonalConsultation;
import com.mongkids.domain.consultation.entity.QuoteConsultation;
import com.mongkids.domain.consultation.repository.ConsultationRepository;
import com.mongkids.global.storage.FileStorage;

import tools.jackson.databind.ObjectMapper;

@SpringBootTest
@AutoConfigureMockMvc
@ActiveProfiles("test")
@Transactional
class ConsultationIntegrationTest {

	private static final String URL = "/api/v1/institution-consultations";
	private static final String PERSONAL_URL = "/api/v1/personal-consultations";
	private static final String QUOTE_URL = "/api/v1/quote-consultations";

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ObjectMapper objectMapper;

	@Autowired
	private ConsultationRepository consultationRepository;

	@MockitoBean
	private FileStorage fileStorage;

	@Test
	@DisplayName("로그인하지 않아도 기관 상담을 신청할 수 있다")
	void create_withoutLogin_created() throws Exception {
		// when
		String body = mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(requestBody(true)))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.success").value(true))
			.andReturn().getResponse().getContentAsString();

		// then
		long id = objectMapper.readTree(body).path("data").path("id").asLong();
		InstitutionConsultation saved = (InstitutionConsultation)consultationRepository.findById(id).orElseThrow();
		assertThat(saved.getPreferredSchedule()).isEqualTo("월·금 오후 2시");
		assertThat(saved.getChildAgeRange()).isEqualTo("만 4세");
		assertThat(saved.getPhone()).isEqualTo("01012345678");
	}

	@Test
	@DisplayName("개인정보 수집에 동의하지 않으면 400을 응답한다")
	void create_privacyNotAgreed_badRequest() throws Exception {
		mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON).content(requestBody(false)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("C001"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("privacyAgreed"));
		assertThat(consultationRepository.count()).isZero();
	}

	@Test
	@DisplayName("필수값이 없거나 전화번호 형식이 틀리면 400과 fieldErrors를 응답한다")
	void create_invalidInput_badRequest() throws Exception {
		mockMvc.perform(post(URL).contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"institutionName": "", "preferredDays": [], "preferredTime": "오전",
					 "childAgeGroups": ["AGE_4"], "childCount": 10, "phone": "1234", "privacyAgreed": true}
					"""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("C001"))
			.andExpect(jsonPath("$.error.fieldErrors.length()").value(3));
	}

	@Test
	@DisplayName("로그인하지 않아도 개인 상담을 신청할 수 있다")
	void createPersonal_withoutLogin_created() throws Exception {
		// when
		String body = mockMvc.perform(post(PERSONAL_URL).contentType(MediaType.APPLICATION_JSON)
				.content(personalRequestBody("01012345678", true)))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.success").value(true))
			.andReturn().getResponse().getContentAsString();

		// then
		long id = objectMapper.readTree(body).path("data").path("id").asLong();
		PersonalConsultation saved = (PersonalConsultation)consultationRepository.findById(id).orElseThrow();
		assertThat(saved.getChildren()).extracting("name", "gender", "birthDate")
			.containsExactly(tuple("김하늘", Gender.MALE, LocalDate.of(2021, 5, 10)),
				tuple("김바다", Gender.FEMALE, null));
		assertThat(saved.getChildren().get(1).getAgeMonths()).isEqualTo(18);
		assertThat(saved.getPreferredSchedule()).isEqualTo("월·일 오후 4시 이후");
		assertThat(saved.getHealthAgreedAt()).isNotNull();
		assertThat(saved.getPhone()).isEqualTo("01012345678");
	}

	@Test
	@DisplayName("개인 상담에서 개인정보 수집에 동의하지 않으면 400을 응답한다")
	void createPersonal_privacyNotAgreed_badRequest() throws Exception {
		mockMvc.perform(post(PERSONAL_URL).contentType(MediaType.APPLICATION_JSON)
				.content(personalRequestBody("01012345678", false)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("C001"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("privacyAgreed"));
		assertThat(consultationRepository.count()).isZero();
	}

	@Test
	@DisplayName("개인 상담은 010 휴대전화 번호만 받는다")
	void createPersonal_landline_badRequest() throws Exception {
		mockMvc.perform(post(PERSONAL_URL).contentType(MediaType.APPLICATION_JSON)
				.content(personalRequestBody("02-123-4567", true)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("C001"))
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("phone"));
	}

	@Test
	@DisplayName("개인 상담에서 건강 메모를 적고 건강정보 동의를 하지 않으면 400을 응답한다")
	void createPersonal_healthNotAgreed_badRequest() throws Exception {
		mockMvc.perform(post(PERSONAL_URL).contentType(MediaType.APPLICATION_JSON)
				.content(personalRequestBody("01012345678", true).replace("\"healthAgreed\": true", "\"healthAgreed\": false")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("C001"));
		assertThat(consultationRepository.count()).isZero();
	}

	@Test
	@DisplayName("개인 상담은 아이가 없거나 4명 이상이면 400을 응답한다")
	void createPersonal_childrenCount_badRequest() throws Exception {
		mockMvc.perform(post(PERSONAL_URL).contentType(MediaType.APPLICATION_JSON)
				.content(personalRequestBody("01012345678", true).replace(CHILDREN_JSON, "[]")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("children"));

		String child = "{\"name\": \"아이\", \"gender\": \"MALE\", \"ageMonths\": 30, \"attendsDaycare\": true}";
		mockMvc.perform(post(PERSONAL_URL).contentType(MediaType.APPLICATION_JSON)
				.content(personalRequestBody("01012345678", true)
					.replace(CHILDREN_JSON, "[" + String.join(", ", child, child, child, child) + "]")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("children"));
		assertThat(consultationRepository.count()).isZero();
	}

	@Test
	@DisplayName("개인 상담은 희망 요일을 고르지 않거나 희망 시간을 비우면 400을 응답한다")
	void createPersonal_noPreferredSchedule_badRequest() throws Exception {
		mockMvc.perform(post(PERSONAL_URL).contentType(MediaType.APPLICATION_JSON)
				.content(personalRequestBody("01012345678", true).replace("[\"SUNDAY\", \"MONDAY\"]", "[]")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("preferredDays"));

		mockMvc.perform(post(PERSONAL_URL).contentType(MediaType.APPLICATION_JSON)
				.content(personalRequestBody("01012345678", true).replace("\"오후 4시 이후\"", "\" \"")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("preferredTime"));
		assertThat(consultationRepository.count()).isZero();
	}

	@Test
	@DisplayName("개인 상담 아이 이름이 비어 있으면 몇 번째 아이인지 fieldErrors로 알려 준다")
	void createPersonal_blankChildName_badRequest() throws Exception {
		mockMvc.perform(post(PERSONAL_URL).contentType(MediaType.APPLICATION_JSON)
				.content(personalRequestBody("01012345678", true).replace("\"김바다\"", "\"\"")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("children[1].name"));
	}

	@Test
	@DisplayName("개인 상담 필수값이 없으면 400과 fieldErrors를 응답한다")
	void createPersonal_missingRequired_badRequest() throws Exception {
		mockMvc.perform(post(PERSONAL_URL).contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"guardianName": "", "phone": "01012345678",
					 "children": [{"name": "김하늘", "ageMonths": 30, "attendsDaycare": true}],
					 "address": "", "preferredDays": ["MONDAY"], "preferredTime": "오전", "privacyAgreed": true}
					"""))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.code").value("C001"))
			.andExpect(jsonPath("$.error.fieldErrors.length()").value(3));
	}

	@Test
	@DisplayName("로그인하지 않아도 운동회 견적을 신청할 수 있고, 여러 개 고른 선택지를 그대로 저장한다 (FR-031)")
	void createQuote_withoutLogin_created() throws Exception {
		// when
		String body = mockMvc.perform(post(QUOTE_URL).contentType(MediaType.APPLICATION_JSON)
				.content(quoteRequestBody(LocalDate.now().plusDays(20).toString(), true)))
			.andExpect(status().isCreated())
			.andExpect(jsonPath("$.success").value(true))
			.andReturn().getResponse().getContentAsString();

		// then
		long id = objectMapper.readTree(body).path("data").path("id").asLong();
		QuoteConsultation saved = (QuoteConsultation)consultationRepository.findById(id).orElseThrow();
		assertThat(saved.getParticipantGroups()).containsExactly(ParticipantGroup.PRESCHOOL, ParticipantGroup.ELEMENTARY);
		assertThat(saved.getPrograms()).isEmpty();
		assertThat(saved.getEventTime()).hasToString("14:30");
		assertThat(saved.getPhone()).isEqualTo("021234567");
	}

	@Test
	@DisplayName("견적 신청에서 개인정보 수집에 동의하지 않거나 참여 대상을 고르지 않으면 400을 응답한다")
	void createQuote_invalidInput_badRequest() throws Exception {
		mockMvc.perform(post(QUOTE_URL).contentType(MediaType.APPLICATION_JSON)
				.content(quoteRequestBody(LocalDate.now().plusDays(20).toString(), false)))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("privacyAgreed"));

		mockMvc.perform(post(QUOTE_URL).contentType(MediaType.APPLICATION_JSON)
				.content(quoteRequestBody(LocalDate.now().plusDays(20).toString(), true)
					.replace("[\"ELEMENTARY\", \"PRESCHOOL\"]", "[]")))
			.andExpect(status().isBadRequest())
			.andExpect(jsonPath("$.error.fieldErrors[0].field").value("participantGroups"));
		assertThat(consultationRepository.count()).isZero();
	}

	private String quoteRequestBody(String eventDate, boolean privacyAgreed) {
		return """
			{"institutionName": "햇살어린이집", "scheduleUndecided": false, "eventDate": "%s", "eventTime": "14:30",
			 "venueType": "INDOOR", "address": "서울시 마포구 강당", "participantGroups": ["ELEMENTARY", "PRESCHOOL"],
			 "childCount": 40, "guardianCount": null, "programs": [], "phone": "02-123-4567",
			 "privacyAgreed": %s}
			""".formatted(eventDate, privacyAgreed);
	}

	private static final String CHILDREN_JSON = "[{\"name\": \"김하늘\", \"gender\": \"MALE\", "
		+ "\"birthDate\": \"2021-05-10\", \"attendsDaycare\": false}, "
		+ "{\"name\": \"김바다\", \"gender\": \"FEMALE\", \"ageMonths\": 18, \"attendsDaycare\": true}]";

	private String personalRequestBody(String phone, boolean privacyAgreed) {
		return """
			{"guardianName": "김몽키", "phone": "%s", "children": %s,
			 "address": "서울시 마포구 몽키로 12", "preferredDays": ["SUNDAY", "MONDAY"], "preferredTime": "오후 4시 이후",
			 "favoritePlay": "공놀이", "healthNote": "땅콩 알레르기", "privacyAgreed": %s, "healthAgreed": true}
			""".formatted(phone, CHILDREN_JSON, privacyAgreed);
	}

	private String requestBody(boolean privacyAgreed) {
		return """
			{"institutionName": "몽키즈 어린이집", "preferredDays": ["FRIDAY", "MONDAY"], "preferredTime": "오후 2시",
			 "childAgeGroups": ["AGE_4"], "childCount": 15, "phone": "010-1234-5678",
			 "note": "강당 사용 가능", "privacyAgreed": %s}
			""".formatted(privacyAgreed);
	}
}
