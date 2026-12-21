package com.mongkids.global.analytics;

import java.security.KeyFactory;
import java.security.PrivateKey;
import java.security.spec.PKCS8EncodedKeySpec;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Base64;
import java.util.Date;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.http.client.SimpleClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.util.LinkedMultiValueMap;
import org.springframework.util.MultiValueMap;
import org.springframework.web.client.RestClient;

import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import com.fasterxml.jackson.annotation.JsonProperty;

import io.jsonwebtoken.Jwts;
import lombok.extern.slf4j.Slf4j;

/**
 * Google Analytics Data API로 방문자 수(활성 사용자 activeUsers)를 읽는다 (EMP-FR-030, NFR-007).
 * 서비스 계정 키로 서명한 JWT를 액세스 토큰으로 바꿔 runReport를 부른다. 토큰은 만료 1분 전까지 다시 쓴다.
 * https://developers.google.com/analytics/devguides/reporting/data/v1/rest/v1beta/properties/runReport
 */
@Slf4j
@Component
@EnableConfigurationProperties(GoogleAnalyticsProperties.class)
public class GoogleAnalyticsClient implements VisitorStatsClient {

	static final String TOKEN_URL = "https://oauth2.googleapis.com/token";
	static final String REPORT_URL = "https://analyticsdata.googleapis.com/v1beta/properties/{propertyId}:runReport";
	private static final String SCOPE = "https://www.googleapis.com/auth/analytics.readonly";
	private static final Duration TOKEN_LIFETIME = Duration.ofHours(1);
	private static final Duration TOKEN_MARGIN = Duration.ofMinutes(1);
	private static final Duration CONNECT_TIMEOUT = Duration.ofSeconds(3);
	private static final Duration READ_TIMEOUT = Duration.ofSeconds(5);
	private static final DateTimeFormatter GA_DATE = DateTimeFormatter.BASIC_ISO_DATE;

	private final RestClient restClient;
	private final GoogleAnalyticsProperties properties;
	private final Clock clock;

	private String accessToken;
	private Instant accessTokenExpiresAt = Instant.MIN;

	public GoogleAnalyticsClient(GoogleAnalyticsProperties properties, Clock clock) {
		this.restClient = RestClient.builder().requestFactory(requestFactory()).build();
		this.properties = properties;
		this.clock = clock;
	}

	@Override
	public Optional<VisitorStats> fetch(LocalDate from, LocalDate to) {
		if (!properties.configured()) {
			return Optional.empty();
		}
		try {
			String token = accessToken();
			List<Long> daily = daily(token, from, to);
			Map<String, Long> totals = totals(token, from, to);
			return Optional.of(new VisitorStats(totals.getOrDefault("current", 0L),
				totals.getOrDefault("previous", 0L), daily));
		} catch (RuntimeException e) {
			log.warn("Google Analytics 방문자 수 조회 실패: {}", e.getMessage());
			return Optional.empty();
		}
	}

	// 날짜별 방문자 수. 방문자가 없는 날은 행이 없으므로 0으로 채운다
	private List<Long> daily(String token, LocalDate from, LocalDate to) {
		ReportResponse response = runReport(token, Map.of(
			"dateRanges", List.of(Map.of("startDate", from.toString(), "endDate", to.toString())),
			"dimensions", List.of(Map.of("name", "date")),
			"metrics", List.of(Map.of("name", "activeUsers"))
		));
		Map<LocalDate, Long> byDate = new HashMap<>();
		for (Row row : rows(response)) {
			byDate.put(LocalDate.parse(row.dimensionValues().get(0).value(), GA_DATE), row.metric());
		}
		List<Long> daily = new ArrayList<>();
		for (LocalDate date = from; !date.isAfter(to); date = date.plusDays(1)) {
			daily.add(byDate.getOrDefault(date, 0L));
		}
		return daily;
	}

