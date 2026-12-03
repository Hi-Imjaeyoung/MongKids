package com.mongkids.global.mail;

/**
 * 메일을 보낸다. 운영은 AWS SES({@link SesMailSender}), 테스트에서는 가짜로 바꿔 끼운다.
 */
public interface MailSender {

	/**
	 * 텍스트 메일 한 통을 보낸다. 실패하면 {@link MailSendException}을 던진다.
	 */
	void send(String to, String subject, String text);

	class MailSendException extends RuntimeException {

		public MailSendException(String message, Throwable cause) {
			super(message, cause);
		}
	}
}
