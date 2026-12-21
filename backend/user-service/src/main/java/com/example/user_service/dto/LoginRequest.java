package com.example.user_service.dto;

import jakarta.validation.constraints.NotBlank;
import lombok.Data;

@Data
public class LoginRequest {
    @NotBlank(message = "L'identifiant est obligatoire.")
    private String identifier;

    @NotBlank(message = "Le mot de passe est obligatoire.")
    private String password;

    private String twoFactorCode;
}