	// 이번 기간과 지난주 같은 범위의 방문자 수. 기간이 둘이면 응답 행에 dateRange 이름이 붙는다
	private Map<String, Long> totals(String token, LocalDate from, LocalDate to) {
		ReportResponse response = runReport(token, Map.of(
			"dateRanges", List.of(
				Map.of("startDate", from.toString(), "endDate", to.toString(), "name", "current"),
				Map.of("startDate", from.minusWeeks(1).toString(), "endDate", to.minusWeeks(1).toString(),
					"name", "previous")),
			"metrics", List.of(Map.of("name", "activeUsers"))
		));
		Map<String, Long> totals = new HashMap<>();
		for (Row row : rows(response)) {
			totals.put(row.dimensionValues().get(0).value(), row.metric());
		}
		return totals;
	}

	private ReportResponse runReport(String token, Map<String, Object> body) {
		return restClient.post()
			.uri(REPORT_URL, properties.propertyId())
			.header(HttpHeaders.AUTHORIZATION, "Bearer " + token)
			.contentType(MediaType.APPLICATION_JSON)
			.body(body)
			.retrieve()
			.body(ReportResponse.class);
	}

	private synchronized String accessToken() {
		Instant now = clock.instant();
		if (accessToken != null && now.isBefore(accessTokenExpiresAt.minus(TOKEN_MARGIN))) {
			return accessToken;
		}
		MultiValueMap<String, String> form = new LinkedMultiValueMap<>();
		form.add("grant_type", "urn:ietf:params:oauth:grant-type:jwt-bearer");
		form.add("assertion", assertion(now));
		TokenResponse response = restClient.post()
			.uri(TOKEN_URL)
			.contentType(MediaType.APPLICATION_FORM_URLENCODED)
			.body(form)
			.retrieve()
			.body(TokenResponse.class);
		if (response == null || response.accessToken() == null) {
			throw new IllegalStateException("액세스 토큰 응답이 비어 있습니다");
		}
		accessToken = response.accessToken();
		accessTokenExpiresAt = now.plusSeconds(response.expiresIn());
		return accessToken;
	}

	// 서비스 계정 키로 서명한 토큰 요청 (RFC 7523). 구글은 aud가 배열이면 거절하므로 add가 아닌 single로 문자열 하나만 넣는다
	@SuppressWarnings("deprecation")
	String assertion(Instant now) {
		return Jwts.builder()
			.issuer(properties.clientEmail())
			.audience().single(TOKEN_URL)
			.claim("scope", SCOPE)
			.issuedAt(Date.from(now))
			.expiration(Date.from(now.plus(TOKEN_LIFETIME)))
			.signWith(privateKey(), Jwts.SIG.RS256)
			.compact();
	}

	private PrivateKey privateKey() {
		String pem = properties.privateKey()
			.replace("\\n", "\n")
			.replace("-----BEGIN PRIVATE KEY-----", "")
			.replace("-----END PRIVATE KEY-----", "")
			.replaceAll("\\s", "");
		try {
			return KeyFactory.getInstance("RSA").generatePrivate(new PKCS8EncodedKeySpec(Base64.getDecoder().decode(pem)));
		} catch (Exception e) {
			throw new IllegalStateException("서비스 계정 비공개 키를 읽지 못했습니다", e);
		}
	}

	private static List<Row> rows(ReportResponse response) {
		return response == null || response.rows() == null ? List.of() : response.rows();
	}

	private static SimpleClientHttpRequestFactory requestFactory() {
		SimpleClientHttpRequestFactory factory = new SimpleClientHttpRequestFactory();
		factory.setConnectTimeout(CONNECT_TIMEOUT);
		factory.setReadTimeout(READ_TIMEOUT);
		return factory;
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record TokenResponse(@JsonProperty("access_token") String accessToken, @JsonProperty("expires_in") long expiresIn) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record ReportResponse(List<Row> rows) {
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Row(List<Value> dimensionValues, List<Value> metricValues) {

		long metric() {
			return Long.parseLong(metricValues.get(0).value());
		}
	}

	@JsonIgnoreProperties(ignoreUnknown = true)
	record Value(String value) {
	}
}
