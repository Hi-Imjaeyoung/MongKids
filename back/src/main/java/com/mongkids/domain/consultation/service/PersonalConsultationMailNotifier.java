package com.mongkids.domain.consultation.service;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.format.DateTimeFormatter;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.concurrent.Executor;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.mongkids.global.common.NameMasking;
import com.mongkids.global.mail.MailProperties;
import com.mongkids.global.mail.MailSender;

import jakarta.annotation.PreDestroy;
import lombok.extern.slf4j.Slf4j;

/**
 * 개인 상담 신청이 들어오면 관리자에게 요약 메일을 보낸다 (FR-005, ADR-003).
 * <ul>
 *   <li>저장이 커밋된 뒤에만, 요청 스레드가 아닌 별도 스레드에서 보낸다. 실패해도 신청 응답에는 영향이 없다.</li>
 *   <li>인증 없는 신청이 몰려도 10분에 5통까지만 보낸다. 넘친 신청은 관리자 화면 신규 건수(SSE)로 확인한다.</li>
 *   <li>본문에는 가린 보호자 이름·접수 시각·관리자 화면 주소만 넣는다.</li>
 * </ul>
 * 발송 횟수는 이 서버의 메모리에만 있어 재시작하면 처음부터 센다.
 */
@Slf4j
@Component
public class PersonalConsultationMailNotifier {

	static final int MAX_MAILS = 5;
	static final Duration WINDOW = Duration.ofMinutes(10);
	static final String SUBJECT = "[몽키즈] 새 1:1 방문체육 상담 신청";
	private static final DateTimeFormatter RECEIVED_AT_FORMAT = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm");

	private final MailSender mailSender;
	private final MailProperties properties;
	private final Clock clock;
	private final Executor executor;
	// 최근 WINDOW 안에 보낸 시각
	private final Deque<Instant> sentAt = new ArrayDeque<>();

	@Autowired
	public PersonalConsultationMailNotifier(MailSender mailSender, MailProperties properties, Clock clock) {
		this(mailSender, properties, clock, Executors.newSingleThreadExecutor(runnable -> {
			Thread thread = new Thread(runnable, "consultation-mail");
			thread.setDaemon(true);
			return thread;
		}));
	}

	PersonalConsultationMailNotifier(MailSender mailSender, MailProperties properties, Clock clock,
		Executor executor) {
		this.mailSender = mailSender;
		this.properties = properties;
		this.clock = clock;
		this.executor = executor;
	}

	@PreDestroy
	void stop() {
		if (executor instanceof ExecutorService service) {
			service.shutdown();
		}
	}

	// 롤백되면 호출되지 않는다
	@TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
	public void onReceived(PersonalConsultationReceivedEvent event) {
		if (!properties.isAdminNotificationEnabled()) {
			return;
		}
		if (!tryAcquire()) {
			log.info("상담 접수 메일 생략: {}분에 {}통 제한", WINDOW.toMinutes(), MAX_MAILS);
			return;
		}
		executor.execute(() -> send(event));
	}

	private synchronized boolean tryAcquire() {
		Instant now = clock.instant();
		Instant windowStart = now.minus(WINDOW);
		while (!sentAt.isEmpty() && !sentAt.peekFirst().isAfter(windowStart)) {
			sentAt.pollFirst();
		}
		if (sentAt.size() >= MAX_MAILS) {
			return false;
		}
		sentAt.addLast(now);
		return true;
	}

	private void send(PersonalConsultationReceivedEvent event) {
		try {
			mailSender.send(properties.adminTo(), SUBJECT, body(event));
		} catch (RuntimeException e) {
			log.warn("상담 접수 메일 발송 실패", e);
		}
	}

	String body(PersonalConsultationReceivedEvent event) {
		return """
			새 1:1 방문체육 상담 신청이 접수되었어요.

			보호자: %s
			접수 시각: %s

			연락처와 신청 내용은 관리자 화면에서 확인해 주세요.
			%s

			이 메일에는 연락처·아이 정보를 넣지 않습니다.
			신청이 짧은 시간에 몰리면 일부는 메일 없이 관리자 화면에만 표시됩니다.
			""".formatted(NameMasking.mask(event.guardianName()), event.receivedAt().format(RECEIVED_AT_FORMAT),
			properties.adminUrl());
	}
}
