package com.example.movie_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import static org.junit.jupiter.api.Assertions.assertTrue;

class MovieServiceApplicationTests {

	@Test
	void applicationIsConfiguredAsSpringBootService() {
		assertTrue(MovieServiceApplication.class.isAnnotationPresent(SpringBootApplication.class));
		assertTrue(MovieServiceApplication.class.isAnnotationPresent(EnableConfigurationProperties.class));
	}

}
