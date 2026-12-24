package com.example.api_gateway.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.security.interfaces.RSAPublicKey;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.reactive.CorsConfigurationSource;

class SecurityConfigTest {

    @Test
    void corsConfigurationAllowsFrontendOriginsAndCredentials() {
        RsaKeysConfig keys = new RsaKeysConfig(org.mockito.Mockito.mock(RSAPublicKey.class));
        SecurityConfig config = new SecurityConfig(keys);
        CorsConfigurationSource source = config.corsConfigurationSource();
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.options("/api/movie").build());

        CorsConfiguration cors = source.getCorsConfiguration(exchange);

        assertNotNull(cors);
        assertTrue(cors.getAllowedOrigins().contains("http://localhost:4200"));
        assertTrue(cors.getAllowedOrigins().contains("https://localhost:4200"));
        assertTrue(cors.getAllowCredentials());
        assertEquals(3600L, cors.getMaxAge());
    }
}
