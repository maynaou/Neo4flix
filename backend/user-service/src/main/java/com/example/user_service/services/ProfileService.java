package com.example.user_service.services;

import java.util.Locale;

import org.springframework.data.neo4j.core.Neo4jClient;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.example.user_service.dto.MeResponse;
import com.example.user_service.dto.TwoFactorSetupResponse;
import com.example.user_service.dto.TwoFactorStatusResponse;
import com.example.user_service.dto.UpdateMeRequest;
import com.example.user_service.entities.Auth;
import com.example.user_service.exception.InvalidCurrentPasswordException;
import com.example.user_service.exception.TwoFactorException;
import com.example.user_service.exception.UserAlreadyExistsException;
import com.example.user_service.exception.UserNotFoundException;
import com.example.user_service.mappers.UserMapper;
import com.example.user_service.repository.AuthRepository;
import com.example.user_service.repository.RefreshTokenRepository;
import com.example.user_service.security.PasswordPolicy;

@Service
public class ProfileService {

    private final AuthRepository authRepository;
    private final RefreshTokenRepository refreshTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final Neo4jClient neo4jClient;
    private final UserMapper userMapper;
    private final PasswordPolicy passwordPolicy;
    private final TotpService totpService;

    public ProfileService(
            AuthRepository authRepository,
            RefreshTokenRepository refreshTokenRepository,
            PasswordEncoder passwordEncoder,
            Neo4jClient neo4jClient,
            UserMapper userMapper,
            PasswordPolicy passwordPolicy,
            TotpService totpService) {
        this.authRepository = authRepository;
        this.refreshTokenRepository = refreshTokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.neo4jClient = neo4jClient;
        this.userMapper = userMapper;
        this.passwordPolicy = passwordPolicy;
        this.totpService = totpService;
    }

    @Transactional(readOnly = true)
    public MeResponse getMe(String userId) {
         Auth user = authRepository.findById(userId).orElseThrow(() -> new UserNotFoundException("Utilisateur introuvable"));
        return userMapper.toMeResponse(user);
    }

    @Transactional
    public MeResponse updateMe(String userId, UpdateMeRequest request) {
        Auth user = authRepository.findById(userId).orElseThrow(() -> new UserNotFoundException("Utilisateur introuvable"));

        String username = request.username() == null ? null : request.username().trim();
        String email = request.email() == null
                ? null
                : request.email().trim().toLowerCase(Locale.ROOT);

        if (username != null) {
            authRepository.findByUsername(username)
                    .filter(existing -> !existing.getId().equals(userId))
                    .ifPresent(existing -> {
                        throw new UserAlreadyExistsException("Ce nom d'utilisateur est déjà utilisé");
                    });
        }

        if (email != null) {
            authRepository.findByEmail(email)
                    .filter(existing -> !existing.getId().equals(userId))
                    .ifPresent(existing -> {
                        throw new UserAlreadyExistsException("Cette adresse e-mail est déjà utilisée");
                    });
        }

        String previousEmail = user.getEmail();

        userMapper.updateEntity(request, user);
        if (username != null) user.setUsername(username);
        if (email != null) user.setEmail(email);

        boolean emailChanged = email != null && !email.equalsIgnoreCase(previousEmail);

        boolean passwordChanged = false;
        if (request.newPassword() != null) {
            if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
                throw new InvalidCurrentPasswordException("Le mot de passe actuel est incorrect");
            }
            passwordPolicy.validate(request.newPassword());
            user.setPassword(passwordEncoder.encode(request.newPassword()));
            passwordChanged = true;
        }

        Auth saved = authRepository.save(user);

        if (passwordChanged || emailChanged) {
            refreshTokenRepository.deleteByUserId(userId);
        }

        return userMapper.toMeResponse(saved);
    }

    @Transactional
    public void deleteMe(String userId) {
        authRepository.findById(userId).orElseThrow(() -> new UserNotFoundException("Utilisateur introuvable"));
        refreshTokenRepository.deleteByUserId(userId);
        neo4jClient.query("MATCH (user:User {id: $userId}) DETACH DELETE user")
                .bind(userId).to("userId")
                .run();
    }

    @Transactional(readOnly = true)
    public TwoFactorStatusResponse getTwoFactorStatus(String userId) {
        Auth user = findUser(userId);
        return new TwoFactorStatusResponse(user.isTwoFactorEnabled());
    }

    @Transactional
    public TwoFactorSetupResponse setupTwoFactor(String userId) {
        Auth user = findUser(userId);
        if (user.isTwoFactorEnabled()) {
            throw new TwoFactorException(
                    HttpStatus.CONFLICT,
                    "TWO_FACTOR_ALREADY_ENABLED",
                    "L'authentification à deux facteurs est déjà activée.");
        }

        String secret = totpService.generateSecret();
        user.setTwoFactorSecret(secret);
        user.setTwoFactorEnabled(false);
        authRepository.save(user);

        return new TwoFactorSetupResponse(
                secret,
                totpService.buildOtpAuthUri(secret, user.getEmail()));
    }

    @Transactional
    public TwoFactorStatusResponse enableTwoFactor(String userId, String code) {
        Auth user = findUser(userId);
        if (user.isTwoFactorEnabled()) {
            return new TwoFactorStatusResponse(true);
        }
        if (user.getTwoFactorSecret() == null || user.getTwoFactorSecret().isBlank()) {
            throw new TwoFactorException(
                    HttpStatus.BAD_REQUEST,
                    "TWO_FACTOR_SETUP_REQUIRED",
                    "La configuration de l'authentification à deux facteurs doit être relancée.");
        }
        if (!totpService.verifyCode(user.getTwoFactorSecret(), code)) {
            throw new TwoFactorException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_TWO_FACTOR_CODE",
                    "Code de vérification invalide.");
        }

        user.setTwoFactorEnabled(true);
        authRepository.save(user);
        return new TwoFactorStatusResponse(true);
    }

    @Transactional
    public TwoFactorStatusResponse disableTwoFactor(String userId, String code) {
        Auth user = findUser(userId);
        if (!user.isTwoFactorEnabled()) {
            return new TwoFactorStatusResponse(false);
        }
        if (user.getTwoFactorSecret() == null
                || !totpService.verifyCode(user.getTwoFactorSecret(), code)) {
            throw new TwoFactorException(
                    HttpStatus.BAD_REQUEST,
                    "INVALID_TWO_FACTOR_CODE",
                    "Code de vérification invalide.");
        }

        user.setTwoFactorEnabled(false);
        user.setTwoFactorSecret(null);
        authRepository.save(user);
        return new TwoFactorStatusResponse(false);
    }

    private Auth findUser(String userId) {
        return authRepository.findById(userId)
                .orElseThrow(() -> new UserNotFoundException("Utilisateur introuvable"));
    }

}
