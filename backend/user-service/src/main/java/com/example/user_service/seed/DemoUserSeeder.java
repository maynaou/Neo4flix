package com.example.user_service.seed;

import org.springframework.boot.CommandLineRunner;
import org.springframework.context.annotation.Profile;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.example.user_service.entities.Auth;
import com.example.user_service.enums.Role;
import com.example.user_service.repository.AuthRepository;

@Component
@Profile("dev")
public class DemoUserSeeder implements CommandLineRunner {

    private final AuthRepository authRepository;
    private final PasswordEncoder passwordEncoder;

    public DemoUserSeeder(
            AuthRepository authRepository,
            PasswordEncoder passwordEncoder) {
        this.authRepository = authRepository;
        this.passwordEncoder = passwordEncoder;
    }

    @Override
    public void run(String... args) {
        for (int i = 1; i <= 10; i++) {
            String email = "demo" + i + "@neo4flix.com";

            if (authRepository.existsByEmail(email)) {
                continue;
            }

            Auth user = new Auth();

            user.setId("demo-user-" + i);
            user.setUsername("Demo User " + i);
            user.setEmail(email);
            user.setPassword(passwordEncoder.encode("Demo@123456789"));
            user.setRole(Role.USER);

            authRepository.save(user);
        }

        System.out.println("Demo users seeding completed.");
    }
}