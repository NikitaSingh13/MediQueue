package com.mediqueue.patient_service;

import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.openfeign.EnableFeignClients;
import org.springframework.data.jpa.repository.config.EnableJpaAuditing;

/**
 * Starts Patient Service and enables declarative OpenFeign clients.
 * JPA auditing supplies creation and update timestamps for persisted records.
 */
@SpringBootApplication
@EnableJpaAuditing
@EnableFeignClients
public class PatientServiceApplication {

	/**
	 * Boots Patient Service and creates its Spring application context.
	 *
	 * @param args command-line arguments passed to Spring Boot
	 */
	public static void main(String[] args) {
		SpringApplication.run(PatientServiceApplication.class, args);
	}

}
