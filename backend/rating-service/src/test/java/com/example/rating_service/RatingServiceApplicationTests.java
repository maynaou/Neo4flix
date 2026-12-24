package com.example.rating_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;

import static org.junit.jupiter.api.Assertions.assertTrue;

class RatingServiceApplicationTests {

	@Test
	void applicationIsConfiguredAsSpringBootService() {
		assertTrue(RatingServiceApplication.class.isAnnotationPresent(SpringBootApplication.class));
	}

}
