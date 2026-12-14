package com.example.user_service.config;

import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.validation.annotation.Validated;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

@Validated
@ConfigurationProperties(prefix = "admin")
public record AdminProperties(
        @NotBlank String username,
        @NotBlank @Email String email,
        @NotBlank String password) {

    @Override
    public String toString() {
        return "AdminProperties[username=" + username + ", email=" + email + ", password=<redacted>]";
    }
}
