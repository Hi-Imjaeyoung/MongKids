package com.mongkids.global.mail;

import lombok.RequiredArgsConstructor;
import software.amazon.awssdk.core.exception.SdkException;
import software.amazon.awssdk.services.sesv2.SesV2Client;
import software.amazon.awssdk.services.sesv2.model.Body;
import software.amazon.awssdk.services.sesv2.model.Content;
import software.amazon.awssdk.services.sesv2.model.Destination;
import software.amazon.awssdk.services.sesv2.model.EmailContent;
import software.amazon.awssdk.services.sesv2.model.Message;
import software.amazon.awssdk.services.sesv2.model.SendEmailRequest;

/**
 * AWS SES로 텍스트 메일을 보낸다 (ADR-003). 자격 증명은 SDK 기본 체인(운영은 인스턴스 역할)을 쓴다.
 */
@RequiredArgsConstructor
public class SesMailSender implements MailSender {

	private static final String CHARSET = "UTF-8";

	private final SesV2Client sesClient;
	private final String from;

	@Override
	public void send(String to, String subject, String text) {
		SendEmailRequest request = SendEmailRequest.builder()
			.fromEmailAddress(from)
			.destination(Destination.builder().toAddresses(to).build())
			.content(EmailContent.builder()
				.simple(Message.builder()
					.subject(Content.builder().data(subject).charset(CHARSET).build())
					.body(Body.builder().text(Content.builder().data(text).charset(CHARSET).build()).build())
					.build())
				.build())
			.build();
		try {
			sesClient.sendEmail(request);
		} catch (SdkException e) {
			throw new MailSendException("SES 메일 발송 실패", e);
		}
	}
}
