package com.mediqueue.notification_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Starts Notification Service, which currently manages notification records.
 * JPA auditing automatically maintains entity timestamps.
 */
@SpringBootApplication
@EnableJpaAuditing
public class NotificationServiceApplication {

	/**
	 * Boots Notification Service and creates its Spring application context.
	 *
	 * @param args command-line arguments passed to Spring Boot
	 */
	public static void main(String[] args) {
		SpringApplication.run(NotificationServiceApplication.class, args);
	}

}
