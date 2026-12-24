package com.example.user_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import static org.junit.jupiter.api.Assertions.assertTrue;

class UserServiceApplicationTests {

	@Test
	void applicationIsConfiguredAsSpringBootService() {
		assertTrue(UserServiceApplication.class.isAnnotationPresent(SpringBootApplication.class));
		assertTrue(UserServiceApplication.class.isAnnotationPresent(EnableConfigurationProperties.class));
	}

}
