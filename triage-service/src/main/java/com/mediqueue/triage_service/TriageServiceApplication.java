package com.mediqueue.triage_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Starts Triage Service, including its persistence and Spring AI components.
 * JPA auditing automatically maintains entity timestamps.
 */
@SpringBootApplication
@EnableJpaAuditing
public class TriageServiceApplication {

	/**
	 * Boots Triage Service and creates its Spring application context.
	 *
	 * @param args command-line arguments passed to Spring Boot
	 */
	public static void main(String[] args) {
		SpringApplication.run(TriageServiceApplication.class, args);
	}
}
