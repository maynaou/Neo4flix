package com.example.user_service.dto;

import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;

public record UpdateProfileRequest(
        @Size(min = 3, max = 20, message = "Le nom d'utilisateur doit contenir entre 3 et 20 caractères")
        @Pattern(regexp = "^\\w+$", message = "Le nom d'utilisateur ne peut contenir que des lettres, chiffres et underscores")
        String username,
        @Email(message = "L'adresse e-mail n'est pas valide")
        @Pattern(regexp = "(?s).*\\S.*", message = "L'adresse e-mail ne peut pas être vide")
        String email,
        String currentPassword,
        @Size(min = 8, message = "Le mot de passe doit contenir au moins 8 caractères")
        String newPassword) {

    @AssertTrue(message = "Le mot de passe actuel est requis pour modifier le mot de passe")
    public boolean isPasswordChangeValid() {
        if (newPassword == null) {
            return currentPassword == null || currentPassword.isBlank();
        }
        return !newPassword.isBlank() && currentPassword != null && !currentPassword.isBlank();
    }
}
