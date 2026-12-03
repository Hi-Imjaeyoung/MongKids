package com.mongkids.global.mail;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * 메일 설정 ({@code app.mail.*}). 상담 접수 알림 메일(FR-005, ADR-003)에 쓴다.
 *
 * @param from     보내는 주소. SES에서 인증한 주소나 도메인이어야 한다
 * @param adminTo  알림을 받을 관리자 주소
 * @param adminUrl 메일에 넣을 관리자 화면 주소 (상담 신청 메뉴)
 * @param region   SES 리전
 */
@ConfigurationProperties(prefix = "app.mail")
public record MailProperties(
	String from,
	String adminTo,
	String adminUrl,
	String region
) {

	/**
	 * 보내는 주소와 받는 주소가 모두 있어야 보낸다. 로컬·테스트는 비워 두어 보내지 않는다.
	 */
	public boolean isAdminNotificationEnabled() {
		return StringUtils.hasText(from) && StringUtils.hasText(adminTo);
	}
}
