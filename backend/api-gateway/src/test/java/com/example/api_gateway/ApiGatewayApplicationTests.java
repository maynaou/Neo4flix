package com.example.api_gateway;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import static org.junit.jupiter.api.Assertions.assertTrue;

class ApiGatewayApplicationTests {

	@Test
	void applicationIsConfiguredAsSpringBootService() {
		assertTrue(ApiGatewayApplication.class.isAnnotationPresent(SpringBootApplication.class));
		assertTrue(ApiGatewayApplication.class.isAnnotationPresent(EnableConfigurationProperties.class));
	}

}
