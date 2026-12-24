package com.example.discovery_service;

import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.cloud.netflix.eureka.server.EnableEurekaServer;

import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DiscoveryServiceApplicationTests {

	@Test
	void discoveryApplicationIsConfiguredAsEurekaServer() {
		assertTrue(DiscoveryServiceApplication.class.isAnnotationPresent(SpringBootApplication.class));
		assertTrue(DiscoveryServiceApplication.class.isAnnotationPresent(EnableEurekaServer.class));
		assertNotNull(DiscoveryServiceApplication.class.getAnnotation(SpringBootApplication.class));
	}

}
