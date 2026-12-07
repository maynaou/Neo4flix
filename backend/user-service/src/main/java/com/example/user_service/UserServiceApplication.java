package com.example.user_service;

import org.apache.hc.core5.reactor.Command;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.SpringApplication;
import org.springframework.boot.autoconfigure.SpringBootApplication;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;

import com.example.user_service.config.RsaKeysConfig;
import com.example.user_service.entities.Auth;
import com.example.user_service.enums.Role;
import com.example.user_service.repository.AuthRepository;

@SpringBootApplication
@EnableConfigurationProperties(RsaKeysConfig.class)
public class UserServiceApplication {

	public static void main(String[] args) {
		SpringApplication.run(UserServiceApplication.class, args);
	}


	@Bean
	PasswordEncoder passwordEncoder() {
		return new BCryptPasswordEncoder();
	}

    @Bean 
	CommandLineRunner run(AuthRepository authRepository) {
		return args -> {
            Auth auth = Auth.builder()
					.username("admin")
					.email("admin123@gmail.com")
					.password(passwordEncoder().encode("12345678"))
					.role(Role.ADMIN)
					.build();

			authRepository.save(auth);
		};
	}

}
