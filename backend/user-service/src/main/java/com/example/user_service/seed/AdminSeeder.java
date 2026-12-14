package com.example.user_service.seed;

import java.util.Optional;

import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import com.example.user_service.config.AdminProperties;
import com.example.user_service.entities.Auth;
import com.example.user_service.enums.Role;
import com.example.user_service.repository.AuthRepository;
import com.example.user_service.security.PasswordPolicy;

@Component
@Order(Ordered.HIGHEST_PRECEDENCE + 1)
public class AdminSeeder implements ApplicationRunner {

    private final AuthRepository authRepository;
    private final PasswordEncoder passwordEncoder;
    private final PasswordPolicy passwordPolicy;
    private final AdminProperties adminProperties;

    public AdminSeeder(
            AuthRepository authRepository,
            PasswordEncoder passwordEncoder,
            PasswordPolicy passwordPolicy,
            AdminProperties adminProperties) {
        this.authRepository = authRepository;
        this.passwordEncoder = passwordEncoder;
        this.passwordPolicy = passwordPolicy;
        this.adminProperties = adminProperties;
    }

    @Override
    public void run(ApplicationArguments args) {
        seed();
    }

    void seed() {
        passwordPolicy.validate(adminProperties.password());

        boolean usernameExists = authRepository.existsByUsername(adminProperties.username());
        boolean emailExists = authRepository.existsByEmail(adminProperties.email());

        if (usernameExists || emailExists) {
            if (usernameExists && emailExists && isConfiguredAdmin()) {
                return;
            }
            throw new IllegalStateException(
                    "Configured admin username or email already belongs to a different account.");
        }

        Auth admin = Auth.builder()
                .username(adminProperties.username())
                .email(adminProperties.email())
                .password(passwordEncoder.encode(adminProperties.password()))
                .role(Role.ADMIN)
                .build();

        authRepository.save(admin);
    }

    private boolean isConfiguredAdmin() {
        Optional<Auth> existingUser = authRepository.findByUsername(adminProperties.username());
        return existingUser
                .filter(user -> adminProperties.email().equals(user.getEmail()))
                .filter(user -> user.getRole() == Role.ADMIN)
                .isPresent();
    }
}
