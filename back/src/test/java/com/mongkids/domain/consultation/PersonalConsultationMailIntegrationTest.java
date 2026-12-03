package com.mongkids.domain.consultation;

import static org.assertj.core.api.Assertions.*;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.BDDMockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;

import com.mongkids.domain.consultation.repository.ConsultationRepository;
import com.mongkids.global.mail.MailSender;
import com.mongkids.global.storage.FileStorage;

/**
 * 개인 상담 접수 메일 (FR-005, ADR-003). 커밋 뒤에 보내므로 테스트 트랜잭션 없이 실제로 커밋한다.
 */
@SpringBootTest(properties = {
	"app.mail.from=noreply@mongkiz.com",
	"app.mail.admin-to=admin@mongkiz.com"
})
@AutoConfigureMockMvc
@ActiveProfiles("test")
class PersonalConsultationMailIntegrationTest {

	private static final long TIMEOUT_MILLIS = 3_000;

	@Autowired
	private MockMvc mockMvc;

	@Autowired
	private ConsultationRepository consultationRepository;

	@MockitoBean
	private MailSender mailSender;

	@MockitoBean
	private FileStorage fileStorage;

	@AfterEach
	void tearDown() {
		consultationRepository.deleteAll();
	}

	@Test
	@DisplayName("개인 상담 신청이 저장되면 관리자에게 요약 메일을 보낸다")
	void personal_sendsMail() throws Exception {
		// when
		mockMvc.perform(post("/api/v1/personal-consultations").contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"guardianName": "김몽키", "phone": "01012345678",
					 "children": [{"name": "김하늘", "gender": "MALE", "ageMonths": 30, "attendsDaycare": true}],
					 "address": "서울시", "preferredDays": ["MONDAY"], "preferredTime": "오전",
					 "healthNote": "땅콩 알레르기", "privacyAgreed": true, "healthAgreed": true}
					"""))
			.andExpect(status().isCreated());

		// then: 연락처·아이·건강 정보는 본문에 없다
		ArgumentCaptor<String> text = ArgumentCaptor.forClass(String.class);
		then(mailSender).should(timeout(TIMEOUT_MILLIS)).send(eq("admin@mongkiz.com"), anyString(), text.capture());
		assertThat(text.getValue()).contains("김**").doesNotContain("01012345678", "김하늘", "땅콩");
	}

	@Test
	@DisplayName("메일 발송이 실패해도 개인 상담 신청은 201로 저장된다")
	void personal_mailFails_stillCreated() throws Exception {
		// given
		willThrow(new MailSender.MailSendException("실패", new RuntimeException()))
			.given(mailSender).send(anyString(), anyString(), anyString());

		// when & then
		mockMvc.perform(post("/api/v1/personal-consultations").contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"guardianName": "김몽키", "phone": "01012345678",
					 "children": [{"name": "김하늘", "gender": "MALE", "ageMonths": 30, "attendsDaycare": true}],
					 "address": "서울시", "preferredDays": ["MONDAY"], "preferredTime": "오전", "privacyAgreed": true}
					"""))
			.andExpect(status().isCreated());
		then(mailSender).should(timeout(TIMEOUT_MILLIS)).send(anyString(), anyString(), anyString());
	}

	@Test
	@DisplayName("기관 상담 신청은 메일을 보내지 않는다")
	void institution_noMail() throws Exception {
		// when
		mockMvc.perform(post("/api/v1/institution-consultations").contentType(MediaType.APPLICATION_JSON)
				.content("""
					{"institutionName": "몽키즈 어린이집", "preferredDays": ["MONDAY"], "preferredTime": "오후 2시",
					 "childAgeGroups": ["AGE_4"], "childCount": 15, "phone": "010-1234-5678", "privacyAgreed": true}
					"""))
			.andExpect(status().isCreated());

		// then
		then(mailSender).should(after(500).never()).send(anyString(), anyString(), anyString());
	}
}
