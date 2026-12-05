package com.example.movie_service.config;

import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.annotation.web.configuration.EnableWebSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import java.time.Instant;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.security.web.access.AccessDeniedHandler;

@Configuration
@EnableWebSecurity
@EnableMethodSecurity(prePostEnabled = true)
public class SecurityConfig {
    
    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http) throws Exception {

        return http
               .csrf(csrf -> csrf.disable())
               .sessionManagement(session -> session.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
               .authorizeHttpRequests(auth -> auth.requestMatchers(HttpMethod.GET, "/api/movies").permitAll()
                                                  .requestMatchers(HttpMethod.GET, "/api/movies/*").permitAll()
                                                  .requestMatchers(HttpMethod.POST, "/api/movies").permitAll()
                                                  .requestMatchers(HttpMethod.PUT, "/api/movies/*").permitAll()
                                                  .anyRequest().denyAll())
               .exceptionHandling(ex -> ex.accessDeniedHandler(accessDeniedHandler()))
               .build();

    }


    @Bean
    public AccessDeniedHandler accessDeniedHandler() {
        return (request, response, ex) -> {
            response.setStatus(HttpServletResponse.SC_FORBIDDEN);
            response.setContentType("application/json");
            response.getWriter().write("""
                {
                    "status": 403,
                    "message": "Access denied",
                    "timestamp": "%s"
                }
                """.formatted(Instant.now()));
        };
    }
}
