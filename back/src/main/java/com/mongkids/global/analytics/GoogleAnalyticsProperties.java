package com.mongkids.global.analytics;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.util.StringUtils;

/**
 * Google Analytics Data API 설정 ({@code app.google-analytics.*}). 하나라도 비어 있으면 방문자 수를 부르지 않는다.
 *
 * @param propertyId  GA4 속성 ID (숫자)
 * @param clientEmail 속성에 뷰어 권한을 준 서비스 계정 이메일
 * @param privateKey  서비스 계정 비공개 키 (PKCS#8 PEM). 환경변수에서는 줄바꿈을 {@code \n}으로 써도 된다
 */
@ConfigurationProperties(prefix = "app.google-analytics")
public record GoogleAnalyticsProperties(
	String propertyId,
	String clientEmail,
	String privateKey
) {

	public boolean configured() {
		return StringUtils.hasText(propertyId) && StringUtils.hasText(clientEmail) && StringUtils.hasText(privateKey);
	}
}
