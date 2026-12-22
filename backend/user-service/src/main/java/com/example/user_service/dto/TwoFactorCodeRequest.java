package com.example.user_service.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Pattern;

public record TwoFactorCodeRequest(
        @NotBlank(message = "Le code de vérification est obligatoire.")
        @Pattern(regexp = "^\\d{6}$", message = "Le code de vérification doit contenir 6 chiffres.")
        String code) {}
