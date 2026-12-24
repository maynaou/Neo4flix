package com.example.api_gateway.config;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.Test;
import org.springframework.cloud.gateway.filter.GatewayFilterChain;
import org.springframework.mock.http.server.reactive.MockServerHttpRequest;
import org.springframework.mock.web.server.MockServerWebExchange;
import org.springframework.security.oauth2.jwt.Jwt;
import org.springframework.security.oauth2.server.resource.authentication.JwtAuthenticationToken;
import org.springframework.web.server.ServerWebExchange;

import reactor.core.publisher.Mono;
import reactor.test.StepVerifier;

class AddHeadersFilterTest {

    @Test
    void addsUserHeadersFromJwtPrincipal() {
        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(any())).thenAnswer(invocation -> {
            ServerWebExchange filtered = invocation.getArgument(0);
            assertEquals("subject", filtered.getRequest().getHeaders().getFirst("X-User-Id"));
            assertEquals("ROLE_USER", filtered.getRequest().getHeaders().getFirst("X-User-Role"));
            return Mono.empty();
        });

        Jwt subjectJwt = Jwt.withTokenValue("token")
                .header("alg", "RS256")
                .subject("subject")
                .claim("scope", "ROLE_USER")
                .build();
        ServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/movie").build());
        exchange = exchange.mutate()
                .principal(Mono.just(new JwtAuthenticationToken(subjectJwt)))
                .build();

        StepVerifier.create(new AddHeadersFilter().filter(exchange, chain))
                .verifyComplete();
    }

    @Test
    void leavesRequestUnchangedWithoutJwtPrincipal() {
        MockServerWebExchange exchange = MockServerWebExchange.from(
                MockServerHttpRequest.get("/api/auth/login").build());
        GatewayFilterChain chain = mock(GatewayFilterChain.class);
        when(chain.filter(exchange)).thenReturn(Mono.empty());

        StepVerifier.create(new AddHeadersFilter().filter(exchange, chain))
                .verifyComplete();
    }

    @Test
    void hasHighestPriority() {
        assertEquals(-1, new AddHeadersFilter().getOrder());
    }
}
