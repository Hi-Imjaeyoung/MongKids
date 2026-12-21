package com.mongkids.global.analytics;

import static org.assertj.core.api.Assertions.assertThat;

import java.nio.charset.StandardCharsets;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.time.Clock;
import java.time.Instant;
import java.util.Base64;

import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

class GoogleAnalyticsClientTest {

	@Test
	@DisplayName("토큰 요청의 aud는 배열이 아닌 문자열이다 (구글이 배열을 거절한다)")
	void assertionAudienceIsString() throws Exception {
		KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
		generator.initialize(2048);
		KeyPair keyPair = generator.generateKeyPair();
		String privateKey = Base64.getEncoder().encodeToString(keyPair.getPrivate().getEncoded());
		GoogleAnalyticsClient client = new GoogleAnalyticsClient(
			new GoogleAnalyticsProperties("1", "reader@example.com", privateKey), Clock.systemUTC());

		String payload = client.assertion(Instant.parse("2026-12-21T00:00:00Z")).split("\\.")[1];

		assertThat(new String(Base64.getUrlDecoder().decode(payload), StandardCharsets.UTF_8))
			.contains("\"aud\":\"" + GoogleAnalyticsClient.TOKEN_URL + "\"");
	}
}
