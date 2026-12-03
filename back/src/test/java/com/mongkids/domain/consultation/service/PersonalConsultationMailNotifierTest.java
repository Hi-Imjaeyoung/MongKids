package com.mongkids.domain.consultation.service;

import static org.assertj.core.api.Assertions.*;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

import com.mongkids.global.mail.MailProperties;
import com.mongkids.global.mail.MailSender;

class PersonalConsultationMailNotifierTest {

	private static final ZoneId SEOUL = ZoneId.of("Asia/Seoul");
	private static final MailProperties PROPERTIES = new MailProperties("noreply@mongkiz.com", "admin@mongkiz.com",
		"https://mongkiz.com/admin?tab=consultations", "ap-northeast-2");
	private static final PersonalConsultationReceivedEvent EVENT =
		new PersonalConsultationReceivedEvent("김몽키", LocalDateTime.of(2026, 12, 3, 14, 5));

	private final FakeMailSender mailSender = new FakeMailSender();
	private final MutableClock clock = new MutableClock(Instant.parse("2026-12-03T05:00:00Z"));

	// 발송은 같은 스레드에서 바로 실행해 확인한다
	private PersonalConsultationMailNotifier notifier(MailProperties properties) {
		return new PersonalConsultationMailNotifier(mailSender, properties, clock, Runnable::run);
	}

	@Test
	@DisplayName("관리자 주소로 가린 보호자 이름·접수 시각·관리자 화면 주소만 담아 보낸다")
	void onReceived_sendsSummaryToAdmin() {
		// when
		notifier(PROPERTIES).onReceived(EVENT);

		// then
		assertThat(mailSender.sent).singleElement().satisfies(mail -> {
			assertThat(mail.to()).isEqualTo("admin@mongkiz.com");
			assertThat(mail.subject()).isEqualTo(PersonalConsultationMailNotifier.SUBJECT);
			assertThat(mail.text())
				.contains("보호자: 김**")
				.contains("접수 시각: 2026-12-03 14:05")
				.contains("https://mongkiz.com/admin?tab=consultations")
				.doesNotContain("김몽키");
		});
	}

	@Test
	@DisplayName("보내는 주소나 받는 주소가 비어 있으면 보내지 않는다")
	void onReceived_notConfigured_skips() {
		// when
		notifier(new MailProperties("", "admin@mongkiz.com", "https://mongkiz.com/admin", "ap-northeast-2"))
			.onReceived(EVENT);
		notifier(new MailProperties("noreply@mongkiz.com", null, "https://mongkiz.com/admin", "ap-northeast-2"))
			.onReceived(EVENT);

		// then
		assertThat(mailSender.sent).isEmpty();
	}

	@Test
	@DisplayName("10분에 5통까지만 보내고, 가장 오래된 발송이 10분 지나면 다시 보낸다")
	void onReceived_rateLimited() {
		// given
		PersonalConsultationMailNotifier notifier = notifier(PROPERTIES);
		for (int i = 0; i < 5; i++) {
			notifier.onReceived(EVENT);
			clock.advance(Duration.ofMinutes(1));
		}

		// when: 4분 뒤(첫 발송 후 9분) 6번째
		clock.advance(Duration.ofMinutes(4));
		notifier.onReceived(EVENT);

		// then
		assertThat(mailSender.sent).hasSize(5);

		// when: 첫 발송 후 10분
		clock.advance(Duration.ofMinutes(1));
		notifier.onReceived(EVENT);

		// then
		assertThat(mailSender.sent).hasSize(6);
	}

	@Test
	@DisplayName("메일 발송에 실패해도 예외를 밖으로 던지지 않는다")
	void onReceived_sendFails_swallowed() {
		// given
		mailSender.failing = true;

		// when & then
		assertThatCode(() -> notifier(PROPERTIES).onReceived(EVENT)).doesNotThrowAnyException();
	}

	record SentMail(String to, String subject, String text) {
	}

	static class FakeMailSender implements MailSender {

		final List<SentMail> sent = new ArrayList<>();
		boolean failing;

		@Override
		public void send(String to, String subject, String text) {
			if (failing) {
				throw new MailSendException("실패", new RuntimeException());
			}
			sent.add(new SentMail(to, subject, text));
		}
	}

	static class MutableClock extends Clock {

		private Instant now;

		MutableClock(Instant now) {
			this.now = now;
		}

		void advance(Duration duration) {
			now = now.plus(duration);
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
			return now;
		}
	}
}
