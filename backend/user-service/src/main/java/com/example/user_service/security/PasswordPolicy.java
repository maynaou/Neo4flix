package com.example.user_service.security;

import java.util.regex.Pattern;

import org.springframework.stereotype.Component;

import com.example.user_service.exception.WeakPasswordException;

/**
 * Politique de mot de passe partagée par tous les points d'entrée.
 * Les annotations des DTO assurent le retour immédiat en HTTP ; ce composant
 * garantit l'invariant métier même quand le service est appelé directement.
 */
@Component
public class PasswordPolicy {

    public static final int MIN_LENGTH = 12;

    public static final String REGEX = "^(?=.*[a-z])(?=.*[A-Z])(?=.*\\d)(?=.*[^A-Za-z0-9]).{12,}$";

    public static final String MESSAGE = "Le mot de passe doit contenir au moins 12 caractères, "
            + "avec une majuscule, une minuscule, un chiffre et un caractère spécial.";

    private static final Pattern STRONG_PASSWORD = Pattern.compile(REGEX);

    public void validate(String password) {
        if (password == null || !STRONG_PASSWORD.matcher(password).matches()) {
            throw new WeakPasswordException(MESSAGE);
        }
    }
}
