package com.mongkids.global.config;

import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import com.mongkids.global.mail.MailProperties;
import com.mongkids.global.mail.MailSender;
import com.mongkids.global.mail.SesMailSender;

import software.amazon.awssdk.regions.Region;
import software.amazon.awssdk.services.sesv2.SesV2Client;

/**
 * 메일 발송 설정 (FR-005, ADR-003). 클라이언트는 만들 때 AWS에 접속하지 않으므로 설정이 비어 있어도 기동한다.
 */
@Configuration
@EnableConfigurationProperties(MailProperties.class)
public class MailConfig {

	@Bean(destroyMethod = "close")
	public SesV2Client sesV2Client(MailProperties properties) {
		return SesV2Client.builder()
			.region(Region.of(properties.region()))
			.build();
	}

	@Bean
	public MailSender mailSender(SesV2Client sesV2Client, MailProperties properties) {
		return new SesMailSender(sesV2Client, properties.from());
	}
}
